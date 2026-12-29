import type { PageQuery } from '@/types/common'

export interface ClientDisclosureQuery extends PageQuery {
  page?: number
  size?: number
  keyword?: string
  productId?: number
  disclosureType?: string
  readStatus?: string
  startDate?: string
  endDate?: string
}

export interface ClientDisclosureItem {
  disclosureId: number
  disclosureNo?: string
  title: string
  summary?: string
  disclosureType?: string
  disclosureTypeLabel?: string
  productId?: number
  productName?: string
  publishTime?: string
  read?: boolean
  readStatus?: string
  readStatusLabel?: string
  important?: boolean
  visibilityScope?: string
  visibilityScopeLabel?: string
}

export interface ClientDisclosureDetail extends ClientDisclosureItem {
  content?: string
  effectiveDate?: string
  riskLevel?: string
  riskLevelLabel?: string
  fileUrl?: string
  relatedHoldings?: string[]
  relatedRebalances?: string[]
  previousId?: number
  previousTitle?: string
  nextId?: number
  nextTitle?: string
}

export interface ClientDisclosureStats {
  total: number
  unread: number
  riskNotice: number
  investmentReport: number
  rebalanceNotice: number
}

export interface ClientReportQuery extends PageQuery {
  page?: number
  size?: number
  reportType?: string
  productId?: number
  year?: number
}

export interface ClientReportItem {
  reportId: number
  reportNo?: string
  reportTitle: string
  reportType?: string
  reportTypeLabel?: string
  reportPeriod?: string
  reportPeriodLabel?: string
  publishTime?: string
  closingAsset?: number
  periodIncome?: number
  periodReturn?: number
  riskLevel?: string
  riskLevelLabel?: string
}

export interface ClientReportStats {
  total: number
  currentYear: number
  monthly: number
  quarterly: number
}

export interface ClientReportAssetSummary {
  openingAsset?: number
  closingAsset?: number
  availableAmount?: number
  investedAmount?: number
  periodIncome?: number
  cumulativeIncome?: number
  periodReturn?: number
  cumulativeReturn?: number
  benchmarkReturn?: number
  netCashFlow?: number
}

export interface ClientReportCurve {
  date: string
  assetValue?: number
  cumulativeIncome?: number
  benchmarkReturn?: number
  periodIncome?: number
}

export interface ClientReportPosition {
  productId?: number
  productName?: string
  openingMarketValue?: number
  closingMarketValue?: number
  holdingRatio?: number
  periodIncome?: number
  incomeContribution?: number
  buyAmount?: number
  redeemAmount?: number
}

export interface ClientReportAllocation {
  allocationDate?: string
  snapshotType?: string
  snapshotTypeLabel?: string
  assetType?: string
  assetTypeLabel?: string
  assetRatio?: number
  assetValue?: number
}

export interface ClientReportRiskMetric {
  annualVolatility?: number
  maxDrawdown?: number
  sharpeRatio?: number
  concentration?: number
  riskLevel?: string
  riskLevelLabel?: string
  riskChange?: string
}

export interface ClientReportFee {
  feeType?: string
  feeTypeLabel?: string
  feeAmount?: number
}

export interface ClientReportTrade {
  tradeType?: string
  tradeTypeLabel?: string
  tradeCount?: number
  totalAmount?: number
  confirmedAmount?: number
  failedCount?: number
}

export interface ClientReportDetail extends ClientReportItem {
  dataVersion?:number
  generatedBy?:string
  viewCount?:number
  accountId?: number
  customerName?: string
  accountNoMasked?: string
  periodStart?: string
  periodEnd?: string
  generatedAt?: string
  summary?: string
  advisorSummary?: string
  riskNotice?: string
  assetSummary?: ClientReportAssetSummary
  riskMetric?: ClientReportRiskMetric
  curves?: ClientReportCurve[]
  positions?: ClientReportPosition[]
  allocations?: ClientReportAllocation[]
  fees?: ClientReportFee[]
  trades?: ClientReportTrade[]
  rebalanceRecords?: string[]
}
