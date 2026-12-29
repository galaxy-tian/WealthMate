import type { PageQuery } from '@/types/common'

export interface ClientOrderQuery extends PageQuery {
  keyword?: string
  orderType?: string
  orderStatus?: string
  productId?: number
  startDate?: string
  endDate?: string
}

export interface ClientOrderListItem {
  orderId: number
  orderNo: string
  orderType: string
  orderTypeLabel: string
  productId: number
  productName: string
  applyAmount: number
  applyShare: number
  confirmedAmount: number
  confirmedShare: number
  feeAmount: number
  status: string
  statusLabel: string
  applyTime: string
  confirmedTime?: string
}

export interface ClientHomeSummary {
  customerName: string
  mobileMasked?: string
  assetSummary: ClientAssetSummary
  positionCount: number
  processingOrderCount: number
  unreadMessageCount: number
}

export interface ClientAssetSummary {
  accountCount?: number
  balances?:{accountId:number;maskedNo:string;date:string|null;total:number;cash:number;holdings:number}[]
  coveredAccounts?: number
  valuationNotice?: string
  inTransit?: number
  pendingProceeds?: Array<{
    orderId: number; orderNo: string; accountNo: string; productName: string
    dueOn?: string; net: number; paid: number; remaining: number
  }>
  accountId?: number
  accountNoMasked?: string
  customerName?: string
  status?: string
  statusLabel?: string
  totalAsset: number
  availableCash: number
  yesterdayIncome: number
  accumulatedIncome: number
  fundAsset: number
  portfolioAsset: number
  cashAsset: number
  otherAsset: number
  assetDate?: string
  updatedAt?: string
  allocations: ClientAssetAllocation[]
  trends: ClientAssetTrendPoint[]
}

export interface ClientAssetAllocation {
  assetType: string
  assetTypeLabel: string
  amount: number
  ratio: number
}

export interface ClientAssetTrendPoint {
  date: string
  totalAsset: number
  dailyIncome: number
  accumulatedIncome: number
}

export interface ClientOrderSummary {
  total: number
  processing: number
  confirmed: number
  abnormal: number
}

export interface ClientOrderDetail {
  cancellable?: boolean
  funding?: import('@/types/funding').FundingSummary | null
  schedule?: import('./trade').TradeSchedule
  overview: ClientOrderOverview
  product: ClientOrderProduct
  tradeOrder: ClientTradeOrderInfo
  fundTrades: ClientFundTradeItem[]
  deliveries: ClientDeliveryResult[]
  fees: ClientOrderFeeItem[]
  timeline: ClientOrderTimelineItem[]
  failureReason?: string
  relatedErrorOrders: ClientRelatedOrder[]
}

export interface ClientOrderOverview extends ClientOrderListItem {
  accountId?: number
  referenceNav?: number
  estimatedFee?: number
  netProceeds?: number
  confirmationPending?: boolean
  completedTime?: string
  failureReason?: string
}

export interface ClientOrderProduct {
  productId: number
  productCode: string
  productName: string
  riskLevel: string
  riskLevelLabel: string
  status: string
  statusLabel: string
}

export interface ClientTradeOrderInfo {
  tradeOrderId: number
  tradeOrderNo: string
  tradeType: string
  tradeTypeLabel: string
  totalAmount: number
  status: string
  statusLabel: string
  createdTime?: string
  submittedTime?: string
}

export interface ClientFundTradeItem {
  orderItemId: number
  fundId: number
  fundCode: string
  fundName: string
  fundType: string
  fundTypeLabel: string
  direction: string
  directionLabel: string
  applyAmount: number
  applyShare: number
  confirmedAmount: number
  confirmedShare: number
  confirmedNav: number
  feeAmount: number
  status: string
  statusLabel: string
  failureReason?: string
}

export interface ClientDeliveryResult {
  settlementId: number
  settlementNo: string
  orderItemId: number
  fundName: string
  confirmDate?: string
  settlementTime?: string
  confirmedNav: number
  confirmedAmount: number
  confirmedShare: number
  feeAmount: number
  status: string
  statusLabel: string
  failureReason?: string
}

