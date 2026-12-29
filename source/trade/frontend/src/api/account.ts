import http from '@/api/http'
import type { ApiResponse, PageResult } from '@/types/common'
import type { AccountPosition, WealthAccount, WealthAccountAsset } from '@/types/client'
import type { WealthAccountOpenRequest, WealthAccountQuery } from '@/types/account'

export function openWealthAccount(data: WealthAccountOpenRequest) {
  return http.post<unknown, ApiResponse<number>>('/api/wealth-accounts/open', data)
}

export function getWealthAccounts(params?: WealthAccountQuery) {
  return http.get<unknown, ApiResponse<PageResult<WealthAccount>>>('/api/wealth-accounts', { params })
}

export function getWealthAccountsByCustomer(customerId: number, status?: string) {
  return http.get<unknown, ApiResponse<WealthAccount[]>>(`/api/wealth-accounts/customer/${customerId}`, { params: { status } })
}

export function getAccountPositions(wealthAccountId: number) {
  return http.get<unknown, ApiResponse<AccountPosition[]>>(`/api/wealth-accounts/${wealthAccountId}/positions`)
}

export function getWealthAccountAssets(params?: { accountId?: number; pageNo?: number; pageSize?: number }) {
  return http.get<unknown, ApiResponse<PageResult<WealthAccountAsset>>>('/api/wealth-account-assets', { params })
}

