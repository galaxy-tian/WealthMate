import type { RouteRecordRaw } from 'vue-router'
import { accountRoute } from '@/utils/accountNavigation'
import ClientLayout from '@/layouts/ClientLayout.vue'

export const clientRoute: RouteRecordRaw = {
  path: '/',
  component: ClientLayout,
  children: [
    accountRoute('client'),
    {
      path: 'client/home',
      name: 'client-home',
      component: () => import('@/views/client/HomeView.vue'),
      meta: { title: '首页总览' },
    },
    {
      path: 'client/coming-soon',
      name: 'client-coming-soon',
      component: () => import('@/views/client/ComingSoonView.vue'),
      meta: { title: '即将上线' },
    },
    {
      path: 'client/funds',
      name: 'client-fund-market',
      component: () => import('@/views/fund/FundMarketView.vue'),
      meta: { title: '基金市场' },
    },
    {
      path: 'client/funds/:id',
      name: 'client-fund-detail',
      component: () => import('@/views/fund/FundDetailView.vue'),
      meta: { title: '基金详情' },
    },
    {
      path: 'portfolios',
      name: 'portfolio-list',
      component: () => import('@/views/portfolio/PortfolioListView.vue'),
      meta: { title: '投顾组合' },
    },
    {
      path: 'client/portfolios',
      redirect: '/portfolios',
    },
    {
      path: 'client/portfolio-products',
      redirect: '/portfolios',
    },
    {
      path: 'portfolios/:id',
      name: 'portfolio-detail',
      component: () => import('@/views/portfolio/PortfolioDetailView.vue'),
      meta: { title: '投顾组合详情' },
    },
    {
      path: 'client/portfolios/:id',
      redirect: (to) => ({ path: `/portfolios/${to.params.id}`, query: to.query }),
    },
    {
      path: 'client/portfolio-products/:id',
      redirect: (to) => ({ path: `/portfolios/${to.params.id}`, query: to.query }),
    },
    {
      path: 'client/risk-assessment',
      name: 'client-risk-assessment',
      component: () => import('@/views/client/RiskAssessmentView.vue'),
      meta: { title: '风险测评' },
    },
    {
      path: 'client/risk-result',
      name: 'client-risk-result',
      component: () => import('@/views/client/RiskResultView.vue'),
      meta: { title: '风险测评结果' },
    },
    {
      path: 'client/suitability',
      name: 'client-suitability',
      component: () => import('@/views/client/SuitabilityCheckView.vue'),
      meta: { title: '适当性检查' },
    },
    {
      path: 'client/agreement-sign',
      name: 'client-agreement-sign',
      component: () => import('@/views/client/AgreementSignView.vue'),
      meta: { title: '协议签署' },
    },
    {
      path: 'client/open-account',
      name: 'client-open-account',
      component: () => import('@/views/client/OpenAccountView.vue'),
      meta: { title: '财富账户开户' },
    },
    {
      path: 'client/buy-confirm',
      name: 'client-buy-confirm',
      component: () => import('@/views/trade/BuyConfirmView.vue'),
      meta: { title: '组合买入确认' },
    },
    {
      path: 'client/redeem-confirm',
      name: 'client-redeem-confirm',
      component: () => import('@/views/trade/RedeemConfirmView.vue'),
      meta: { title: '组合赎回确认' },
    },
    {
      path: 'client/trades',
      name: 'client-trades',
      component: () => import('@/views/client/ClientOrderListView.vue'),
      meta: { title: '交易记录' },
    },
    {
      path: 'client/orders',
      name: 'client-orders',
      component: () => import('@/views/client/ClientOrderListView.vue'),
      meta: { title: '委托查询' },
    },
    {
      path: 'client/orders/:id',
      name: 'client-order-detail',
      component: () => import('@/views/client/ClientOrderDetailView.vue'),
      meta: { title: '委托详情' },
    },
    {
      path: 'client/trades/:id',
      name: 'client-trade-detail',
      component: () => import('@/views/client/ClientOrderDetailView.vue'),
      meta: { title: '订单详情' },
    },
    {
      path: 'client/positions',
      name: 'client-positions',
      component: () => import('@/views/client/ClientPositionListView.vue'),
      meta: { title: '我的持仓' },
    },
    {
      path: 'client/holdings',
      redirect: '/client/positions',
    },
    {
      path: 'client/positions/:id',
      name: 'client-position-detail',
      component: () => import('@/views/client/ClientPositionDetailView.vue'),
      meta: { title: '持仓详情' },
    },
    {
      path: 'client/holdings/:id',
      redirect: (to) => ({ path: `/client/positions/${to.params.id}`, query: to.query }),
    },
    {
      path: 'client/assets',
      name: 'client-assets',
      component: () => import('@/views/asset/AssetCenterView.vue'),
      meta: { title: '资产中心' },
    },
    {
      path: 'client/income',
      name: 'client-income',
      component: () => import('@/views/asset/IncomeAndFlowView.vue'),
      meta: { title: '收益明细' },
    },
    {
      path: 'client/fees',
      name: 'client-fees',
      component: () => import('@/views/client/ClientFeeView.vue'),
      meta: { title: '费用明细' },
    },
    {
      path: 'client/cash-flows',
      name: 'client-cash-flows',
      component: () => import('@/views/asset/IncomeAndFlowView.vue'),
      meta: { title: '资金流水' },
    },
    {
      path: 'client/watchlist',
      name: 'client-watchlist',
      component: () => import('@/views/client/WatchlistView.vue'),
      meta: { title: '我的关注' },
    },
    {
      path: 'client/messages',
      name: 'client-messages',
      component: () => import('@/views/client/MessageCenterView.vue'),
      meta: { title: '消息中心' },
    },
    {
      path: 'client/disclosures',
      name: 'client-disclosures',
      component: () => import('@/views/client/DisclosureListView.vue'),
      meta: { title: '信息披露' },
    },
    {
      path: 'client/disclosures/:id',
      name: 'client-disclosure-detail',
      component: () => import('@/views/client/DisclosureDetailView.vue'),
      meta: { title: '披露详情' },
    },
    {
      path: 'client/reports',
      name: 'client-reports',
      component: () => import('@/views/client/ReportListView.vue'),
      meta: { title: '投资报告' },
    },
    {
      path: 'client/reports/:id',
      name: 'client-report-detail',
      component: () => import('@/views/client/ReportDetailView.vue'),
      meta: { title: '投资报告详情' },
    },
    {
      path: 'client/product-compare',
      name: 'client-product-compare',
      component: () => import('@/views/compare/ProductCompareView.vue'),
      meta: { title: '产品对比' },
    },
    {
      path: 'client/ai-advisor',
      name: 'client-ai-advisor',
      component: () => import('@/views/client/AiAdvisorView.vue'),
      meta: { title: '智能投顾助手' },
    },
    {
      path: 'client/ai-assistant',
      redirect: '/client/ai-advisor',
    },
    {
      path: 'client/profile',
      name: 'client-profile',
      redirect: { path: '/client/me', query: { tab: 'investor' } },
      meta: { title: '个人中心' },
    },
  ],
}
