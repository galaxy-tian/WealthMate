<template>
  <div class="operation-page order-workspace">
    <SearchPanel align-actions :model="filters" :loading="loading" @search="search()" @reset="reset">
      <div class="operation-filter-grid" @keyup.enter="search()">
        <el-form-item label="订单号"><el-input v-model.trim="filters.orderNo" clearable placeholder="交易单号或片段" /></el-form-item>
        <el-form-item label="客户"><el-input v-model.trim="filters.customer" clearable placeholder="姓名、客户号或财富账号" /></el-form-item>
        <el-form-item label="组合产品"><el-input v-model.trim="filters.product" clearable placeholder="名称、产品代码或内部编号" /></el-form-item>
        <el-form-item v-for="field in selects" :key="field.key" :label="field.label">
          <el-select v-model="filters[field.key]" :aria-label="field.label" clearable placeholder="全部" @keyup.enter.stop>
            <el-option v-for="(label, code) in field.options" :key="code" :value="code" :label="label" />
          </el-select>
        </el-form-item>
      </div>
    </SearchPanel>
    <el-alert v-if="!loading && !failed && !total && readQuery().orderNo && otherFilters" type="info" :closable="false">
      当前还启用了其他筛选条件。
      <el-button link type="primary" @click="search({ ...empty, orderNo:readQuery().orderNo })">仅按订单号查询</el-button>
    </el-alert>
    <DataTable :rows="orders" :total="total" row-key="orderId" :loading="loading" :page-no="pageNo" :page-size="pageSize"
      :empty-text="failed ? '读取失败，请点击刷新重试' : '没有符合条件的订单，请调整筛选条件或重置'"
      @update:page-no="changePage" @update:page-size="size => changePage(1, size)">
      <template #header>
        <div>
          <div class="operation-card-title">交易订单列表 · {{ total }} 张</div>
        </div>
      </template>
      <el-table-column label="订单号" min-width="172" fixed>
        <template #default="{ row }"><el-button link type="primary" @click="view(row)">{{ row.orderNo }}</el-button></template>
      </el-table-column>
      <el-table-column label="客户 / 财富账号" min-width="140">
        <template #default="{ row }">{{ row.customerName || row.customerNo }} <small>{{ row.accountNo }}</small></template>
      </el-table-column>
      <el-table-column label="组合产品" prop="productName" min-width="145" show-overflow-tooltip />
      <el-table-column label="订单类型" width="102"><template #default="{ row }">{{ typeName(row.orderType) }}</template></el-table-column>
      <el-table-column label="方向" width="110"><template #default="{ row }">{{ directionName(row.direction) }}</template></el-table-column>
      <el-table-column label="订单状态" width="104">
        <template #default="{ row }"><el-tag :type="reviewable(row) ? 'warning' : ['FAILED','REJECTED'].includes(row.status) ? 'danger' : row.status === 'CONFIRMED' ? 'success' : 'info'">{{ stateName(row.status) }}</el-tag></template>
      </el-table-column>
      <el-table-column label="交割状态" width="102">
        <template #default="{ row }">
          <span v-if="row.settlementStatus === 'NONE'">未生成</span>
          <el-button v-else link type="primary" @click="router.push({path:'/operation/settlements',query:{orderNo:row.orderNo,orderId:row.orderId}})">{{ settlementStates[row.settlementStatus] || '查看交割' }}</el-button>
        </template>
      </el-table-column>
      <el-table-column label="交易时间" min-width="160"><template #default="{ row }">{{ formatDateTimeMinute(row.submittedAt || row.createdAt) }}</template></el-table-column>
      <el-table-column label="操作" width="164" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="view(row)">查看</el-button>
          <el-button v-if="row.status === 'REJECTED' && row.orderType === 'ERROR_RETRY' && row.errorRecordId"
            link type="primary" @click="router.push(`/operation/trade-errors/${row.errorRecordId}`)">查看差错</el-button>
          <template v-if="reviewable(row)">
            <el-button link type="primary" :disabled="busy || !row.itemCount" @click="review(row,'submit')">下单</el-button>
            <el-button link type="danger" :disabled="busy" @click="review(row,'reject')">驳回</el-button>
          </template>
        </template>
      </el-table-column>
    </DataTable>
    <el-collapse v-model="expanded" class="overview">
      <el-collapse-item title="全平台交易概览（不随列表筛选变化）" name="charts">
        <div v-if="expanded.length" class="operation-chart-grid">
          <ChartCard title="交易金额趋势" :option="trendLineOption('交易金额', charts?.recentTradeAmountTrend, 'value')" :empty="!hasListData(charts?.recentTradeAmountTrend)" height="260" />
          <ChartCard v-for="chart in distributions" :key="chart.title" :title="chart.title" :option="metricPieOption(chart.title, chart.data)" :empty="!hasListData(chart.data)" height="260" />
        </div>
      </el-collapse-item>
    </el-collapse>
  </div>
