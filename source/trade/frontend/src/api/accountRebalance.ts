import http from '@/api/http'
import type { ApiResponse, PageResult } from '@/types/common'

export function getWealthAccounts(params?: Record<string, unknown>) {
  return http.get<unknown, ApiResponse<PageResult<any>>>('/api/wealth-accounts', { params })
}

export function getWealthAccountDetail(accountId: number) {
  return http.get<unknown, ApiResponse<any>>(`/api/wealth-accounts/${accountId}`)
}

export interface PurchasePosting {
  originId: number
  orderId: number
  orderNo: string
  status: string
  errorId?: number
  errorNo?: string
  handleStatus?: string
  requested: number
  filled?: number | null
  reserved: number
  released: number
  charged: number
  refunded: number
  releaseNos?: string
  refundNos?: string
  pending: boolean
  feeMismatch: boolean
}

export function getPurchasePostings(accountId: number) {
  return http.get<unknown, ApiResponse<PurchasePosting[]>>(`/api/wealth-accounts/${accountId}/purchase-postings`)
}

export function getWealthAccountHoldings(accountId: number) {
  return http.get<unknown, ApiResponse<any[]>>(`/api/wealth-accounts/${accountId}/holdings`)
}

export function analyzeWealthAccountDeviation(accountId: number) {
  return http.post<unknown, ApiResponse<any>>(`/api/wealth-accounts/${accountId}/deviation-analysis`)
}

export function getAccountRebalances(params?: Record<string, unknown>) {
  return http.get<unknown, ApiResponse<PageResult<any>>>('/api/account-rebalances', { params })
}

export function getAccountRebalanceDetail(id: number) {
  return http.get<unknown, ApiResponse<any>>(`/api/account-rebalances/${id}`)
}

export interface AccountSuggestion {
  fundId: number
  adjustmentDirection: string
  adjustmentAmount: number
  estimatedShare?: number | null
  currentShare: number
  currentMarketValue: number
  targetMarketValue: number
}

export function createAccountRebalance(data: {
  accountId: number
  productId: number
  rebalanceReason?: string
  creatorName?: string
  expectedSuggestions?: AccountSuggestion[]
  limits?: {fundId: number; direction: string; quantity: number}[]
}) {
  return http.post<unknown, ApiResponse<{ accountRebalanceId: number }>>('/api/account-rebalances', data)
}

export function previewAccountRebalance(id: number) {
  return http.post<unknown, ApiResponse<any>>(`/api/account-rebalances/${id}/preview`)
}

export function validateAccountRebalance(id: number) {
  return http.post<unknown, ApiResponse<any>>(`/api/account-rebalances/${id}/validate`)
}

export function confirmAccountRebalance(id: number, opinion = '确认账户调仓方案') {
  return http.post<unknown, ApiResponse<void>>(`/api/account-rebalances/${id}/confirm`, { opinion })
}

export function rejectAccountRebalance(id: number, reason: string) {
  return http.post<unknown, ApiResponse<void>>(`/api/account-rebalances/${id}/reject`, { reason })
}

export function cancelAccountRebalance(id: number, reason = '取消账户调仓') {
  return http.post<unknown, ApiResponse<void>>(`/api/account-rebalances/${id}/cancel`, { reason })
}

export function generateAccountRebalanceOrders(id: number) {
  return http.post<unknown, ApiResponse<any[]>>(`/api/account-rebalances/${id}/generate-orders`)
}
