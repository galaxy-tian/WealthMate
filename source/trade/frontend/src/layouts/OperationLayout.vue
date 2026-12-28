<template>
  <div class="operation-layout operation-shell">
    <WorkspaceHeader variant="operation" :menus="menus" :page="menuPage" :secondary-menus="systemMenus" :shortcuts="shortcuts" />
    <el-main class="operation-main">
      <div v-if="showPageTitle" class="operation-page-title">
        <h1>{{ pageTitle }}</h1>
      </div>
      <router-view :key="pageKey" />
    </el-main>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import WorkspaceHeader from '@/components/common/WorkspaceHeader.vue'
import { visibleNavigation } from '@/utils/navigation'
import { systemRoutes } from '@/router/modules/system'
import { useUserStore } from '@/stores/user'
import { getOperationDashboardSummary } from '@/api/operationDashboard'

const route = useRoute()
const userStore = useUserStore()
const staticMenus = [
  { title: '工作台', path: '/operation/workbench' },
  {
    title: '策略管理',
    path: '/operation/strategies-root',
    children: [
      { title: '策略再平衡', path: '/operation/strategy-rebalance' },
      { title: '再平衡任务', path: '/operation/rebalance-tasks' },
      { title: '策略监控', path: '/operation/strategy-monitor' },
      { title: '投研交接', path: '/operation/handoff' },
      { title: '策略列表', path: '/operation/strategies' },
      { title: '策略回测', path: '/operation/strategy-backtests' },
      { title: '回测对比', path: '/operation/backtests/compare' },
    ],
  },
  {
    title: '调仓管理',
    path: '/operation/rebalance-root',
    children: [
      { title: '调仓审批', path: '/operation/rebalance/approval' },
      { title: '组合调仓计划', path: '/operation/rebalance' },
      { title: '账户调仓', path: '/operation/account-rebalance' },
    ],
  },
  {
    title: '交易管理',
    path: '/operation/trade-root',
    children: [
      { title: '交易订单', path: '/operation/trades' },
      { title: '交割单管理', path: '/operation/settlements' },
      { title: '资金与调仓', path: '/operation/funding' },
      { title: '交易通道', path: '/operation/trade-channel' },
      { title: '投顾服务费管理', path: '/operation/advice-billing' },
      { title: '差错处理', path: '/operation/trade-errors' },
      { title: '对账与账务追踪', path: '/operation/reconciliation' },
    ],
  },
  {
    title: '组合产品管理',
    path: '/operation/products-root',
    children: [
      { title: '组合产品列表', path: '/operation/products' },
      { title: '审核上架', path: '/operation/products/approvals' },
      { title: '信息披露', path: '/operation/products/disclosures' },
    ],
  },
  {
    title: '客户管理',
    path: '/operation/customer-root',
    children: [
      { title: '财富账户', path: '/operation/wealth-accounts' },
    ],
  },
  {
    title: '风险管理',
    path: '/operation/risk-root',
    children: [
      { title: '风险预警', path: '/operation/strategy-warnings' },
    ],
  },
]
const menus = computed(() => visibleNavigation(staticMenus, userStore.roles))
// 系统页延用运营主导航，保留 /system 的管理员鉴权和原地址。
const systemMenus = computed(() => route.path.startsWith('/system/')
  ? visibleNavigation(systemRoutes.map(item => ({ title: String(item.meta?.title), path: item.path })), userStore.roles)
  : undefined)
const pendingTasks = ref(0)
const openWarnings = ref(0)
// 异常详情是列表内的抽屉。保留独立详情链接，但不重新创建整个对账工作区。
const pageKey = computed(() => route.name === 'operation-reconciliation-issue-detail'
  ? '/operation/reconciliation'
  : route.path)
const pendingProducts = ref(0)
let refreshId = 0
async function refreshCounts() {
  const id = ++refreshId
  const res = await getOperationDashboardSummary().catch(() => null)
  if (!res || refreshId !== id) return
  pendingTasks.value = res.data.pendingRebalanceTaskCount || 0
  pendingProducts.value = res.data.pendingApprovalProductCount || 0
  openWarnings.value = res.data.riskWarningCount || 0
}
watch(pageKey, refreshCounts, { immediate: true })
onMounted(() => window.addEventListener('focus', refreshCounts))
onUnmounted(() => window.removeEventListener('focus', refreshCounts))
const shortcuts = computed(() => {
  const reviewer = userStore.roles.some(r => ['ADMIN','SUPER_ADMIN','OPERATION_ADMIN','RISK_OPERATOR'].includes(r))
  return [
    { title: '待处理预警', path: '/operation/strategy-warnings', count: openWarnings.value },
    { title: reviewer ? '调仓待审批' : '查看调仓进度', path: '/operation/rebalance/approval', count: reviewer ? pendingTasks.value : undefined },
    { title: reviewer ? '产品待审核' : '查看审核进度', path: '/operation/products/approvals', count: reviewer ? pendingProducts.value : undefined },
  ]
})
const detailParents: Record<string, string> = {
  'operation-strategy-monitor-detail': '/operation/strategy-monitor',
  'operation-strategy-rebalance-detail': '/operation/strategy-rebalance',
  'operation-strategy-backtest': '/operation/strategy-backtests',
  'operation-backtest-detail': '/operation/strategy-backtests',
  'operation-backtest-report': '/operation/strategy-backtests',
}
const menuPage = computed(() => detailParents[String(route.name)])
const pageTitle = computed(() => (route.meta.title as string) || '运营管理工作台')
// 菜单页以当前导航项作为标题，详情和非菜单页面保留路由标题。
const showPageTitle = computed(() => route.meta.hidePageTitle !== true &&
  !menus.value.some(item => item.children?.some(child => child.path === route.path)))
</script>
