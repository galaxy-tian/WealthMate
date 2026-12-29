import type { ChartMetricItem, ChartTrendItem, PageQuery } from '@/types/common'
import type { DashboardCharts, DashboardSummary } from '@/types/dashboard'
import type { PortfolioProduct } from '@/types/portfolio'
import type { DeliveryOrder, TradeOrderDetail, TradeOrderListItem, TransactionFlow } from '@/types/trade'

export interface OperationDashboardSummary extends DashboardSummary {
  lastOrderDate?: string
  latestOrderCount?: number
  pendingErrorCount?: number
  runningStrategyCount?: number
  pendingRebalanceTaskCount?: number
  totalAccountAsset?: number
}

export interface OperationDashboardCharts extends DashboardCharts {
  accountAssetTrend?: ChartTrendItem[]
  strategyStatusDistribution?: ChartMetricItem[]
  rebalanceTaskStatusDistribution?: ChartMetricItem[]
  errorTaskStatusDistribution?: ChartMetricItem[]
}

export interface OperationDashboardData {
  summary: OperationDashboardSummary
  charts: OperationDashboardCharts
  strategies: Strategy[]
  rebalanceTasks: RebalanceTask[]
  warnings: StrategyWarning[]
  portfolios: PortfolioProduct[]
  tradeCharts?: OperationTradeCharts | null
  aggregated: boolean
}

export interface FactorQuery extends PageQuery {
  keyword?: string
  factorType?: string
  category?: string
  factorCategory?: string
  dataSource?: string
  targetType?: string
  status?: string
  sourceType?: string
}

export interface Factor {
  factorId: number
  factorCode?: string
  factorName?: string
  factorType?: string
  factorCategory?: string
  targetType?: string
  sourceType?: string
  dataSource?: string
  valueUnit?: string
  calculationFrequency?: string
  formula?: string
  description?: string
  applicableScope?: string
  status?: string
  createdAt?: string
  updatedAt?: string
  treeNodeCount?: number
  latestValueCount?: number
}

export interface FactorCreatePayload {
  factorCode: string
  factorName: string
  factorType: string
  factorCategory?: string
  targetType: string
  sourceType?: string
  dataSource?: string
  valueUnit?: string
  calculationFrequency?: string
  formula?: string
  description?: string
  applicableScope?: string
  status?: string
}

export interface FactorImportLogQuery extends PageQuery {
  batchNo?: string
  factorCode?: string
  importStatus?: string
}

export interface FactorImportLog {
  importLogId: number
  batchNo?: string
  factorCode?: string
  fileName?: string
  sourceType?: string
  importStatus?: string
  totalCount?: number
  successCount?: number
  failCount?: number
  errorMessage?: string
  operatorName?: string
  createdBy?: number
  finishTime?: string
  createdAt?: string
}

export interface FactorBatchResult {
  batchId?: number
  batchNo?: string
  totalCount?: number
  successCount?: number
  failCount?: number
  errorMessages?: string[]
}

export interface FactorChartPoint {
  date?: string
  value?: number
  factorValue?: number
}

export interface FactorChart {
  factorId?: number
  factorCode?: string
  factorName?: string
  targetType?: string
  targetId?: number
  points?: FactorChartPoint[]
  data?: FactorChartPoint[]
  series?: FactorChartPoint[]
}

export interface FactorValue {
  factorValueId: number
  factorId?: number
  factorCode?: string
  factorName?: string
  targetType?: string
  targetId?: number
  targetCode?: string
  targetName?: string
  valueDate?: string
  factorValue?: number
  sourceBatch?: string
}

export interface FactorDistributionBucket {
  name?: string
  label?: string
  range?: string
  value?: number
  count?: number
}

export interface FactorDistribution {
  factorId?: number
  factorCode?: string
  factorName?: string
  buckets?: FactorDistributionBucket[]
  data?: FactorDistributionBucket[]
}

