import http from '@/api/http'
import type { ApiResponse, PageResult } from '@/types/common'
import type {
  BacktestComparePayload,
  BacktestCompareResult,
  BacktestCreatePayload,
  BacktestQuery,
  StrategyBacktest,
  StrategyBacktestAssetSnapshot,
  StrategyBacktestHoldingSnapshot,
  StrategyBacktestMetrics,
  StrategyBacktestNavPoint,
  StrategyBacktestStatus,
  StrategyBacktestTrade,
} from '@/types/operation'

export function getBacktests(params?: BacktestQuery) {
  return http.get<unknown, ApiResponse<PageResult<StrategyBacktest>>>('/api/backtests', { params })
}

export function createBacktest(strategyId: number, data: BacktestCreatePayload) {
  return http.post<unknown, ApiResponse<StrategyBacktest>>(`/api/strategies/${strategyId}/backtests`, data)
}

export function executeBacktest(backtestId: number) {
  return http.post<unknown, ApiResponse<StrategyBacktest>>(`/api/backtests/${backtestId}/execute`)
}

export function getBacktestStatus(backtestId: number) {
  return http.get<unknown, ApiResponse<StrategyBacktestStatus>>(`/api/backtests/${backtestId}/status`)
}

export function getBacktest(backtestId: number) {
  return http.get<unknown, ApiResponse<StrategyBacktest>>(`/api/backtests/${backtestId}`)
}

export function getBacktestResult(backtestId: number) {
  return http.get<unknown, ApiResponse<StrategyBacktestMetrics>>(`/api/backtests/${backtestId}/result`)
}

export function getBacktestNav(backtestId: number, params?: { startDate?: string; endDate?: string }) {
  return http.get<unknown, ApiResponse<StrategyBacktestNavPoint[]>>(`/api/backtests/${backtestId}/nav`, { params })
}

export function getBacktestHoldings(backtestId: number, params?: { snapshotDate?: string }) {
  return http.get<unknown, ApiResponse<StrategyBacktestHoldingSnapshot[]>>(`/api/backtests/${backtestId}/holdings`, { params })
}

export function getBacktestTrades(backtestId: number) {
  return http.get<unknown, ApiResponse<StrategyBacktestTrade[]>>(`/api/backtests/${backtestId}/trades`)
}

export function getBacktestAssetAllocation(backtestId: number) {
  return http.get<unknown, ApiResponse<StrategyBacktestAssetSnapshot[]>>(`/api/backtests/${backtestId}/asset-allocation`)
}

export function retryBacktest(backtestId: number) {
  return http.post<unknown, ApiResponse<StrategyBacktest>>(`/api/backtests/${backtestId}/retry`)
}

export function cancelBacktest(backtestId: number) {
  return http.post<unknown, ApiResponse<StrategyBacktestStatus>>(`/api/backtests/${backtestId}/cancel`)
}

export function copyBacktest(backtestId: number) {
  return http.post<unknown, ApiResponse<StrategyBacktest>>(`/api/backtests/${backtestId}/copy`)
}

export function compareBacktests(data: BacktestComparePayload) {
  return http.post<unknown, ApiResponse<BacktestCompareResult>>('/api/backtests/compare', data)
}
