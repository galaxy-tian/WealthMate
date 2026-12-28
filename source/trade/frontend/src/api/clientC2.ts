import http from '@/api/http'
import type { ApiResponse, PageResult } from '@/types/common'
import type {
  ClientFeeItem,
  ClientFeeQuery,
  ClientFeeSummary,
  ClientHomeSummary,
  ClientOrderDetail,
  ClientOrderListItem,
  ClientOrderQuery,
  ClientOrderSummary,
  ClientPositionDetail,
  ClientPositionListItem,
} from '@/types/clientC2'
import type { TransactionFlow } from '@/types/trade'

export function getClientHomeSummary() {
  return http.get<unknown, ApiResponse<ClientHomeSummary>>('/api/client/home/summary')
}

export function getClientOrders(params?: ClientOrderQuery) {
  return http.get<unknown, ApiResponse<PageResult<ClientOrderListItem>>>('/api/client/orders', { params })
}

export function getClientOrderSummary() {
  return http.get<unknown, ApiResponse<ClientOrderSummary>>('/api/client/orders/summary')
}

export function getClientOrderDetail(orderId: number) {
  return http.get<unknown, ApiResponse<ClientOrderDetail>>(`/api/client/orders/${orderId}`)
}

export function getClientFees(params?: ClientFeeQuery) {
  return http.get<unknown, ApiResponse<PageResult<ClientFeeItem>>>('/api/client/fees', { params })
}

export function getClientFeeSummary() {
  return http.get<unknown, ApiResponse<ClientFeeSummary>>('/api/client/fees/summary')
}

export function getClientFeeDetail(feeId: number) {
  return http.get<unknown, ApiResponse<ClientFeeItem>>(`/api/client/fees/${feeId}`)
}

export function getClientPositions(params?: { pageNo?: number; pageSize?: number; page?: number; size?: number }) {
  return http.get<unknown, ApiResponse<PageResult<ClientPositionListItem>>>('/api/client/positions', { params })
}

export function getClientPositionDetail(positionId: number) {
  return http.get<unknown, ApiResponse<ClientPositionDetail>>(`/api/client/positions/${positionId}`)
}

export function getClientTransactionFlows(params?: {
  orderId?: number
  pageNo?: number
  pageSize?: number
  productId?: number
  flowType?: string
}) {
  return http.get<unknown, ApiResponse<PageResult<TransactionFlow>>>('/api/client/transaction-flows', { params })
}