export interface DerivedFactorItem {
  itemId?: number
  derivedFactorId?: number
  factorId?: number
  baseFactorId?: number
  sourceFactorId?: number
  sourceFactorCode?: string
  sourceFactorName?: string
  factorCode?: string
  factorName?: string
  factorDirection?: string
  direction?: string
  targetValue?: number
  weight?: number
  operator?: string
  sortNo?: number
}

export interface DerivedFactor {
  derivedFactorId: number
  factorCode?: string
  factorName?: string
  factorDesc?: string
  factorCategory?: string
  normalizationMethod?: string
  missingValueMethod?: string
  outlierMethod?: string
  calculationFrequency?: string
  status?: string
  version?: number
  creatorName?: string
  itemCount?: number
  latestCalculatedAt?: string
  latestCalculationStatus?: string
  averageScore?: number
  maxScore?: number
  minScore?: number
  items?: DerivedFactorItem[]
  calculations?: DerivedFactorCalculation[]
  createTime?: string
  updateTime?: string
}

export interface DerivedFactorPayload {
  factorCode: string
  factorName: string
  targetType: string
  factorDesc?: string
  factorCategory?: string
  normalizationMethod?: string
  missingValueMethod?: string
  outlierMethod?: string
  calculationFrequency?: string
  creatorName?: string
  items: Array<{
    baseFactorId: number
    direction: string
    weight: number
    targetValue?: number
    sortNo?: number
  }>
}

export interface DerivedFactorCalculation {
  calculationId?: number
  derivedFactorId?: number
  calculationDate?: string
  calculationStatus?: string
  totalFundCount?: number
  successCount?: number
  failureCount?: number
  errorMessage?: string
  startedAt?: string
  finishedAt?: string
  operatorName?: string
}

export interface DerivedFactorResultDetail {
  detailId?: number
  baseFactorId?: number
  factorCode?: string
  factorName?: string
  rawValue?: number
  processedValue?: number
  standardizedValue?: number
  weightedScore?: number
}

export interface DerivedFactorResult {
  resultId?: number
  derivedFactorId?: number
  fundId?: number
  fundCode?: string
  fundName?: string
  fundType?: string
  riskLevel?: number
  calculationDate?: string
  rawScore?: number
  normalizedScore?: number
  percentileRank?: number
  ranking?: number
  sampleCount?: number
  primaryContribution?: string
  details?: DerivedFactorResultDetail[]
}

export interface DerivedFactorPreview {
  topFunds?: DerivedFactorResult[]
  bottomFunds?: DerivedFactorResult[]
  scoreDistribution?: FactorDistributionBucket[]
  sampleCount?: number
  missingCount?: number
  excludedCount?: number
}

export interface FactorTree {
  treeId: number
  treeCode?: string
  treeName?: string
  sceneCode?: string
  description?: string
  status?: string
}

export interface FactorTreeNode {
  nodeId: number
  treeId?: number
  parentId?: number | null
  nodeName?: string
  nodeType?: string
  factorId?: number
  factorCode?: string
  factorName?: string
  sortNo?: number
  children?: FactorTreeNode[]
}

export interface FactorDataSource {
  id: number
  sourceName?: string
  sourceType?: string
  configSummary?: string
  status?: string
  lastSyncTime?: string
  description?: string
}

export interface FundFactorProfile {
  factorId?: number
  factorCode?: string
  factorName?: string
  factorCategory?: string
  valueUnit?: string
  valueDate?: string
  factorValue?: number
}

export interface StyleFactor {
  id?: number
  styleFactorId?: number
  styleCode?: string
  styleName?: string
  styleDesc?: string
  displayOrder?: number
  factorId?: number
  factorCode?: string
  factorName?: string
  factorCount?: number
  fundCount?: number
  items?: StyleFactorItem[]
  weight?: number
  thresholdValue?: number
  status?: string
  createdAt?: string
  updatedAt?: string
}

