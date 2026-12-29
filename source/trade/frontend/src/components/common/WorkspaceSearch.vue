<template>
  <button class="wm-icon" aria-label="工作台搜索" title="工作台搜索" type="button" @click="visible = true">
    <svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="10" cy="10" r="7"/><path d="m15 15 6 6"/></svg>
  </button>
  <el-dialog v-model="visible" append-to-body :title="term ? '搜索结果' : '工作台搜索'"
             width="min(680px, 94vw)" @opened="input?.focus()" @close="clear">
    <el-input ref="input" v-model="text" clearable aria-label="搜索关键词" @keyup.enter="run"
              :placeholder="client ? '搜索基金、组合、委托、披露' : '搜索订单、交割、客户、组合、基金等'">
        <template #append><el-button :icon="Search" :disabled="!text.trim()" @click="run">搜索</el-button></template>
      </el-input>
      <div v-if="term" v-loading="loading" class="search-results">
        <p v-if="failed.length" role="alert">{{ failed.join('、') }}读取失败，请重新搜索。</p>
        <el-empty v-if="term && !loading && !groups.length && !failed.length" :description="`没有找到与“${term}”匹配的记录`" :image-size="68" />
        <template v-if="groups.length">
          <el-tabs v-model="active">
            <el-tab-pane v-for="g in groups" :key="g.name" :name="g.name" :label="`${g.name} (${g.total})`" />
          </el-tabs>
          <div v-if="group" class="hits">
            <component v-for="item in group.items" :key="item.id" :is="item.path ? 'router-link' : 'div'" :to="item.path" class="hit" @click="item.path && (visible = false)">
              <strong>{{ item.title }}</strong><span>{{ item.label }}</span>
            </component>
            <el-pagination v-if="group.total > size" layout="total, prev, pager, next" :page-size="size" :total="group.total"
              :current-page="group.page" :disabled="loading" @current-change="more" />
          </div>
        </template>
      </div>
    </el-dialog>
</template>

