<template>
  <div class="client-layout">
    <WorkspaceHeader variant="client" :menus="menus" :page="menuPage" :shortcuts="shortcuts" />
    <el-main class="client-main">
      <router-view :key="route.path" />
    </el-main>
  </div>
</template>

<script setup lang="ts">
import { computed, provide, ref, watch, onMounted, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'
import WorkspaceHeader from '@/components/common/WorkspaceHeader.vue'
import { visibleNavigation } from '@/utils/navigation'
import { useUserStore } from '@/stores/user'
import { getUnreadCount } from '@/api/message'

const route = useRoute()
const userStore = useUserStore()
const staticMenus = [
  { title: '首页总览', path: '/client/home' },
  {
    path: '/client/group-market',
    title: '市场与组合',
    children: [
      { title: '基金市场', path: '/client/funds' },
      { title: '投顾组合', path: '/portfolios' },
      { title: '产品对比', path: '/client/product-compare' },
    ],
  },
  {
    path: '/client/group-account',
    title: '资产与交易',
    children: [
      { title: '我的持仓', path: '/client/positions' },
      { title: '委托查询', path: '/client/orders' },
      { title: '资产中心', path: '/client/assets' },
      { title: '收益明细', path: '/client/income' },
      { title: '费用明细', path: '/client/fees' },
      { title: '资金流水', path: '/client/cash-flows' },
    ],
  },
  {
    path: '/client/group-service',
    title: '投资服务',
    children: [
      { title: '风险测评', path: '/client/risk-assessment' },
      { title: '信息披露', path: '/client/disclosures' },
      { title: '投资报告', path: '/client/reports' },
    ],
  },
  {
    path: '/client/group-follow',
    title: '关注与消息',
    children: [
      { title: '我的关注', path: '/client/watchlist' },
      { title: '消息中心', path: '/client/messages' },
    ],
  },
  {
    path: '/client/group-smart',
    title: '智能服务',
    children: [
      { title: '智能问答', path: '/client/ai-advisor' },
    ],
  },
]
const menus = computed(() => visibleNavigation(staticMenus, userStore.roles))
const unread = ref(0)
let refreshing = false
const refreshUnread = async () => {
  if (refreshing || document.hidden) return
  refreshing = true
  try { unread.value = await getUnreadCount() } catch { /* 请求失败保留上次有效读数 */ }
  finally { refreshing = false }
}
let refreshTimer: number | undefined
onMounted(() => {
  window.addEventListener('focus', refreshUnread)
  refreshTimer = window.setInterval(refreshUnread, 30000)
})
onUnmounted(() => {
  window.removeEventListener('focus', refreshUnread)
  window.clearInterval(refreshTimer)
})
provide('refreshUnread', refreshUnread)
watch(() => route.path, refreshUnread, { immediate: true })

const shortcuts = computed(() => [
  { title: '消息中心', path: '/client/messages', count: unread.value },
  { title: '智能问答', path: '/client/ai-advisor' },
])
const menuPage = computed(() => {
  if (/^\/client\/(risk-result|suitability|agreement-sign|open-account)/.test(route.path)) return '/client/risk-assessment'
  if (route.path.startsWith('/client/trades')) return '/client/orders'
  if (route.path === '/client/buy-confirm') return '/portfolios'
  if (route.path === '/client/redeem-confirm') return '/client/positions'
  return undefined
})
</script>