export interface StyleFactorItem {
  itemId?: number
  baseFactorId?: number
  derivedFactorId?: number
  sourceType?: string
  sourceCode?: string
  sourceName?: string
  direction?: string
  weight?: number
}

export interface FundStyleProfile {
  profileId?: number
  fundId?: number
  fundCode?: string
  fundName?: string
  profileDate?: string
  growthScore?: number
  valueScore?: number
  balancedScore?: number
  defensiveScore?: number
  aggressiveScore?: number
  primaryStyle?: string
  secondaryStyle?: string
  comprehensiveScore?: number
  peerRanking?: number
  strengthText?: string
  riskText?: string
}

export interface StrategyQuery extends PageQuery {
  keyword?: string
  strategyType?: string
  riskLevel?: string
  status?: string
  creator?: string
}

export interface Strategy {
  strategyId: number
  strategyCode?: string
  strategyName?: string
  strategyType?: string
  riskLevel?: string
  investmentObjective?: string
  investmentHorizon?: string
  targetReturn?: number
  maxDrawdownLimit?: number
  applicableCustomer?: string
  description?: string
  status?: string
  version?: number
  creatorName?: string
  fundCount?: number
  createdAt?: string
  updatedAt?: string
}

export interface StrategyAssetAllocation {
  id?: number
  strategyId?: number
  assetType?: string
  targetRatio?: number
  lowerLimit?: number
  upperLimit?: number
  sortNo?: number
}

export interface StrategyHolding {
  holdingId?: number
  strategyId?: number
  fundId?: number
  fundCode?: string
  fundName?: string
  fundType?: string
  riskLevel?: number | string
  companyName?: string
  targetWeight?: number
  lowerLimit?: number
  upperLimit?: number
  roleType?: string
  selectionReason?: string
  factorScore?: number
  sortNo?: number
  metricDate?: string
  return1y?: number
  maxDrawdown?: number
  sharpeRatio?: number
  primaryStyle?: string
  weight?: number
  createdAt?: string
}

export interface StrategyBacktest {
  backtestId: number
  backtestNo?: string
  backtestName?: string
  strategyId?: number
  strategyCode?: string
  strategyName?: string
  strategyVersion?: number
  startDate?: string
  endDate?: string
  initialAmount?: number
  benchmarkType?: string
  benchmarkName?: string
  rebalanceCycle?: string
  enableRebalance?: boolean
  buyFeeRate?: number
  sellFeeRate?: number
  managementFeeRate?: number
  slippageRate?: number
  riskFreeRate?: number
  missingNavMethod?: string
  minFundCount?: number
  initialBuildDay?: string
  annualReturn?: number
  maxDrawdown?: number
  volatility?: number
  sharpeRatio?: number
  cumulativeReturn?: number
  benchmarkReturn?: number
  excessReturn?: number
  totalFee?: number
  turnoverRate?: number
  navCount?: number
  rebalanceCount?: number
  tradeCount?: number
  status?: string
  progress?: number
  currentStep?: string
  errorMessage?: string
  creatorId?: number
  creatorName?: string
  description?: string
  createdAt?: string
  startedAt?: string
  finishedAt?: string
  updatedAt?: string
}

export interface StrategyDetail extends Strategy {
  assetAllocations?: StrategyAssetAllocation[]
  holdings?: StrategyHolding[]
  backtests?: StrategyBacktest[]
  performance?: StrategyPerformance[]
  riskMetric?: StrategyRiskMetric
}

export interface StrategyPerformance {
  id?: number
  strategyId?: number
  performanceDate?: string
  navValue?: number
  dailyReturn?: number
  cumulativeReturn?: number
  benchmarkNav?: number
}

export interface StrategyRiskMetric {
  id?: number
  strategyId?: number
  calculationDate?: string
  annualReturn?: number
  annualVolatility?: number
  maxDrawdown?: number
  sharpeRatio?: number
  sortinoRatio?: number
  calmarRatio?: number
}

