import type { RouteRecordRaw } from 'vue-router'

export const factorRoutes: RouteRecordRaw[] = [
  {
    path: 'factors',
    name: 'factor-list',
    component: () => import('@/views/factor/FactorListView.vue'),
    meta: { title: '因子列表', menuTitle: '因子库', icon: 'Grid' },
  },
  {
    path: 'factors/import',
    name: 'factor-import',
    component: () => import('@/views/factor/FactorImportView.vue'),
    meta: { title: '因子导入', menuTitle: '因子导入', icon: 'Document' },
  },
  {
    path: 'factors/:id',
    name: 'factor-detail',
    component: () => import('@/views/factor/FactorDetailView.vue'),
    meta: { hidePageTitle: true, title: '因子详情', menuTitle: '因子详情', icon: 'Document' },
  },
  {
    path: 'factor-trees',
    name: 'factor-trees',
    component: () => import('@/views/factor/FactorTreeView.vue'),
    meta: { title: '因子树', menuTitle: '因子树', icon: 'Share' },
  },
  {
    path: 'factor-import-logs',
    name: 'factor-import-logs',
    component: () => import('@/views/factor/FactorImportLogListView.vue'),
    meta: { title: '导入日志', menuTitle: '导入日志', icon: 'Document' },
  },
  {
    path: 'factor-import-logs/:id',
    name: 'factor-import-log-detail',
    component: () => import('@/views/factor/FactorImportLogDetailView.vue'),
    meta: { hidePageTitle: true, title: '导入日志详情', menuTitle: '导入日志详情', icon: 'Document' },
  },
  {
    path: 'derived-factors',
    name: 'derived-factor-list',
    component: () => import('@/views/factor/DerivedFactorListView.vue'),
    meta: { title: '衍生因子', menuTitle: '衍生因子', icon: 'TrendCharts' },
  },
  {
    path: 'derived-factors/create',
    name: 'derived-factor-create',
    component: () => import('@/views/factor/DerivedFactorCreateView.vue'),
    meta: { hidePageTitle: true, title: '创建衍生因子', menuTitle: '创建衍生因子', icon: 'TrendCharts' },
  },
  {
    path: 'derived-factors/:id',
    name: 'derived-factor-detail',
    component: () => import('@/views/factor/DerivedFactorDetailView.vue'),
    meta: { hidePageTitle: true, title: '衍生因子详情', menuTitle: '衍生因子详情', icon: 'TrendCharts' },
  },
  {
    path: 'derived-factors/:id/edit',
    name: 'derived-factor-edit',
    component: () => import('@/views/factor/DerivedFactorCreateView.vue'),
    meta: { hidePageTitle: true, title: '编辑衍生因子', menuTitle: '编辑衍生因子', icon: 'TrendCharts' },
  },
  {
    path: 'derived-factors/:id/results',
    name: 'derived-factor-results',
    component: () => import('@/views/factor/DerivedFactorResultsView.vue'),
    meta: { title: '衍生因子结果', menuTitle: '衍生因子结果', icon: 'Histogram' },
  },
  {
    path: 'style-factors',
    name: 'style-factor-list',
    component: () => import('@/views/factor/StyleFactorListView.vue'),
    meta: { title: '风格因子', menuTitle: '风格因子', icon: 'DataAnalysis' },
  },
  {
    path: 'style-factors/:id',
    name: 'style-factor-detail',
    component: () => import('@/views/factor/StyleFactorDetailView.vue'),
    meta: { hidePageTitle: true, title: '风格因子详情', menuTitle: '风格因子详情', icon: 'DataAnalysis' },
  },
  {
    path: 'style-profiles',
    name: 'style-profile-list',
    component: () => import('@/views/factor/StyleProfilesView.vue'),
    meta: { title: '基金风格画像', menuTitle: '基金风格画像', icon: 'Histogram' },
  },
  {
    path: 'factor-calculations',
    name: 'factor-calculation-list',
    component: () => import('@/views/factor/DerivedFactorCalculationListView.vue'),
    meta: { title: '计算记录', menuTitle: '计算记录', icon: 'Document' },
  },
]
