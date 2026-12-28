<template>
  <div class="operation-page" v-loading="loading">
    <div class="settlement-metrics">
      <OperationMetricCard v-for="item in settlementMetrics" :key="item.title" v-bind="item" />
    </div>

    <SearchPanel align-actions :model="filters" :loading="loading" @search="searchSettlements" @reset="resetFilters">
      <template #extra><SourceTag source="/api/settlements" /></template>
      <div class="operation-filter-grid" @keyup.enter="searchSettlements">
        <el-form-item label="交割单号">
          <el-input v-model.trim="filters.deliveryNo" clearable placeholder="输入交割单号或片段" />
        </el-form-item>
        <el-form-item label="交易单号">
          <el-input v-model.trim="filters.orderNo" @input="filters.orderId = undefined" clearable placeholder="输入交易单号或片段" />
        </el-form-item>
        <el-form-item label="交割状态">
          <el-select v-model="filters.result" clearable placeholder="全部">
            <el-option label="待确认" value="PENDING" />
            <el-option label="成功" value="SUCCESS" />
            <el-option label="部分成功" value="PARTIAL_SUCCESS" />
            <el-option label="失败" value="FAILED" />
            <el-option label="已取消" value="CANCELLED" />
          </el-select>
        </el-form-item>
      </div>
    </SearchPanel>

    <el-alert v-if="!loading && !total && searchedOrder" type="info" :closable="false">
      未找到匹配交割。待下单或已驳回的交易单不会生成交割，已有筛选条件也可能影响结果。
      <el-button link type="primary" @click="router.push({path:'/operation/trades',query:{orderNo:searchedOrder}})">核对交易订单</el-button>
    </el-alert>
    <DataTable
      v-model:page-no="filters.pageNo"
      v-model:page-size="filters.pageSize"
      :rows="rows"
      :total="total"
      row-key="deliveryId"
      :loading="loading"
      @update:page-no="loadSettlements"
      @update:page-size="loadSettlements"
    >
      <template #header>
        <div class="operation-card-header">
          <div>
            <div class="operation-card-title">交割单列表</div>
          </div>
          <SourceTag source="/api/settlements" />
        </div>
      </template>
      <el-table-column label="交割单号" prop="deliveryNo" min-width="150" show-overflow-tooltip />
      <el-table-column label="交易单号" prop="orderNo" min-width="150" show-overflow-tooltip />
      <el-table-column label="状态" width="110">
        <template #default="{ row }"><StatusTag :value="row.result" /></template>
      </el-table-column>
      <el-table-column label="组合产品" min-width="170">
        <template #default="{ row }">{{ cleanText(row.productName) || row.productId || '-' }}</template>
      </el-table-column>
      <el-table-column label="基金" min-width="170">
        <template #default="{ row }">{{ cleanText(row.fundName) || row.fundCode || '-' }}</template>
      </el-table-column>
      <el-table-column label="账户" prop="accountNo" min-width="116" />
      <el-table-column label="方向" width="90">
        <template #default="{ row }">{{ rebalanceDirectionText(row.direction) }}</template>
      </el-table-column>
      <el-table-column label="确认金额（元）" align="right" width="152">
        <template #default="{ row }">{{ row.result === 'PENDING' ? '—' : formatMoney(row.confirmedAmount) }}</template>
      </el-table-column>
      <el-table-column label="确认份额（份）" width="160" align="right">
        <template #default="{ row }">{{ row.result === 'PENDING' ? '—' : formatMoney(row.confirmedShare) }}</template>
      </el-table-column>
      <el-table-column label="交割费用（元）" align="right" width="140">
        <template #default="{ row }">{{ row.result === 'PENDING' ? '待确认' : formatMoney(row.feeAmount) }}</template>
      </el-table-column>
      <el-table-column label="确认时间" width="150">
        <template #default="{ row }">{{ formatDateTimeMinute(row.confirmedAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="248" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="viewDetail(row)">详情</el-button>
          <template v-if="row.result === 'PENDING' && row.orderStatus === 'SUBMITTED'">
            <el-button link type="primary" @click="editor?.open(row)">登记交割结果</el-button>
            <el-button link type="primary" @click="editor?.open(row, true)">整单确认</el-button>
          </template>
          <el-button v-else link type="primary" @click="router.push({ path: '/operation/reconciliation', query: { deliveryId: row.deliveryId } })">追踪</el-button>
        </template>
      </el-table-column>
    </DataTable>
    <SettlementReportDialog ref="editor" @saved="loadSettlements" />
  </div>