export interface StrategyBacktestMetrics {
  backtestId?: number
  strategyId?: number
  strategyName?: string
  backtestName?: string
  startDate?: string
  endDate?: string
  cumulativeReturn?: number
  annualReturn?: number
  monthlyReturn?: number
  return3m?: number
  return6m?: number
  return1y?: number
  benchmarkReturn?: number
  excessReturn?: number
  maxDrawdown?: number
  maxDrawdownStart?: string
  maxDrawdownEnd?: string
  volatility?: number
  annualVolatility?: number
  downsideVolatility?: number
  var95?: number
  sharpeRatio?: number
  sortinoRatio?: number
  calmarRatio?: number
  informationRatio?: number
  rebalanceCount?: number
  tradeCount?: number
  totalFee?: number
  turnoverRate?: number
  winRate?: number
  positiveDayRatio?: number
  longestUpDays?: number
  longestDownDays?: number
  navCount?: number
  reportSummary?: string
  description?: string
}

export interface StrategyBacktestNavPoint {
  backtestId?: number
  navDate?: string
  date?: string
  navValue?: number
  value?: number
  cumulativeReturn?: number
  benchmarkNav?: number
  benchmarkReturn?: number
  dailyReturn?: number
  drawdown?: number
  cashAmount?: number
  totalAsset?: number
}

export interface StrategyBacktestStatus {
  backtestId?: number
  status?: string
  progress?: number
  currentStep?: string
  errorMessage?: string
  startedAt?: string
  finishedAt?: string
}

export interface BacktestQuery extends PageQuery {
  keyword?: string
  strategyId?: number
  status?: string
  creator?: string
  startDate?: string
  endDate?: string
}

export interface BacktestCreatePayload {
  backtestName?: string
  startDate: string
  endDate: string
  initialAmount?: number
  benchmarkType?: string
  rebalanceCycle?: string
  enableRebalance?: boolean
  buyFeeRate?: number
  sellFeeRate?: number
  managementFeeRate?: number
  slippageRate?: number
  riskFreeRate?: number
  missingNavMethod?: string
  minFundCount?: number
  initialBuildDay?: string
  executeNow?: boolean
  description?: string
}

export interface StrategyBacktestHoldingSnapshot {
  holdingId?: number
  backtestId?: number
  snapshotDate?: string
  fundId?: number
  fundCode?: string
  fundName?: string
  fundType?: string
  holdingUnits?: number
  nav?: number
  marketValue?: number
  weight?: number
  targetWeight?: number
  deviation?: number
  costAmount?: number
  floatingProfit?: number
  sortNo?: number
}

export interface StrategyBacktestTrade {
  tradeId?: number
  backtestId?: number
  tradeNo?: string
  tradeDate?: string
  fundId?: number
  fundCode?: string
  fundName?: string
  tradeDirection?: string
  tradeReason?: string
  tradeNav?: number
  beforeWeight?: number
  targetWeight?: number
  afterWeight?: number
  tradeAmount?: number
  tradeUnits?: number
  feeAmount?: number
  slippageAmount?: number
  turnoverRate?: number
}

export interface StrategyBacktestAssetSnapshot {
  snapshotId?: number
  backtestId?: number
  snapshotDate?: string
  assetType?: string
  assetName?: string
  targetRatio?: number
  actualRatio?: number
  deviation?: number
  marketValue?: number
  sortNo?: number
}

export interface BacktestComparePayload {
  backtestIds: number[]
}

export interface BacktestCompareResult {
  backtests?: StrategyBacktest[]
  metrics?: StrategyBacktestMetrics[]
  navSeries?: Array<{
    backtestId?: number
    backtestName?: string
    points?: StrategyBacktestNavPoint[]
  }>
}