</template>

<script setup lang="ts">
import { computed, onScopeDispose, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import ChartCard from '@/components/chart/ChartCard.vue'
import SearchPanel from '@/components/form/SearchPanel.vue'
import DataTable from '@/components/table/DataTable.vue'
import { getOperationTradeCharts, getOperationTradeOrderDetail, getOperationTradeOrders, rejectOperationTradeOrder, submitOperationTradeOrder } from '@/api/operationTrade'
import { formatDateTimeMinute } from '@/utils/format'
import { hasListData, metricPieOption, trendLineOption } from '@/utils/operationChart'
import type { TradeOrderListItem } from '@/types/trade'
import type { OperationTradeCharts } from '@/types/operation'
import { directions, directionName, orderTypes, orderStates, settlementStates, stateName, typeName, reviewable } from './orderReview'
import { confirmInstruction, rejectionReason } from './orderDialogs'

const route = useRoute()
const router = useRouter()
const orders = ref<TradeOrderListItem[]>([])
const loading = ref(false), failed = ref(false), busy = ref(false)
const total = ref(0), pageNo = ref(1), pageSize = ref(20)
const empty = { orderNo:'', customer:'', product:'', orderType:'', direction:'', status:'', settlementStatus:'' }
const filters = reactive({ ...empty })
const selects = [
  { key:'orderType', label:'订单类型', options:orderTypes }, { key:'direction', label:'交易方向', options:directions },
  { key:'status', label:'订单状态', options:orderStates }, { key:'settlementStatus', label:'交割状态', options:settlementStates },
] as const
let version = 0
onScopeDispose(() => { ++version })
const routeName = route.name
function readQuery() {
  const q = route.query
  const text = (v: unknown) => typeof v === 'string' ? v.trim() : ''
  return { orderNo:text(q.orderNo || q.tradeOrderNo), customer:text(q.customer), product:text(q.product || q.productId),
    orderType:text(q.orderType), direction:text(q.direction), status:text(q.status), settlementStatus:text(q.settlementStatus) }
}
const otherFilters = computed(() => Object.entries(readQuery()).some(([k,v]) => k !== 'orderNo' && v))
function search(values = filters, page = 1, size = pageSize.value) {
  const query = Object.fromEntries(Object.entries(values).filter(([,v]) => v))
  if (page > 1) query.pageNo = String(page)
  if (size !== 20) query.pageSize = String(size)
  const target = { path: route.path, query }
  if (router.resolve(target).fullPath === route.fullPath) return load()
  return router.replace(target)
}
function reset() { Object.assign(filters, empty); return search(empty,1,20) }
function changePage(page: number, size = pageSize.value) {
  if (!loading.value && (page !== pageNo.value || size !== pageSize.value)) search(readQuery(),page,size)
}
async function load() {
  if (route.name !== routeName) return
  const request = ++version
  const params = readQuery()
  Object.assign(filters, params)
  pageNo.value = /^\d{1,7}$/.test(String(route.query.pageNo)) ? Number(route.query.pageNo) || 1 : 1
  pageSize.value = [10,20,50,100].includes(Number(route.query.pageSize)) ? Number(route.query.pageSize) : 20
  orders.value = []
  failed.value = false
  loading.value = true
  try {
    const { data } = await getOperationTradeOrders({ ...params, pageNo:pageNo.value, pageSize:pageSize.value })
    if (request !== version) return
    if (!data.records.length && pageNo.value > 1) { await search(params,1); return }
    total.value = data.total
    orders.value = data.records
  } catch {
    if (request === version) { total.value = 0; failed.value = true }
  } finally { if (request === version) loading.value = false }
}
watch(() => route.fullPath, load, { immediate:true })
function view(row: TradeOrderListItem) {
  router.push({ path:`/operation/trades/${row.orderId}`, query:{ back:route.fullPath } })
}
async function review(row: TradeOrderListItem, action: 'submit' | 'reject') {
  if (!reviewable(row) || busy.value) return
  const request = version
  const current = () => request === version && route.name === routeName && orders.value.includes(row)
  busy.value = true
  try {
    const { data } = await getOperationTradeOrderDetail(row.orderId)
    if (!current()) return
    if (!reviewable(data) || data.orderId !== row.orderId) { ElMessage.warning('订单已变化，请重新核对'); return }
    if (action === 'submit') {
      if (!await confirmInstruction(data) || !current()) return
      await submitOperationTradeOrder(row.orderId)
    } else {
      const reason = await rejectionReason(data)
      if (!reason || !current()) return
      await rejectOperationTradeOrder(row.orderId, reason)
    }
    if (current()) ElMessage.success(`${row.orderNo} ${action === 'submit' ? '已提交' : '已驳回'}`)
  } finally {
    busy.value = false
    if (current()) await refresh()
  }
}
const expanded = ref<string[]>([])
const charts = ref<OperationTradeCharts | null>(null)
const distributions = computed(() => [
  { title:'交易类型分布', data:charts.value?.orderTypeDistribution?.map(i => ({ ...i,name:typeName(i.name) })) },
  { title:'订单状态分布', data:charts.value?.tradeStatusDistribution?.map(i => ({ ...i,name:stateName(i.name) })) },
  { title:'交割状态分布', data:charts.value?.settlementResultDistribution?.map(i => ({ ...i,name:settlementStates[i.name || ''] || i.name })) },
])
async function loadCharts() {
  if (expanded.value.length) charts.value = (await getOperationTradeCharts({ days:30 }).catch(() => null))?.data || null
}
watch(expanded, loadCharts)
function refresh() { return Promise.all([load(), loadCharts()]) }
// Refresh the list without resetting pending filters, dialog selection or the paging cursor.
let polling=false
async function syncOrders(){
 if(polling||document.hidden||busy.value||loading.value||pageNo.value!==1||route.name!==routeName)return
 const snapshot=version
 polling=true
 try{
 const {data}=await getOperationTradeOrders({...readQuery(),pageNo:1,pageSize:pageSize.value})
 if(snapshot===version&&!busy.value){orders.value=data.records;total.value=data.total}
 }catch{}finally{polling=false}
}
const tick=setInterval(syncOrders,5000)
window.addEventListener('focus',syncOrders)
onScopeDispose(()=>{clearInterval(tick);window.removeEventListener('focus',syncOrders)})
</script>

<style scoped>
.order-workspace, .order-workspace > * { min-width: 0; max-width: 100%; }
small { display:block; color:#586c84; font-size:12px; line-height:18px; }
.overview { padding: 0 20px; border-radius: 8px; background:#fff; }
.order-workspace :deep(.el-table th.el-table__cell) { background:#f5f8fc; color:#253951; }
.order-workspace :deep(.data-table__pagination) { overflow-x:auto; }
@media (max-width: 920px) { .order-workspace :deep(.data-table__pagination) { justify-content:flex-start; } }
</style>
