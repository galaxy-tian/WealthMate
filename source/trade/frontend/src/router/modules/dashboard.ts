import type { RouteRecordRaw } from 'vue-router'

export const dashboardRoute: RouteRecordRaw = {
  path: 'dashboard',
  name: 'main-dashboard',
  component: () => import('@/views/dashboard/DashboardView.vue'),
  meta: {
    title: '研究分析工作台',
    menuTitle: '首页看板',
    icon: 'Monitor',
  },
}