export interface StrategyCharts {
  strategyInfo?: Strategy
  assetAllocationPie?: ChartMetricItem[]
  holdingWeightPie?: ChartMetricItem[]
  holdingContributionBar?: ChartMetricItem[]
  latestBacktestMetrics?: StrategyBacktestMetrics
  backtestNavLine?: ChartTrendItem[]
  cumulativeReturnLine?: ChartTrendItem[]
  benchmarkNavLine?: ChartTrendItem[]
  drawdownLine?: ChartTrendItem[]
  rebalanceTimeline?: Array<{ id?: number; name?: string; status?: string; time?: string }>
  warningTrend?: ChartMetricItem[]
  warningLevelDistribution?: ChartMetricItem[]
}

export interface StrategyPayload {
  strategyCode: string
  strategyName: string
  strategyType: string
  riskLevel: string
  investmentObjective?: string
  investmentHorizon?: string
  targetReturn?: number
  maxDrawdownLimit?: number
  applicableCustomer?: string
  description?: string
  status?: string
  creatorName?: string
  assetAllocations?: StrategyAssetAllocation[]
  holdings?: StrategyHolding[]
}

export interface StrategyWeightValidation {
  valid?: boolean
  totalWeight?: number
  assetAllocationDifference?: Array<{ assetType?: string; targetRatio?: number; fundWeight?: number; difference?: number }>
  errors?: string[]
  warnings?: string[]
}

export interface StrategyRiskValidation {
  status?: string
  strategyRiskLevel?: string
  fundRiskExposure?: string
  concentrationRisk?: string
  liquidityRisk?: string
  warnings?: string[]
  blockedReasons?: string[]
}

export interface StrategyRebalanceRecord {
  recordId: number
  strategyId?: number
  beforeSnapshot?: string
  afterSnapshot?: string
  reason?: string
  status?: string
  createdBy?: number
  createdAt?: string
}

export interface StrategyWarning {
  id: number
  warningId?: number
  strategyId?: number
  strategyName?: string
  warningType?: string
  warningLevel?: string
  warningContent?: string
  status?: string
  createdAt?: string
}

export interface BacktestRunPayload {
  startDate?: string
  endDate?: string
  initialAmount?: number
  initialCapital?: number
  rebalanceFrequency?: string
  feeRate?: number
  slippageRate?: number
  benchmarkCode?: string
  adjustType?: string
  description?: string
}

export interface RebalanceTaskQuery extends PageQuery {
  productIdText?: string
  strategyName?: string
  productId?: number
  keyword?: string
  status?: string
  approvalStatus?: string
  executionStatus?: string
  taskNo?: string
}

export interface RebalanceTask {
  approvalStatus?: string
  executionStatus?: string
  revision?: number
  riskLevel?: string
  taskId: number
  taskNo?: string
  taskName?: string
  productId?: number
  productCode?: string
  productName?: string
  strategyId?: number
  strategyCode?: string
  strategyName?: string
  sourceType?: string
  taskStatus?: string
  triggerReason?: string
  totalAsset?: number
  estimatedBuyAmount?: number
  estimatedSellAmount?: number
  estimatedFee?: number
  operatorName?: string
  confirmTime?: string
  completeTime?: string
  status?: string
  createdAt?: string
}

export interface AccountScreening {
  businessDay?: string
  standardFunds: string[]
  matched: RebalanceTaskAccount[]
  excluded: RebalanceTaskAccount[]
  matchedAsset: number
  blockedReason?: string
}

export interface RebalanceTaskAccount {
  heldFunds?: string[]
  allocatable?: number
  estimatedFee?: number
  plannedTrades?: {fund:string; current:number; target:number; side:string; amount:number; fee:number}[]
  exclusionReason?: string
  id?: number
  taskAccountId?: number
  taskId?: number
  wealthAccountId?: number
  accountNo?: string
  customerNo?: string
  customerName?: string
  status?: string
}

