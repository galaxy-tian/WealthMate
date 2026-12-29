import type { AccountScreening } from '@/types/operation'
import type { TradeOrderListItem } from '@/types/trade'

export type NumericValue = number | string | null

export interface StrategyRebalanceRule {
  ruleId?: number
  strategyId?: number
  ruleName?: string
  rebalanceMode?: string
  threshold?: NumericValue
  cycle?: string
  deviationThreshold?: NumericValue
  singleFundThreshold?: NumericValue
  assetClassThreshold?: NumericValue
  minTradeAmount?: NumericValue
  minTradeRatio?: NumericValue
  maxSingleFundWeight?: NumericValue
  maxCompanyConcentration?: NumericValue
  maxIndustryConcentration?: NumericValue
  cashReserveRatio?: NumericValue
  enabled?: boolean
  lastCheckTime?: string
  nextCheckTime?: string
  status?: string
}

export interface HoldingItem {
  fundId: number
  fundCode?: string
  fundName?: string
  fundType?: string
  assetClass?: string
  companyName?: string
  industryName?: string
  fundNav?: NumericValue
  fundShare?: NumericValue
  marketValue?: NumericValue
  currentWeight?: NumericValue
  actualWeight?: NumericValue
  targetWeight?: NumericValue
  deviation?: NumericValue
  absDeviation?: NumericValue
  riskStatus?: string
}

export interface AssetItem {
  assetType?: string
  assetName?: string
  currentWeight?: NumericValue
  targetWeight?: NumericValue
  deviation?: NumericValue
  marketValue?: NumericValue
}

export interface CurrentHoldings {
  strategyId: number
  strategyCode?: string
  strategyName?: string
  sourceType?: string
  sourceLabel?: string
  snapshotDate?: string
  totalAsset?: NumericValue
  cashAmount?: NumericValue
  cashRatio?: NumericValue
  holdings: HoldingItem[]
  assetAllocations: AssetItem[]
}

export interface WeightDeviation {
  strategyId: number
  totalAsset?: NumericValue
  maxDeviation?: NumericValue
  maxAssetDeviation?: NumericValue
  cashRatio?: NumericValue
  riskStatus?: string
  triggerReasons: string[]
  fundDeviations: HoldingItem[]
  assetDeviations: AssetItem[]
}

export interface RebalanceCheckResult {
  checkId?: number
  strategyId: number
  ruleId?: number
  triggered?: boolean
  triggerStatus?: string
  triggerType?: string
  triggerReasons: string[]
  maxDeviation?: NumericValue
  totalAsset?: NumericValue
  currentCashRatio?: NumericValue
  suggestedAction?: string
  checkTime?: string
  fundDeviations: HoldingItem[]
  assetDeviations: AssetItem[]
  concentrationRisks: string[]
}

export interface TradeSuggestion {
  fundId: number
  fundCode?: string
  fundName?: string
  currentWeight?: NumericValue
  targetWeight?: NumericValue
  weightDeviation?: NumericValue
  currentMarketValue?: NumericValue
  targetMarketValue?: NumericValue
  direction?: string
  adjustmentAmount?: NumericValue
  estimatedShare?: NumericValue
  feeAmount?: NumericValue
  reason?: string
}

export interface ComparisonItem {
  fundId: number
  fundCode?: string
  fundName?: string
  beforeWeight?: NumericValue
  afterWeight?: NumericValue
  targetWeight?: NumericValue
  beforeMarketValue?: NumericValue
  afterMarketValue?: NumericValue
}

export interface RiskChange {
  maxSingleFundWeight?: NumericValue
  companyConcentration?: NumericValue
  industryConcentration?: NumericValue
  cashRatio?: NumericValue
  maxDeviation?: NumericValue
  riskLevel?: string
}

export interface RebalanceSuggestion {
  strategyId: number
  sourceType?: string
  sourceLabel?: string
  totalAsset?: NumericValue
  availableCash?: NumericValue
  estimatedBuyAmount?: NumericValue
  estimatedSellAmount?: NumericValue
  estimatedFee?: NumericValue
  cashShortage?: boolean
  messages: string[]
  trades: TradeSuggestion[]
  beforeHoldings: HoldingItem[]
  afterHoldings: HoldingItem[]
  comparisons: ComparisonItem[]
  validations: string[]
  riskBefore: RiskChange
  riskAfter: RiskChange
}

