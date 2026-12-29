import http from '@/api/http'
import type { ApiResponse, PageResult } from '@/types/common'

export interface ErrorTradeQuery {
  keyword?: string
  errorType?: string
  handleStatus?: string
  productId?: number
  accountId?: number
  includeTestData?: boolean
  pageNo?: number
  pageSize?: number
}

export interface ErrorTradeActionPayload {
  handleMethod?: string
  replacementFundId?: number
  adjustedAmount?: number
  adjustedShare?: number
  operatorName?: string
  opinion?: string
  reason?: string
}

export function getTradeErrorTasks(params?: ErrorTradeQuery) {
  return http.get<unknown, ApiResponse<PageResult<any>>>('/api/error-trades', { params })
}

export function getTradeErrorDetail(errorId: number) {
  return http.get<unknown, ApiResponse<any>>(`/api/error-trades/${errorId}`)
}

export function getReplacementCandidates(errorId: number) {
  return http.get<unknown, ApiResponse<any[]>>(`/api/error-trades/${errorId}/replacement-candidates`)
}

export function refreshReplacementCandidates(errorId: number) {
  return http.post<unknown, ApiResponse<any[]>>(`/api/error-trades/${errorId}/refresh-candidates`)
}

export function selectReplacementFund(errorId: number, data: ErrorTradeActionPayload) {
  return http.post<unknown, ApiResponse<void>>(`/api/error-trades/${errorId}/select-replacement`, data)
}

export function validateErrorPlan(errorId: number, data?: ErrorTradeActionPayload) {
  return http.post<unknown, ApiResponse<any>>(`/api/error-trades/${errorId}/validate`, data || {})
}

export function createRetryOrder(errorId: number, data?: ErrorTradeActionPayload) {
  return http.post<unknown, ApiResponse<{ orderId: number }>>(`/api/error-trades/${errorId}/create-retry-order`, data || {})
}

export function resubmitErrorTask(errorId: number) {
  return http.post<unknown, ApiResponse<{ orderId: number }>>(`/api/error-trades/${errorId}/resubmit`)
}

export function analyzeErrorTrade(errorId: number) {
  return http.post<unknown, ApiResponse<void>>(`/api/error-trades/${errorId}/analyze`, { operatorName: '交易运营员' })
}

export function resolveErrorTrade(errorId: number, opinion: string) {
  return http.post<unknown, ApiResponse<void>>(`/api/error-trades/${errorId}/resolve`, { operatorName: '交易运营员', opinion })
}

export function ignoreErrorTrade(errorId: number, opinion: string) {
  return http.post<unknown, ApiResponse<void>>(`/api/error-trades/${errorId}/ignore`, { operatorName: '交易运营员', opinion })
}

export function closeErrorTrade(errorId: number, opinion: string) {
  return http.post<unknown, ApiResponse<void>>(`/api/error-trades/${errorId}/close`, { operatorName: '交易运营员', opinion })
}

export function replaceErrorFund(data: { errorTaskId: number; replacementFundId: number }) {
  return selectReplacementFund(data.errorTaskId, { replacementFundId: data.replacementFundId })
}
