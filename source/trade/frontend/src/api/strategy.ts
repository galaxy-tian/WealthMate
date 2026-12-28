import http from '@/api/http'
import type { ApiResponse, PageResult } from '@/types/common'
import type {
  BacktestRunPayload,
  Strategy,
  StrategyAssetAllocation,
  StrategyBacktest,
  StrategyBacktestMetrics,
  StrategyBacktestNavPoint,
  StrategyCharts,
  StrategyDetail,
  StrategyHolding,
  StrategyPayload,
  StrategyPerformance,
  StrategyQuery,
  StrategyRiskMetric,
  StrategyRiskValidation,
  StrategyRebalanceRecord,
  StrategyWarning,
  StrategyWeightValidation,
} from '@/types/operation'

export function getStrategies(params?: StrategyQuery) {
  return http.get<unknown, ApiResponse<PageResult<Strategy>>>('/api/strategies', { params })
}

export function getStrategyDetail(strategyId: number) {
  return http.get<unknown, ApiResponse<StrategyDetail>>(`/api/strategies/${strategyId}`)
}

export function createStrategy(data: StrategyPayload) {
  return http.post<unknown, ApiResponse<{ strategyId: number }>>('/api/strategies', data)
}

export function updateStrategy(strategyId: number, data: StrategyPayload) {
  return http.put<unknown, ApiResponse<void>>(`/api/strategies/${strategyId}`, data)
}

export function updateStrategyStatus(strategyId: number, status: string, remark?: string) {
  return http.post<unknown, ApiResponse<void>>(`/api/strategies/${strategyId}/status`, { status, remark })
}

export function runStrategyBacktest(strategyId: number, data: BacktestRunPayload) {
  return http.post<unknown, ApiResponse<StrategyBacktest>>(`/api/strategies/${strategyId}/backtests/run`, data)
}

export function getStrategyCharts(strategyId: number) {
  return http.get<unknown, ApiResponse<StrategyCharts>>(`/api/strategies/${strategyId}/charts`)
}

export function getStrategyHoldings(strategyId: number) {
  return http.get<unknown, ApiResponse<StrategyHolding[]>>(`/api/strategies/${strategyId}/funds`)
}

export function getStrategyFunds(strategyId: number) {
  return getStrategyHoldings(strategyId)
}

export function saveStrategyFunds(strategyId: number, holdings: StrategyHolding[]) {
  return http.post<unknown, ApiResponse<void>>(`/api/strategies/${strategyId}/funds`, { strategyId, holdings })
}

export function updateStrategyFund(strategyId: number, fundId: number, holding: StrategyHolding) {
  return http.put<unknown, ApiResponse<void>>(`/api/strategies/${strategyId}/funds/${fundId}`, holding)
}

export function deleteStrategyFund(strategyId: number, fundId: number) {
  return http.delete<unknown, ApiResponse<void>>(`/api/strategies/${strategyId}/funds/${fundId}`)
}

export function getStrategyAssetAllocation(strategyId: number) {
  return http.get<unknown, ApiResponse<StrategyAssetAllocation[]>>(`/api/strategies/${strategyId}/asset-allocation`)
}

export function saveStrategyAssetAllocation(strategyId: number, assetAllocations: StrategyAssetAllocation[]) {
  return http.put<unknown, ApiResponse<void>>(`/api/strategies/${strategyId}/asset-allocation`, assetAllocations)
}

export function validateStrategyWeights(data: {
  strategyId?: number
  assetAllocations?: StrategyAssetAllocation[]
  holdings?: StrategyHolding[]
}) {
  return http.post<unknown, ApiResponse<StrategyWeightValidation>>('/api/strategies/validate-weights', data)
}

export function validateStrategyRisk(data: {
  strategyType?: string
  riskLevel?: string
  assetAllocations?: StrategyAssetAllocation[]
  holdings?: StrategyHolding[]
}) {
  return http.post<unknown, ApiResponse<StrategyRiskValidation>>('/api/strategies/validate-risk', data)
}

export function getStrategyPerformance(strategyId: number) {
  return http.get<unknown, ApiResponse<StrategyPerformance[]>>(`/api/strategies/${strategyId}/performance`)
}

export function getStrategyRiskMetric(strategyId: number) {
  return http.get<unknown, ApiResponse<StrategyRiskMetric>>(`/api/strategies/${strategyId}/risk`)
}

export function getStrategyBacktests(strategyId: number) {
  return http.get<unknown, ApiResponse<StrategyBacktest[]>>('/api/strategy-backtests', { params: { strategyId } })
}

export function getStrategyBacktest(backtestId: number) {
  return http.get<unknown, ApiResponse<StrategyBacktest>>(`/api/strategy-backtests/${backtestId}`)
}

export function getStrategyBacktestNav(backtestId: number, params?: { startDate?: string; endDate?: string }) {
  return http.get<unknown, ApiResponse<StrategyBacktestNavPoint[]>>(`/api/strategy-backtests/${backtestId}/nav`, { params })
}

export function getStrategyBacktestMetrics(backtestId: number) {
  return http.get<unknown, ApiResponse<StrategyBacktestMetrics>>(`/api/strategy-backtests/${backtestId}/metrics`)
}

export function getStrategyRebalanceRecords(strategyId: number, params?: { pageNo?: number; pageSize?: number }) {
  return http.get<unknown, ApiResponse<PageResult<StrategyRebalanceRecord>>>(`/api/strategies/${strategyId}/rebalance-records`, { params })
}

export function getStrategyWarnings(params?: { strategyId?: number; status?: string; warningLevel?: string; pageNo?: number; pageSize?: number }) {
  return http.get<unknown, ApiResponse<PageResult<StrategyWarning>>>('/api/strategy-warnings', { params })
}

export function checkStrategyMonitor(strategyId: number) {
  return http.post<unknown, ApiResponse<unknown>>(`/api/strategies/${strategyId}/monitor/check`)
}
