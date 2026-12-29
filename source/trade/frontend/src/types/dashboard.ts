import type { ChartMetricItem, ChartTrendItem } from '@/types/common'

export interface DashboardSummary {
  fundCount: number
  portfolioProductCount: number
  strategyCount: number
  customerCount: number
  wealthAccountCount: number
  tradeOrderCount: number
  todayTradeOrderCount: number
  pendingApprovalProductCount: number
  riskWarningCount: number
  failedDeliveryCount: number
}

export interface DashboardCharts {
  fundTypeDistribution: ChartMetricItem[]
  productRiskLevelDistribution: ChartMetricItem[]
  customerRiskLevelDistribution: ChartMetricItem[]
  tradeStatusDistribution: ChartMetricItem[]
  recentTradeCountTrend: ChartTrendItem[]
  recentTradeAmountTrend: ChartTrendItem[]
  productPerformanceTrend?: ChartTrendItem[]
  warningTrend?: ChartTrendItem[]
}
