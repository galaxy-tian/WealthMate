import http from '@/api/http'
import type { ApiResponse, PageResult } from '@/types/common'
import type { AccountPosition, IncomeDetail, TradeOrder, WealthAccount, WealthAccountAsset, WealthAccountQuery } from '@/types/client'

export function getWealthAccounts(params: WealthAccountQuery) {
  return http.get<unknown, ApiResponse<PageResult<WealthAccount>>>('/api/wealth-accounts', { params })
}

export function getAccountPositions(wealthAccountId: number) {
  return http.get<unknown, ApiResponse<AccountPosition[]>>(`/api/wealth-accounts/${wealthAccountId}/positions`)
}

export function getWealthAccountAssets(params: { accountId?: number; pageNo?: number; pageSize?: number }) {
  return http.get<unknown, ApiResponse<PageResult<WealthAccountAsset>>>('/api/wealth-account-assets', { params })
}

export function getIncomeDetails(params: { accountId?: number; productId?: number; fundId?: number; pageNo?: number; pageSize?: number }) {
  return http.get<unknown, ApiResponse<PageResult<IncomeDetail>>>('/api/income-details', { params })
}

export function getTradeOrders(params: { productId?: number; wealthAccountId?: number; orderType?: string; status?: string; pageNo?: number; pageSize?: number }) {
  return http.get<unknown, ApiResponse<PageResult<TradeOrder>>>('/api/trade-orders', { params })
}
