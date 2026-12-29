import type { PageQuery } from '@/types/common'

export interface PortfolioQuery extends PageQuery {
  keyword?: string
  productCode?: string
  productName?: string
  strategyId?: number
  riskLevel?: string
  productType?: string
  status?: string
  approvalStatus?: string
  listStatus?: string
  managerName?: string
  startDate?: string
  endDate?: string
  includeTestData?: boolean
}

export interface ProductFormMetadata {
  managerName?: string
  targetCustomer?: string
  benchmark?: string
  tags?: string[]
  strategyDescription?: string
  investGoal?: string
  allocateLogic?: string
  investorProfile?: string
  rebalanceFrequency?: string
  supportBuy?: boolean
  supportRedeem?: boolean
  disclosureTemplate?: string
  disclosureFrequency?: string
  reviewer?: string
  approvalRemark?: string
}

export interface PortfolioProduct {
  formMetadata?: ProductFormMetadata
  creatorName?: string
  productId: number
  productCode: string
  productName: string
  strategyId?: number | null
  strategyName?: string | null
  riskLevel?: string | null
  investPeriod?: string | null
  productType?: string | null
  description?: string | null
  status?: string | null
  createdAt?: string | null
  updatedAt?: string | null
  summary?: PortfolioPerformanceSummary | null
}

export interface AvailableStrategy {
  strategyId: number
  strategyCode?: string
  strategyName?: string
  strategyType?: string
  riskLevel?: string
  investmentHorizon?: string
  targetReturn?: number | null
  version?: number
  fundCount?: number
  assetAllocationCount?: number
}

export interface PortfolioHolding {
  holdingId?: number
  productId?: number
  fundId?: number
  fundCode?: string
  fundName?: string
  fundType?: string
  riskLevel?: number
  companyName?: string
  targetWeight?: number | null
  minWeight?: number | null
  maxWeight?: number | null
  sortNo?: number | null
  latestNav?: number | null
}

export interface PortfolioAssetAllocation {
  id?: number
  productId?: number
  assetType?: string
  targetRatio?: number | null
  lowerLimit?: number | null
  upperLimit?: number | null
  sortNo?: number | null
}

export interface ProductRiskMetric {
  id?: number
  productId?: number
  calculationDate?: string
  annualReturn?: number | null
  annualVolatility?: number | null
  maxDrawdown?: number | null
  sharpeRatio?: number | null
  sortinoRatio?: number | null
  calmarRatio?: number | null
}

export interface ProductRiskCheck {
  productId?: number
  passed?: boolean
  messages?: string[]
}

export interface ProductPerformance {
  performanceId?: number
  productId?: number
  performanceDate?: string
  nav?: number | null
  dailyReturn?: number | null
  cumulativeReturn?: number | null
}

export interface ProductApproval {
  approvalId: number
  productId?: number
  productCode?: string
  productName?: string
  productVersion?: number
  auditNo?: string
  approvalType?: string | null
  status?: string | null
  submitterName?: string | null
  auditorName?: string | null
  opinion?: string | null
  auditResult?: string | null
  submittedAt?: string | null
  approvedAt?: string | null
}

export interface PortfolioProductDetail extends PortfolioProduct {
  investmentLocked?: boolean
  suitableCustomer?: string | null
  investmentHorizon?: string | null
  productTags?: string | null
  listedTime?: string | null
  holdings?: PortfolioHolding[]
  assetAllocations?: PortfolioAssetAllocation[]
  performanceList?: ProductPerformance[]
  approvals?: ProductApproval[]
  riskRules?: unknown[]
  rule?: PortfolioProductRule | null
  disclosures?: ProductDisclosure[]
  riskMetrics?: ProductRiskMetric[]
  versions?: unknown[]
}

export interface PortfolioPerformanceSummary {
  productId?: number
  latestDate?: string
  latestNav?: number | null
  return1w?: number | null
  return1m?: number | null
  return3m?: number | null
  return6m?: number | null
  return1y?: number | null
  returnSinceInception?: number | null
  maxDrawdown?: number | null
  volatility?: number | null
  sharpeRatio?: number | null
}

export interface DateValueItem {
  date: string
  value?: number | null
}

export interface NameValueItem {
  name: string
  value?: number | null
}

export interface ProductDisclosure {
  visibilityScope?: string
  targetCustomerIds?: number[]
  creatorName?: string
  disclosureNo?: string
  disclosureId: number
  productId?: number
  title?: string
  disclosureType?: string
  disclosureTypeLabel?: string
  summary?: string
  productName?: string
  read?: boolean
  readStatusLabel?: string
  important?: boolean
  visibilityScopeLabel?: string
  content?: string
  fileUrl?: string
  publishTime?: string
  status?: string
  createdAt?: string
  updatedAt?: string
}

export interface PortfolioProductRule {
  ruleId?: number
  productId?: number
  minBuyAmount?: number | null
  minAppendAmount?: number | null
  minRedeemAmount?: number | null
  lockPeriodDays?: number | null
  feeRule?: string | null
  redeemRule?: string | null
  status?: string | null
  createdAt?: string
  updatedAt?: string
}

export interface PortfolioProductPayload {
  formMetadata?: ProductFormMetadata
  initialRule?: Partial<Record<string,string|number|null>>
  productCode: string
  productName: string
  strategyId?: number | null
  riskLevel: string
  investPeriod?: string | null
  investmentHorizon?: string | null
  minHoldingDays?: number | null
  suitableCustomer?: string | null
  productTags?: string | null
  productSummary?: string | null
  targetReturn?: number | null
  productType?: string | null
  description?: string | null
  currentScale?: number | null
  scaleLimit?: number | null
  creatorName?: string | null
}

export interface PortfolioHoldingPayloadItem {
  fundId: number
  targetWeight: number
  minWeight?: number | null
  maxWeight?: number | null
  sortNo: number
}

export interface PortfolioHoldingSavePayload {
  productId: number
  holdings: PortfolioHoldingPayloadItem[]
}

export interface PortfolioAssetAllocationPayload {
  assetType: string
  targetRatio: number
  lowerLimit?: number | null
  upperLimit?: number | null
  sortNo?: number | null
}

export interface PortfolioProductRulePayload {
  minBuyAmount?: number | null
  minAppendAmount?: number | null
  minRedeemAmount?: number | null
  lockPeriodDays?: number | null
  feeRule?: string | null
  redeemRule?: string | null
  status?: string | null
}

export interface ProductApprovalSubmitPayload {
  productId: number
  opinion?: string | null
}

export interface ProductApprovalDecisionPayload {
  approvalId: number
  decision: string
  opinion?: string | null
}

export interface ProductDisclosureQuery {
  disclosureType?: string
  status?: string
  startDate?: string
  endDate?: string
  includeTestData?: boolean
  pageNo?: number
  pageSize?: number
}

export interface ProductDisclosurePayload {
  visibilityScope?: string
  targetCustomerIds?: number[]
  title: string
  disclosureType: string
  content?: string | null
  fileUrl?: string | null
  publishTime?: string | null
  status?: string | null
}

export interface ProductDisclosureStatusPayload {
  status: string
}

export interface PortfolioCharts {
  productInfo?: PortfolioProduct | null
  navLine?: DateValueItem[]
  returnLine?: DateValueItem[]
  holdingWeightPie?: NameValueItem[]
  fundContributionBar?: NameValueItem[]
  disclosureTimeline?: Array<{
    id?: number
    title?: string
    type?: string
    status?: string
    time?: string
  }>
  tradeRuleSummary?: PortfolioProductRule | null
}
