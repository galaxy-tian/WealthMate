import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { ElMessage } from 'element-plus'
import { PAGE_DENIED } from '@/constants/permissions'
import { useAuthStore } from '@/stores/auth'
import { useMenuStore } from '@/stores/menu'
import { useUserStore } from '@/stores/user'
import { canAccessPath, defaultEntryPath } from '@/utils/workspaceAccess'
import LoginView from '@/views/login/LoginView.vue'
import MainLayout from '@/layouts/MainLayout.vue'
import { dashboardRoute } from '@/router/modules/dashboard'
import { accountRoute, legacyAccountPath } from '@/utils/accountNavigation'
import { clientRoute } from '@/router/modules/client'
import { operationRoute } from '@/router/modules/operation'
import { factorRoutes } from '@/router/modules/factor'
import { researchRoutes } from '@/router/modules/research'

const routes: RouteRecordRaw[] = [
  {
    path: '/me',
    name: 'personal-account',
    component: () => import('@/views/account/PersonalAccountView.vue'),
    meta: { title: '个人中心' },
  },
  { path: '/403', component: () => import('@/views/AccessDenied.vue') },
  {
    path: '/login',
    name: 'login',
    component: LoginView,
    meta: { public: true, title: '登录' },
  },
  {
    path: '/',
    component: MainLayout,
    children: [
      {
        path: '',
        redirect: '/login',
      },
      dashboardRoute,
      ...researchRoutes,
      ...factorRoutes,
      accountRoute('research'),
    ],
  },
  clientRoute,
  operationRoute,
  {
    path: '/:pathMatch(.*)*',
    redirect: '/dashboard',
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach(async (to, from) => {
  const authStore = useAuthStore()
  const userStore = useUserStore()
  const menuStore = useMenuStore()

  if (to.path === '/login') {
    if (authStore.isLoggedIn) {
      if (!userStore.userId) {
        try {
          await userStore.fetchUserInfo()
        } catch {
          authStore.clearToken()
          menuStore.clearMenus()
          userStore.clearUserInfo()
          return true
        }
      }
      const path = defaultEntryPath(userStore.roles)
      if (path === '/research.html') {
        window.location.replace(path)
        return false
      }
      return path
    }
    return true
  }

  if (to.matched.some((record) => record.meta.public)) {
    return true
  }

  if (!authStore.isLoggedIn) {
    return {
      path: '/login',
      query: { redirect: to.fullPath },
    }
  }

  if (!userStore.userId) {
    try {
      await userStore.fetchUserInfo()
    } catch {
      authStore.clearToken()
      menuStore.clearMenus()
      userStore.clearUserInfo()
      return {
        path: '/login',
        query: { redirect: to.fullPath },
      }
    }
  }

  if (to.path === '/me') {
    return { path: legacyAccountPath(userStore.roles, to.query.from), query: to.query, replace: true }
  }

  // 用别名对应的实际页面校验权限，与导航栏使用相同的路径规则。
  const target = to.matched[to.matched.length - 1]?.aliasOf?.path ?? to.path
  if (!canAccessPath(target, userStore.roles)) {
    // An address-bar navigation has no previous view to keep. Never mount the protected component.
    if (!from.matched.length || from.path === '/login') return { path: '/403', replace: true }
    ElMessage.warning({ message: PAGE_DENIED, grouping: true })
    return false
  }

  return true
})


router.afterEach(to => {
  document.title = (to.meta.title ? to.meta.title + ' · ' : '') + '富伴WealthMate'
})

export default router