<script setup lang="ts">
import { computed, onScopeDispose, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { Search } from '@element-plus/icons-vue'
import { getFunds } from '@/api/fund'
import { getClientProducts, getPortfolioProducts } from '@/api/portfolio'
import { getClientOrders } from '@/api/clientC2'
import { getClientDisclosures } from '@/api/clientDisclosureReport'
import { getOperationTradeOrders, getOperationDeliveryOrders } from '@/api/operationTrade'
import { getWealthAccounts } from '@/api/accountRebalance'
import { getTradeErrorTasks } from '@/api/tradeError'
import { getStrategies } from '@/api/strategy'
import { getRebalanceTasks } from '@/api/rebalance'
import { stateName, settlementStates } from '@/views/operation/trade/orderReview'
import type { ApiResponse, PageResult } from '@/types/common'

const { client } = defineProps<{client:boolean}>()
const route = useRoute()
const text = ref(''), term = ref(''), visible = ref(false), loading = ref(false), active = ref('')
const input = ref<{ focus: () => void }>()
const size = 8
interface Hit {id:number; title?:string; label?:string; path?:string}
interface Group {name:string; total:number; page:number; items:Hit[]}
const groups = ref<Group[]>([]), failed = ref<string[]>([])
const group = computed(() => groups.value.find(item => item.name === active.value))
let version = 0
function clear() {
  term.value = ''
  ++version
  groups.value = []
  failed.value = []
  loading.value = false
}
watch(() => route.fullPath, () => { visible.value = false; text.value = ''; clear() })
onScopeDispose(clear)

function sources(keyword:string, pageNo:number) {
  const paging = { pageNo, pageSize:size }
  const params = { ...paging, keyword }
  function source<T>(name:string, read:() => Promise<ApiResponse<PageResult<T>>>, map:(row:T) => Hit) {
    return {name, async load():Promise<Group> {
      const {data} = await read()
      return {name, total:data.total, page:pageNo, items:data.records.map(map)}
    }}
  }
  const funds = source('基金', () => getFunds(params), r => ({id:r.fundId, title:r.fundName,
    label:[r.fundCode,r.companyName].filter(Boolean).join(' · '), path:client ? `/client/funds/${r.fundId}` : `/operation/funds/${r.fundId}`}))
  if (client) return [
    source('组合', () => getClientProducts({...params, status:'LISTED'}), r => ({id:r.productId,title:r.productName,label:r.productCode,path:`/portfolios/${r.productId}`})),
    funds,
    source('我的委托', () => getClientOrders(params), r => ({id:r.orderId,title:r.orderNo,label:`${r.productName} · ${r.statusLabel}`,path:`/client/orders/${r.orderId}`})),
    source('信息披露', () => getClientDisclosures(params), r => ({id:r.disclosureId,title:r.title,label:r.productName,path:`/client/disclosures/${r.disclosureId}`})),
  ]
  return [
    source('订单', () => getOperationTradeOrders({...paging, orderNo:keyword}), r => ({id:r.orderId,title:r.orderNo,label:`${r.accountNo} · ${stateName(r.status)}`,path:`/operation/trades/${r.orderId}`})),
    source('交割', () => getOperationDeliveryOrders({...paging, deliveryNo:keyword}), r => ({id:r.deliveryId!, title:r.deliveryNo,label:`${r.orderNo} · ${settlementStates[r.result || ''] || '查看'}`,path:`/operation/settlements/${r.deliveryId}`})),
    source('客户', () => getWealthAccounts(params), r => ({id:r.wealthAccountId,title:r.customerName,label:r.accountNo,path:`/operation/wealth-accounts/${r.wealthAccountId}`})),
    source('组合', () => getPortfolioProducts(params), r => ({id:r.productId,title:r.productName,label:r.productCode,path:`/operation/products/${r.productId}`})),
    source('策略', () => getStrategies(params), r => ({id:r.strategyId,title:r.strategyName,label:r.strategyCode,path:`/operation/strategies/${r.strategyId}`})),
    source('调仓', () => getRebalanceTasks(params), r => ({id:r.taskId,title:r.taskName,label:r.taskNo,path:`/operation/rebalance/${r.taskId}`})),
    source('差错', () => getTradeErrorTasks(params), r => ({id:r.errorId,title:r.errorNo,label:r.orderNo,path:`/operation/trade-errors/${r.errorId}`})),
    funds,
  ]
}
async function run() {
  if (!text.value.trim()) return
  clear()
  const current = version
  term.value = text.value.trim()
  visible.value = loading.value = true
  const queries = sources(term.value,1)
  const result = await Promise.allSettled(queries.map(q => q.load()))
  if (current !== version) return
  result.forEach((r,i) => {
    if (r.status === 'rejected') failed.value.push(queries[i].name)
    else if (r.value.items.length) groups.value.push(r.value)
  })
  active.value = groups.value[0]?.name || ''
  loading.value = false
}
async function more(page:number) {
  const item = group.value
  if (!item || loading.value || page === item.page) return
  const query = sources(term.value,page).find(q => q.name === item.name)
  if (!query) return
  const current = ++version
  loading.value = true
  try {
    const result = await query.load()
    if (current === version) Object.assign(item, result)
  } finally { if (current === version) loading.value = false }
}
</script>

<style scoped>
.search-results { min-height:125px; margin-top:12px; max-height:65vh; overflow:auto; }
.hit { display:flex; flex-wrap:wrap; justify-content:space-between; gap:8px; padding:12px 8px; border-bottom:1px solid #e6ecf4; color:#203655; text-decoration:none; overflow-wrap:anywhere; }
.hit span { color:#536784; }
a.hit:hover, a.hit:focus { color:var(--el-color-primary); background:#f1f6ff; }
.el-pagination { justify-content:flex-end; margin-top:16px; }
</style>