export interface ClientOrderFeeItem {
  feeId: number
  feeNo: string
  feeType: string
  feeTypeLabel: string
  calculationBase: number
  feeRate: number
  feeAmount: number
  status: string
  statusLabel: string
  chargeDate?: string
  description: string
}

export interface ClientOrderTimelineItem {
  time: string
  title: string
  description: string
  status: string
}

export interface ClientRelatedOrder {
  orderId: number
  orderNo: string
  orderTypeLabel: string
  statusLabel: string
}

export interface ClientFeeQuery extends PageQuery {
  orderId?: number
  feeType?: string
  productId?: number
  status?: string
  startDate?: string
  endDate?: string
}

export interface ClientFeeItem {
  feeId: number
  feeNo: string
  feeType: string
  feeTypeLabel: string
  productId: number
  productName: string
  orderId?: number
  orderNo?: string
  calculationBase: number
  feeRate: number
  feeAmount: number
  status: string
  statusLabel: string
  chargeDate?: string
  description: string
}

export interface ClientFeeSummary {
  currentMonthFee: number
  currentYearFee: number
  totalFee: number
  pendingAdviceFee?: number
  pendingFee: number
  typeAmounts: AmountGroup[]
  productAmounts: AmountGroup[]
  trends: TrendPoint[]
}

export interface AmountGroup {
  code: string
  name: string
  amount: number
}

export interface TrendPoint {
  month: string
  amount: number
}

export interface ClientPositionListItem {
  positionId: number
  accountId: number
  productId: number
  productCode: string
  productName: string
  riskLevel: string
  riskLevelLabel: string
  holdingAmount: number
  marketValue: number
  costAmount: number
  todayIncome: number
  accumulatedIncome: number
  returnRate: number
  status: string
  statusLabel: string
  startTime?: string
}

export interface ClientPositionDetail {
  overview: ClientPositionOverview
  incomeTrend: PositionCurvePoint[]
  componentFunds: ComponentFund[]
  assetAllocation: AssetAllocation[]
  historyTrades: PositionHistoryTrade[]
  fees: ClientFeeItem[]
  disclosureReport: DisclosureReport
  risk: PositionRisk
}

export interface ClientPositionOverview extends ClientPositionListItem {
  availableCash?: number
  frozenAmount?: number
  holdingShare: number
  availableShare: number
  frozenShare: number
  redeemingShare?: number
}

export interface PositionCurvePoint {
  date: string
  marketValue: number
  dailyIncome: number
  accumulatedIncome: number
  returnRate: number
  productNav: number
}

export interface ComponentFund {
  fundId: number
  fundCode: string
  fundName: string
  fundType: string
  fundTypeLabel: string
  targetWeight: number
  currentWeight: number
  marketValue: number
  incomeContribution: number
}

export interface AssetAllocation {
  assetType: string
  assetTypeLabel: string
  ratio: number
  amount: number
}

export interface PositionHistoryTrade {
  orderId: number
  orderNo: string
  tradeType: string
  tradeTypeLabel: string
  amount: number
  confirmedAmount: number
  status: string
  statusLabel: string
  tradeTime?: string
}

export interface DisclosureLink {
  id: number
  title: string
  typeLabel: string
  publishTime?: string
  path: string
}

export interface ReportLink {
  id: number
  title: string
  typeLabel: string
  publishTime?: string
  path: string
}

export interface DisclosureReport {
  latestDisclosure?: DisclosureLink
  latestMonthlyReport?: ReportLink
  latestQuarterlyReport?: ReportLink
  riskNotices: string[]
}

export interface PositionRisk {
  productRiskLevel: string
  productRiskLevelLabel: string
  customerRiskLevel: string
  customerRiskLevelLabel: string
  maxDrawdown: number
  volatility: number
  concentration: number
  riskTips: string[]
}
