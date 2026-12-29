import { ElMessage } from 'element-plus'
import { createRouter, createWebHistory } from 'vue-router'
import WorkspacePage from './pages/WorkspacePage.vue'
import FactorOverviewPage from './pages/FactorOverviewPage.vue'
import DerivativeFactorPage from './pages/DerivativeFactorPage.vue'
import StyleFactorPage from './pages/StyleFactorPage.vue'
import BaseFactorPage from './pages/BaseFactorPage.vue'
import MultiFactorPage from './pages/MultiFactorPage.vue'

const customerChildren = [
  { path: '', redirect: to => `/workspace/${to.params.role}/factor-overview` },
  { path: 'factor-overview', component: FactorOverviewPage, props: { title: '因子查询' } },
  { path: 'base-factor', component: BaseFactorPage },
  { path: 'derived-factor', component: DerivativeFactorPage },
  { path: 'style-factor', component: StyleFactorPage },
  { path: 'research-handoff', component: () => import('./pages/HandoffPage.vue') },
  { path: 'multi-factor', component: MultiFactorPage }
]

const routes = [
  { path: '/403', component: () => import('./pages/AccessDenied.vue') },
  { path: '/', redirect: '/login' },
  { path: '/login', name: 'unified-login', beforeEnter: () => { location.replace('/login'); return false } },
  {
    path: '/workspace/:role',
    component: WorkspacePage,
    props: true,
    children: [
      ...customerChildren,
      { path: 'home', redirect: to => `/workspace/${to.params.role}/factor-overview` },
      { path: ':pathMatch(.*)*', redirect: to => `/workspace/${to.params.role}/factor-overview` }
    ]
  }
]

const router = createRouter({
  history: createWebHistory('/quant/'),
  routes
})

router.beforeEach((to, from) => {
  if (!to.params.role) return true
  const user = JSON.parse(sessionStorage.getItem('session') || 'null')?.account
  if (!user) return '/login'
  const canManage = ['RESEARCHER','SYSTEM_ADMIN'].includes(user.userType)
  const management = /\/(base-factor|derived-factor|style-factor|research-handoff)\/?$/i.test(to.path)
  if (to.params.role === user.userType.toLowerCase() && (!management || canManage)) return true
  if (!from.matched.length || from.path === '/login') return { path: '/403', replace: true }
  ElMessage.warning('当前账号无权访问该页面。')
  return false
})
export default router