</template>

<script setup lang="ts">
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import SettlementReportDialog from './SettlementReportDialog.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import StatusTag from '@/components/common/StatusTag.vue'
import SearchPanel from '@/components/form/SearchPanel.vue'
import DataTable from '@/components/table/DataTable.vue'
import { getOperationDeliveryOrders } from '@/api/operationTrade'
import { cleanText, formatDateTimeMinute, formatMoney, rebalanceDirectionText } from '@/utils/format'
import type { DeliveryOrder } from '@/types/trade'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const rows = ref<DeliveryOrder[]>([])
const editor = ref<InstanceType<typeof SettlementReportDialog>>()
const total = ref(0)
const filters = reactive<{
  deliveryNo: string
  orderNo: string
  orderId?: number
  result: string
  pageNo: number
  pageSize: number
}>({
  deliveryNo: routeQueryText(route.query.deliveryNo),
  orderNo: routeQueryText(route.query.orderNo || route.query.tradeOrderNo),
  orderId: routeQueryNumber(route.query.orderId),
  result: routeQueryText(route.query.result),
  pageNo: routeQueryNumber(route.query.pageNo) || 1,
  pageSize: routeQueryNumber(route.query.pageSize) || 20,
})

const settlementMetrics = computed(() => {
  const pageRows = rows.value
  const pending = pageRows.filter((row) => row.result === 'PENDING').length
  const success = pageRows.filter((row) => row.result === 'SUCCESS').length
  const abnormal = pageRows.filter((row) => ['FAILED', 'PARTIAL_SUCCESS', 'CANCELLED', 'CANCELED'].includes(String(row.result || '').toUpperCase())).length
  return [
    { title: '交割单总数', icon: 'list', value: total.value },
    { title: '本页待确认', icon: 'clock', value: pending },
    { title: '本页确认成功', icon: 'done', value: success },
    { title: '本页异常交割', icon: 'warning', value: abnormal },
  ]
})

function resetFilters() {
  filters.deliveryNo = ''
  filters.orderNo = ''
  filters.orderId = undefined
  filters.result = ''
  filters.pageNo = 1
  loadSettlements()
}

function viewDetail(row: DeliveryOrder) {
  router.push({ path: `/operation/settlements/${row.deliveryId}`, query: { back: route.fullPath } })
}

const searchedOrder = ref('')
function searchSettlements() {
  filters.orderId = undefined // a link pins one exact order; a new text search must not retain a hidden ID
  filters.pageNo = 1
  loadSettlements()
}
let lastRequest = 0
async function loadSettlements() {
  const seq = ++lastRequest
  rows.value = []
  searchedOrder.value = ''
  loading.value = true
  try {
    const query = { ...filters, orderNo: filters.orderNo || undefined, deliveryNo: filters.deliveryNo || undefined,
      result: filters.result || undefined }
    if (route.fullPath !== router.resolve({path: route.path, query}).fullPath)
      await router.replace({path: route.path, query})
    const res = await getOperationDeliveryOrders(query)
    if (seq !== lastRequest) return
    searchedOrder.value = query.orderNo || ''
    rows.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    if (seq === lastRequest) loading.value = false
  }
}

onMounted(loadSettlements)

function routeQueryText(value: unknown) {
  if (Array.isArray(value)) {
    return value[0] ? String(value[0]) : ''
  }
  return value ? String(value) : ''
}

function routeQueryNumber(value: unknown) {
  const text = routeQueryText(value).trim()
  if (!text) return undefined
  const numeric = Number(text)
  return Number.isFinite(numeric) ? numeric : undefined
}
</script>

<style scoped>
.settlement-metrics {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

@media (max-width: 1180px) {
  .settlement-metrics {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 720px) {
  .settlement-metrics {
    grid-template-columns: 1fr;
  }
}
</style>
