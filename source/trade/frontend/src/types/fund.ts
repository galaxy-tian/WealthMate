import type { PageQuery } from '@/types/common'

export interface FundQuery extends PageQuery {
  keyword?: string
  fundCode?: string
  fundName?: string
  fundType?: string
  riskLevel?: number
  tagCodes?: string[]
  tagCodeCount?: number
}

export interface FundListItem {
  fundId: number
  fundCode: string
  fundName: string
  fundType?: string | null
  riskLevel?: number | null
  companyName?: string | null
  inceptionDate?: string | null
  return1m?: number | null
  return1y?: number | null
  latestNav?: number | null
}

export interface FundCompany {
  companyId: number
  companyCode?: string | null
  companyName?: string | null
  establishDate?: string | null
  manageScale?: number | null
  description?: string | null
  fundCount?: number | null
  managerCount?: number | null
  tags?: FundTag[]
}

export interface FundCompanyDetail {
  company?: FundCompany | null
  fundCount?: number | null
  funds?: FundListItem[]
  riskLevelDistribution?: DistributionItem[]
  fundTypeDistribution?: DistributionItem[]
}

export interface FundManager {
  managerId: number
  managerCode?: string | null
  managerName?: string | null
  gender?: string | null
  education?: string | null
  experienceYears?: number | null
  description?: string | null
  profile?: string | null
  qualificationDate?: string | null
  introduction?: string | null
  managedFundCount?: number | null
  averageReturn1y?: number | null
  averageMaxDrawdown?: number | null
  averageSharpeRatio?: number | null
  currentFunds?: FundListItem[]
  historicalFunds?: FundListItem[]
}

export interface FundTag {
  tagCode?: string
  tagName?: string
  tagType?: string
}

export interface ResearchBasket {
  basketId: number
  basketName?: string | null
  description?: string | null
  fundCount?: number | null
  createdAt?: string | null
  funds?: FundListItem[]
}

export interface FundNav {
  navDate: string
  nav?: number | null
  accumulatedNav?: number | null
  dailyGrowthRate?: number | null
}

export interface FundReturnMetrics {
  returnDate?: string
  return1w?: number | null
  return1m?: number | null
  return3m?: number | null
  return6m?: number | null
  return1y?: number | null
  return3y?: number | null
  returnSinceInception?: number | null
}

export interface FundRiskMetrics {
  metricDate?: string
  volatility?: number | null
  maxDrawdown?: number | null
  sharpeRatio?: number | null
  standardDeviation?: number | null
  downsideDeviation?: number | null
  beta?: number | null
}

export interface FundHolding {
  id?: number
  fundId?: number
  reportDate?: string
  holdingName?: string
  holdingCode?: string
  holdingType?: string
  marketValue?: number | null
  ratio?: number | null
}

export interface FundIndustryAllocation {
  id?: number
  fundId?: number
  reportDate?: string
  industryName?: string
  ratio?: number | null
}

export interface FundAnnouncement {
  announcementId?: number
  id?: number
  fundId?: number
  title?: string
  announcementType?: string
  content?: string
  publishTime?: string
  status?: string
}

export interface DistributionItem {
  name: string
  code?: string
  value: number
}

export interface ManagerTimelineItem {
  managerName?: string
  startDate?: string
  endDate?: string
}

export interface FundAnalytics {
  fund?: FundListItem | null
  company?: FundCompany | null
  managers?: FundManager[]
  tags?: FundTag[]
  latestNav?: FundNav | null
  navSeries?: FundNav[]
  returnMetrics?: FundReturnMetrics | null
  riskMetrics?: FundRiskMetrics | null
  holdings?: FundHolding[]
  industryAllocation?: FundIndustryAllocation[]
  announcements?: FundAnnouncement[]
  dataSource?: Record<string, string>
}

export interface FundCharts {
  navChart?: FundNav[]
  returnMetrics?: FundReturnMetrics | null
  riskMetrics?: FundRiskMetrics | null
  holdingPie?: DistributionItem[]
  industryPie?: DistributionItem[]
  managerTimeline?: ManagerTimelineItem[]
  dataSource?: Record<string, string>
}
