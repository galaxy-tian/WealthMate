<template>
  <div class="main-layout">
    <WorkspaceHeader variant="research" :menus="desk ? deskMenus : menus" :external="desk">
      <a v-if="hasResearch && !desk" class="wm-link" href="/research.html">基金研究工作台</a>
    </WorkspaceHeader>
    <el-main class="main-content">
      <div v-if="showPageTitle" class="page-heading">
        <div>
          <h1>{{ pageTitle }}</h1>
        </div>
      </div>
      <router-view />
    </el-main>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import WorkspaceHeader from '@/components/common/WorkspaceHeader.vue'
import { visibleNavigation } from '@/utils/navigation'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const userStore = useUserStore()
// 基金 HTML、因子 Vue 与数据中心有不同的入口。跨应用跳转需要完整加载各自的页面。
const desk = computed(() => route.meta.accountWorkspace === 'research' &&
  userStore.roles.includes('RESEARCHER') && route.query.from !== 'data')
const deskMenus = [
  { title: '首页', path: '/research.html' },
  { title: '基金研究', path: '/research.html#funds' },
  { title: '因子管理', path: '/quant/workspace/researcher/factor-overview' },
  { title: '研究成果跟踪', path: '/research.html#progress' },
  { title: '投后跟踪', path: '/research.html#monitor' },
]
const staticMenus = [
  { title: '首页看板', path: '/dashboard' },
  {
    title: '基金研究',
    path: '/research-root',
    children: [
      { title: '基金市场', path: '/funds' },
      { title: '基金公司', path: '/fund-companies' },
      { title: '基金经理', path: '/fund-managers' },
      { title: '研究组合', path: '/research-baskets' },
      { title: '产品对比', path: '/product-compare' },
    ],
  },
  {
    title: '因子管理',
    path: '/factors-root',
    children: [
      { title: '因子库', path: '/factors' },
      { title: '因子导入', path: '/factors/import' },
      { title: '因子树', path: '/factor-trees' },
      { title: '衍生因子', path: '/derived-factors' },
      { title: '风格因子', path: '/style-factors' },
      { title: '基金风格画像', path: '/style-profiles' },
    ],
  },
  {
    title: '数据中心',
    path: '/data-center-root',
    children: [
      { title: '基金数据管理', path: '/fund-data' },
      { title: '计算记录', path: '/factor-calculations' },
      { title: '因子导入日志', path: '/factor-import-logs' },
    ],
  },
  { title: '日志审计', path: '/system/operation-logs' },
]
const menus = computed(() => visibleNavigation(staticMenus, userStore.roles))
const hasResearch = !!sessionStorage.getItem('session')
const pageTitle = computed(() => (route.meta.title as string) || '研究分析工作台')
// 菜单页以当前导航项作为标题，详情和非菜单页面保留路由标题。
const showPageTitle = computed(() => route.meta.hidePageTitle !== true &&
  !menus.value.some(item => item.children?.some(child => child.path === route.path)) &&
  route.path !== '/system/operation-logs')
</script>
