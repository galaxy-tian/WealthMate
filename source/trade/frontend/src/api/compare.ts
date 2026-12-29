import { getFundAnalytics, getFundCharts } from '@/api/fund'
import { getPortfolioCharts, getPortfolioPerformanceSummary, getClientProductDetail, getClientProductRule } from '@/api/portfolio'

export function getFundComparePayload(fundId: number) {
  return Promise.all([getFundAnalytics(fundId, { days: 365 }), getFundCharts(fundId, { days: 365 })])
}

export function getPortfolioComparePayload(productId: number) {
  return Promise.all([
    getClientProductDetail(productId),
    getPortfolioPerformanceSummary(productId),
    getPortfolioCharts(productId),
    getClientProductRule(productId),
  ])
}
