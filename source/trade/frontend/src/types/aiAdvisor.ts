import type { AccountPosition, IncomeDetail, WealthAccount, WealthAccountAsset } from '@/types/client'
import type { Customer } from '@/types/customer'
import type { PortfolioProduct } from '@/types/portfolio'

export interface AiChatMessage {
  id: string
  role: 'assistant' | 'user'
  content: string
  createdAt: string
  source?: string
  mock?: boolean
  streaming?: boolean
  stopped?: boolean
  interrupted?: boolean
  completed?: boolean
  messageId?: string
  scene?: AiChatScene
  diagnosis?: PortfolioDiagnosisResponse | null
  pendingDiagnosis?: PortfolioDiagnosisResponse | null
  analysis?: AiAnalysisPayload | null
  pendingAnalysis?: AiAnalysisPayload | null
}

export type AiChatScene =
  | 'KNOWLEDGE_QA'
  | 'MARKET_ANALYSIS'
  | 'PORTFOLIO_DIAGNOSIS'
  | 'FUND_DIAGNOSIS'
  | 'FUND_SCREENING'
  | 'STRATEGY_ADVICE'
  | 'RISK_ASSESSMENT'

export interface AiChatRequest {
  query: string
  conversationId?: string
  scene?: AiChatScene
  fundCode?: string
}

export interface AiChatResponse {
  answer: string
  conversationId?: string
  messageId?: string
  scene?: AiChatScene
  diagnosis?: PortfolioDiagnosisResponse | null
  analysis?: AiAnalysisPayload | null
}

export type AiStreamEvent =
  | { type: 'started'; scene?: AiChatScene }
  | { type: 'diagnosis'; diagnosis: PortfolioDiagnosisResponse }
  | { type: 'analysis'; scene?: AiChatScene; payload: AiAnalysisPayload }
  | { type: 'delta'; text: string }
  | { type: 'replace'; text: string }
  | { type: 'completed'; conversationId?: string; messageId?: string; scene?: AiChatScene }
  | { type: 'error'; message: string }

export interface PortfolioDiagnosisResponse {
  dataTime?: string | null
  accountSummary?: PortfolioAccountSummary | null
  assetAllocation?: PortfolioAssetAllocationItem[]
  holdings?: PortfolioHoldingSummary[]
  concentration?: PortfolioConcentration | null
  riskSummary?: PortfolioRiskSummary | null
  warnings?: PortfolioDiagnosisWarning[]
  dataQualityWarnings?: string[]
}

export interface PortfolioAccountSummary {
  totalAsset?: number | null
  availableCash?: number | null
  positionMarketValue?: number | null
  holdingCount?: number | null
  totalFloatingProfitLoss?: number | null
  totalReturnRate?: number | null
}

export interface PortfolioAssetAllocationItem {
  category?: string | null
  marketValue?: number | null
  weight?: number | null
}

export interface PortfolioHoldingSummary {
  productName?: string | null
  productType?: string | null
  productRiskLevel?: string | null
  marketValue?: number | null
  weight?: number | null
  floatingProfitLoss?: number | null
  returnRate?: number | null
}

export interface PortfolioConcentration {
  maxSingleHoldingWeight?: number | null
  topThreeHoldingWeight?: number | null
}

export interface PortfolioRiskSummary {
  customerRiskLevel?: string | null
  portfolioRiskLevel?: string | null
  matched?: boolean | null
  reason?: string | null
}

export interface PortfolioDiagnosisWarning {
  code?: string | null
  level?: string | null
  message?: string | null
}

export type AiAnalysisPayload =
  | MarketAnalysisResult
  | FundDiagnosisResult
  | StrategyAdviceResult
  | RiskAssessmentResult
  | Record<string, unknown>

export interface BaseAnalysisResult {
  status?: string | null
  dataTime?: string | null
  summary?: string | null
  metrics?: Record<string, unknown>
  warnings?: string[]
  dataQualityWarnings?: string[]
}

export interface MarketAnalysisResult extends BaseAnalysisResult {
  dataStartDate?: string | null
  dataEndDate?: string | null
  dataCoverage?: string | null
  fundSampleCount?: number | null
  fundCategoryCount?: number | null
  return1mMedian?: number | null
  return3mMedian?: number | null
  risingFundRatio?: number | null
  fallingFundRatio?: number | null
  returnDispersion?: number | null
  volatilityMedian?: number | null
  maxDrawdownMedian?: number | null
  strongCategories?: CategorySignal[]
  riskCategories?: CategorySignal[]
}

export interface CategorySignal {
  category?: string | null
  sampleCount?: number | null
  return1mMedian?: number | null
  return3mMedian?: number | null
  volatilityMedian?: number | null
  maxDrawdownMedian?: number | null
  reason?: string | null
}

export interface FundDiagnosisResult extends BaseAnalysisResult {
  fundCode?: string | null
  fundName?: string | null
  fundType?: string | null
  companyName?: string | null
  managerNames?: string[]
  dataDate?: string | null
  navHistoryLength?: number | null
  return1m?: number | null
  return3m?: number | null
  return6m?: number | null
  return1y?: number | null
  annualizedVolatility?: number | null
  maxDrawdown?: number | null
  peerRank?: number | null
  peerSampleCount?: number | null
  peerPercentile?: number | null
  peerRankingStatus?: string | null
  currentRiskLevel?: string | null
  fundScale?: number | null
  holdingConcentration?: number | null
  historySufficient?: boolean | null
  navStale?: boolean | null
  missingItems?: string[]
}

export interface StrategyAdviceResult extends BaseAnalysisResult {
  officialRiskLevel?: string | null
  riskAssessmentStatus?: string | null
  currentAllocation?: AllocationItem[]
  targetRanges?: TargetRange[]
  deviations?: AllocationDeviation[]
  constraints?: string[]
  mainObjectives?: string[]
}

export interface AllocationItem {
  assetClass?: string | null
  weight?: number | null
}

export interface TargetRange {
  assetClass?: string | null
  lower?: number | null
  upper?: number | null
}

export interface AllocationDeviation {
  assetClass?: string | null
  currentWeight?: number | null
  targetLower?: number | null
  targetUpper?: number | null
  deviation?: number | null
  status?: string | null
}

export interface RiskAssessmentResult extends BaseAnalysisResult {
  assessmentStatus?: string | null
  assessmentDate?: string | null
  expireTime?: string | null
  riskScore?: number | null
  officialRiskLevel?: string | null
  riskCapacityDescription?: string | null
  portfolioRiskLevel?: string | null
  highestProductRiskLevel?: string | null
  matchResult?: string | null
  concentrationRisk?: string | null
  volatilityRisk?: string | null
  drawdownRisk?: string | null
  liquidityRisk?: string | null
  dataQualityRisk?: string | null
  reassessmentReasons?: string[]
  dimensions?: RiskDimension[]
}

export interface RiskDimension {
  name?: string | null
  level?: string | null
  description?: string | null
}

export interface AiAdvisorContext {
  portfolio?: import('@/types/clientC2').ClientAssetSummary
  listedCount?: number
  incompletePositions?: boolean
  customer: Customer | null
  accounts: WealthAccount[]
  positions: AccountPosition[]
  assets: WealthAccountAsset[]
  incomeDetails: IncomeDetail[]
  recommendedPortfolios: PortfolioProduct[]
}

export interface AiSuggestion {
  title: string
  content: string
  productId?: number
  productName?: string
  actionText?: string
  actionPath?: string
}