export interface AccountRebalance {
  accountRebalanceId?: number
  rebalanceNo?: string
  accountId?: number
  accountNo?: string
  customerNo?: string
  customerName?: string
  productId?: number
  productCode?: string
  productName?: string
  rebalanceReason?: string
  maxDeviation?: number
  estimatedBuyAmount?: number
  estimatedSellAmount?: number
  estimatedFee?: number
  status?: string
  createdAt?: string
}

export interface RebalanceTaskDetail extends RebalanceTask {
  accountScreening?: AccountScreening
  accounts?: RebalanceTaskAccount[]
  details?: RebalanceTaskItem[]
  accountRebalances?: AccountRebalance[]
  orders?: TradeOrderListItem[]
}

export interface RebalanceApprovalLog {
  id?: number
  taskId?: number
  approvalNo?: string
  approvalRole?: string
  beforeStatus?: string
  afterStatus?: string
  approvalResult?: string
  approvalOpinion?: string
  approverName?: string
  approvalTime?: string
  createTime?: string
}

export interface RebalanceTaskItem {
  detailId?: number
  taskId?: number
  fundId?: number
  fundCode?: string
  fundName?: string
  direction?: string
  beforeWeight?: number
  afterWeight?: number
  targetWeight?: number
  amount?: number
  currentWeight?: number
  weightDeviation?: number
  currentMarketValue?: number
  targetMarketValue?: number
  adjustmentDirection?: string
  adjustmentAmount?: number
  estimatedShare?: number
  reason?: string
  oldWeight?: number
  newWeight?: number
  diffWeight?: number
  tradeDirection?: string
  estimateAmount?: number
}

export interface RebalanceWeightItem {
  fundId?: number
  fundCode?: string
  fundName?: string
  weight?: number
}

export interface RebalanceTaskDiff {
  taskId?: number
  productId?: number
  beforeHoldings?: RebalanceWeightItem[]
  afterHoldings?: RebalanceWeightItem[]
  details?: RebalanceTaskItem[]
}

export interface RebalanceActionPayload {
  revision?: number
  opinion?: string
  reason?: string
  approvalOpinion?: string
  operatorId?: number
}

export interface OperationTradeQuery extends PageQuery {
  orderIdText?: string
  businessKey?: string
  customer?: string
  product?: string
  settlementStatus?: string
  taskId?: number
  productId?: number
  wealthAccountId?: number
  status?: string
  orderType?: string
  orderNo?: string
  tradeOrderNo?: string
  direction?: string
  includeTestData?: boolean
}

export interface OperationTradeCharts {
  tradeStatusDistribution?: ChartMetricItem[]
  orderTypeDistribution?: ChartMetricItem[]
  settlementResultDistribution?: ChartMetricItem[]
  recentTradeAmountTrend?: ChartTrendItem[]
  recentTradeCountTrend?: ChartTrendItem[]
  errorTaskStatusDistribution?: ChartMetricItem[]
  rebalanceTaskStatusDistribution?: ChartMetricItem[]
}

export interface TradeErrorQuery extends PageQuery {
  status?: string
  errorTaskNo?: string
  accountNo?: string
}

export interface TradeErrorTask {
  errorTaskId: number
  errorTaskNo?: string
  deliveryOrderId?: number
  originalOrderId?: number
  originalOrderItemId?: number
  wealthAccountId?: number
  accountNo?: string
  originalFundId?: number
  originalFundCode?: string
  originalFundName?: string
  replacementFundId?: number
  replacementFundCode?: string
  replacementFundName?: string
  status?: string
  errorReason?: string
  createdAt?: string
}

export interface ErrorReplaceFundPayload {
  errorTaskId: number
  replacementFundId: number
  operatorId?: number
  remark?: string
}

export interface OperationTradeResources {
  orders: TradeOrderListItem[]
  orderDetail?: TradeOrderDetail
  deliveries: DeliveryOrder[]
  flows: TransactionFlow[]
}
