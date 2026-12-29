import http from '@/api/http'
import type { ApiResponse, PageResult } from '@/types/common'
import type {
  CurrentHoldings,
  RebalanceCheckResult,
  RebalanceSuggestion,
  RebalanceTask,
  RebalanceTaskDetail,
  StrategyMonitorDetail,
  StrategyMonitorRule,
  StrategyMonitorSummary,
  StrategyRebalanceRule,
  StrategyWarning,
  WarningDistribution,
  WarningTrend,
  WeightDeviation,
} from '@/types/rebalanceMonitor'

export function getRebalanceRule(strategyId: number) {
  return http.get<unknown, ApiResponse<StrategyRebalanceRule>>(`/api/strategies/${strategyId}/rebalance-rule`)
}

export function saveRebalanceRule(strategyId: number, data: StrategyRebalanceRule) {
  return http.put<unknown, ApiResponse<void>>(`/api/strategies/${strategyId}/rebalance-rule`, data)
}

export function getCurrentHoldings(strategyId: number) {
  return http.get<unknown, ApiResponse<CurrentHoldings>>(`/api/strategies/${strategyId}/current-holdings`)
}

export function getWeightDeviation(strategyId: number) {
  return http.get<unknown, ApiResponse<WeightDeviation>>(`/api/strategies/${strategyId}/weight-deviation`)
}

export function runRebalanceCheck(strategyId: number, manual = false) {
  return http.post<unknown, ApiResponse<RebalanceCheckResult>>(`/api/strategies/${strategyId}/rebalance-check`, { manual })
}

export function generateRebalanceSuggestion(strategyId: number, data?: Record<string, unknown>) {
  return http.post<unknown, ApiResponse<RebalanceSuggestion>>(`/api/strategies/${strategyId}/rebalance-suggestion`, data || {})
}

export function simulateRebalance(strategyId: number, data?: Record<string, unknown>) {
  return http.post<unknown, ApiResponse<RebalanceSuggestion>>(`/api/strategies/${strategyId}/rebalance-simulate`, data || {})
}

export function createStrategyRebalanceTask(strategyId: number, data?: Record<string, unknown>) {
  return http.post<unknown, ApiResponse<RebalanceTaskDetail>>(`/api/strategies/${strategyId}/rebalance-tasks`, data || {})
}

export function getStrategyRebalanceTasks(params?: Record<string, unknown>) {
  return http.get<unknown, ApiResponse<PageResult<RebalanceTask>>>('/api/rebalance-tasks', { params })
}

export function getStrategyRebalanceTaskDetail(taskId: number) {
  return http.get<unknown, ApiResponse<RebalanceTaskDetail>>(`/api/rebalance-tasks/${taskId}`)
}

export function confirmRebalanceTask(taskId: number, reason?: string) {
  return http.post<unknown, ApiResponse<void>>(`/api/rebalance-tasks/${taskId}/confirm`, { reason })
}

export function rejectRebalanceTask(taskId: number, reason: string) {
  return http.post<unknown, ApiResponse<void>>(`/api/rebalance-tasks/${taskId}/reject`, { reason })
}

export function cancelRebalanceTask(taskId: number, reason?: string) {
  return http.post<unknown, ApiResponse<void>>(`/api/rebalance-tasks/${taskId}/cancel`, { reason })
}

export function getStrategyMonitorSummary() {
  return http.get<unknown, ApiResponse<StrategyMonitorSummary>>('/api/strategy-monitor/summary')
}

export function getStrategyMonitor(strategyId: number) {
  return http.get<unknown, ApiResponse<StrategyMonitorDetail>>(`/api/strategies/${strategyId}/monitor`)
}

export function getMonitorRules(strategyId: number) {
  return http.get<unknown, ApiResponse<StrategyMonitorRule[]>>(`/api/strategies/${strategyId}/monitor-rules`)
}

export function saveMonitorRule(strategyId: number, data: StrategyMonitorRule) {
  if (data.ruleId) {
    return http.put<unknown, ApiResponse<void>>(`/api/monitor-rules/${data.ruleId}`, data)
  }
  return http.post<unknown, ApiResponse<{ ruleId: number }>>(`/api/strategies/${strategyId}/monitor-rules`, data)
}

export function runStrategyMonitorCheck(strategyId: number) {
  return http.post<unknown, ApiResponse<unknown>>(`/api/strategies/${strategyId}/monitor-check`)
}

export function runAllStrategyMonitorCheck() {
  return http.post<unknown, ApiResponse<unknown>>('/api/strategy-monitor/check-all')
}

export function getStrategyWarnings(params?: Record<string, unknown>) {
  return http.get<unknown, ApiResponse<PageResult<StrategyWarning>>>('/api/strategy-warnings', { params })
}

export function getStrategyWarningDetail(warningId: number) {
  return http.get<unknown, ApiResponse<StrategyWarning>>(`/api/strategy-warnings/${warningId}`)
}

export function actionStrategyWarning(warningId: number, action: string, handleOpinion?: string) {
  return http.post<unknown, ApiResponse<void>>(`/api/strategy-warnings/${warningId}/${action}`, {
    handleOpinion,
  })
}

export function getStrategyWarningTrend() {
  return http.get<unknown, ApiResponse<WarningTrend[]>>('/api/strategy-warnings/trend')
}

export function getStrategyWarningDistribution() {
  return http.get<unknown, ApiResponse<WarningDistribution[]>>('/api/strategy-warnings/distribution')
}