export interface RebalanceTaskItem {
  oldWeight?: number
  newWeight?: number
  diffWeight?: number
  detailId?: number
  taskId?: number
  fundId: number
  fundCode?: string
  fundName?: string
  currentWeight?: NumericValue
  targetWeight?: NumericValue
  weightDeviation?: NumericValue
  currentMarketValue?: NumericValue
  targetMarketValue?: NumericValue
  adjustmentDirection?: string
  adjustmentAmount?: NumericValue
  estimatedShare?: NumericValue
  reason?: string
  tradeDirection?: string
  estimateAmount?: NumericValue
}

export interface RebalanceTask {
  approvalStatus?: string
  executionStatus?: string
  taskId: number
  taskNo?: string
  taskName?: string
  productId?: number
  productCode?: string
  productName?: string
  strategyId?: number
  strategyCode?: string
  strategyName?: string
  ruleId?: number
  sourceType?: string
  taskStatus?: string
  triggerReason?: string
  totalAsset?: NumericValue
  estimatedBuyAmount?: NumericValue
  estimatedSellAmount?: NumericValue
  estimatedFee?: NumericValue
  operatorName?: string
  confirmTime?: string
  completeTime?: string
  status?: string
  createdAt?: string
}

export interface RebalanceTaskDetail extends RebalanceTask {
  accounts?: import('./operation').RebalanceTaskAccount[]
  revision?: number
  rejectReason?: string
  accountRebalances?: {accountRebalanceId: number; rebalanceNo: string}[]
  accountScreening?: AccountScreening
  orders?: TradeOrderListItem[]
  details: RebalanceTaskItem[]
  comparisons: ComparisonItem[]
}

export interface StrategyMonitorRule {
  ruleId?: number
  strategyId?: number
  ruleName?: string
  monitorType?: string
  warningLevel?: string
  thresholdValue?: NumericValue
  comparisonOperator?: string
  consecutiveDays?: number
  enabled?: boolean
}

export interface DistributionItem {
  name?: string
  code?: string
  value: number
}

export interface TrendItem {
  date?: string
  name?: string
  value?: NumericValue
}

export interface MonitorStrategyItem {
  strategyId: number
  strategyCode?: string
  strategyName?: string
  annualReturn?: NumericValue
  maxDrawdown?: NumericValue
  volatility?: NumericValue
  maxDeviation?: NumericValue
  openWarningCount?: number
  riskStatus?: string
}

export interface StrategyMonitorSummary {
  monitoredStrategyCount: number
  normalStrategyCount: number
  warningStrategyCount: number
  criticalWarningCount: number
  todayNewWarningCount: number
  pendingWarningCount: number
  levelDistribution: DistributionItem[]
  typeDistribution: DistributionItem[]
  riskStatusDistribution: DistributionItem[]
  warningTrend: TrendItem[]
  drawdownTrend: TrendItem[]
  deviationTrend: TrendItem[]
  strategies: MonitorStrategyItem[]
}

export interface StrategyMonitorDetail {
  backtest?: { id:number; annualReturn?: NumericValue; maxDrawdown?: NumericValue; annualVolatility?: NumericValue; sharpeRatio?: NumericValue } | null
  strategyId: number
  strategyCode?: string
  strategyName?: string
  status?: string
  returnMetrics: Record<string, NumericValue>
  riskMetrics: Record<string, NumericValue | string>
  weightDeviation: WeightDeviation
  concentration: RiskChange
  monitorRules: StrategyMonitorRule[]
  currentWarnings: StrategyWarning[]
  metricTrend: TrendItem[]
}

export interface WarningHandleLog {
  logId?: number
  warningId?: number
  beforeStatus?: string
  afterStatus?: string
  operation?: string
  opinion?: string
  operatorName?: string
  createTime?: string
}

export interface StrategyWarning {
  warningId: number
  warningNo?: string
  strategyId?: number
  strategyName?: string
  monitorRuleId?: number
  warningType?: string
  warningLevel?: string
  warningTitle?: string
  warningContent?: string
  warningMessage?: string
  metricValue?: NumericValue
  thresholdValue?: NumericValue
  warningStatus?: string
  status?: string
  triggerTime?: string
  warningTime?: string
  handledAt?: string
  handledBy?: number
  handlerName?: string
  handleOpinion?: string
  handleLogs?: WarningHandleLog[]
}

export interface WarningTrend {
  date?: string
  warningLevel?: string
  count: number
}

export interface WarningDistribution {
  dimension?: string
  code?: string
  name?: string
  count: number
}
