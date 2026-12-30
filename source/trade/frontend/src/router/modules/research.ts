import type { RouteRecordRaw } from 'vue-router'

export const researchRoutes: RouteRecordRaw[] = [
  {
    path: 'fund-data',
    name: 'fund-data-admin',
    component: () => import('@/views/fund/FundDataAdmin.vue'),
    meta: { title: '基金数据管理', hidePageTitle: true },
  },
  {
    path: 'funds',
    name: 'fund-market',
    component: () => import('@/views/fund/FundMarketView.vue'),
    meta: { title: '基金市场' },
  },
  {
    path: 'funds/:id',
    name: 'fund-detail',
    component: () => import('@/views/fund/FundDetailView.vue'),
    meta: { hidePageTitle: true, title: '基金详情' },
  },
  {
    path: 'fund-companies',
    name: 'fund-company-list',
    component: () => import('@/views/fund/FundCompanyListView.vue'),
    meta: { title: '基金公司' },
  },
  {
    path: 'fund-companies/:id',
    name: 'fund-company-detail',
    component: () => import('@/views/fund/FundCompanyDetailView.vue'),
    meta: { hidePageTitle: true, title: '基金公司详情' },
  },
  {
    path: 'fund-managers',
    name: 'fund-manager-list',
    component: () => import('@/views/fund/FundManagerListView.vue'),
    meta: { title: '基金经理' },
  },
  {
    path: 'fund-managers/:id',
    name: 'fund-manager-detail',
    component: () => import('@/views/fund/FundManagerDetailView.vue'),
    meta: { hidePageTitle: true, title: '基金经理详情' },
  },
  {
    path: 'research-baskets',
    name: 'research-basket-list',
    component: () => import('@/views/fund/ResearchBasketListView.vue'),
    meta: { title: '研究组合' },
  },
  {
    path: 'research-baskets/:id',
    name: 'research-basket-detail',
    component: () => import('@/views/fund/ResearchBasketDetailView.vue'),
    meta: { hidePageTitle: true, title: '研究组合详情' },
  },
  {
    path: 'product-compare',
    name: 'product-compare',
    component: () => import('@/views/compare/ProductCompareView.vue'),
    meta: { title: '基金 / 组合对比', hidePageTitle: true },
  },
]
