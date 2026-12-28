import http from '@/api/http'
import type { ApiResponse, PageResult } from '@/types/common'
import type { OperationTradeCharts, OperationTradeQuery } from '@/types/operation'
import type { SettlementReport, DeliveryOrder, DeliveryOrderQuery, TradeOrderDetail, TradeOrderListItem, TransactionFlow } from '@/types/trade'

export function getOperationTradeOrders(params?: OperationTradeQuery) {
  return http.get<unknown, ApiResponse<PageResult<TradeOrderListItem>>>('/api/trade-orders', { params })
}

export function getOperationTradeOrderDetail(orderId: number) {
  return http.get<unknown, ApiResponse<TradeOrderDetail>>(`/api/trade-orders/${orderId}`)
}

export function getOperationDeliveryOrders(params?: DeliveryOrderQuery) {
  return http.get<unknown, ApiResponse<PageResult<DeliveryOrder>>>('/api/settlements', { params })
}

/** Compatibility wrapper for existing clients. New screens send one complete report. */
export function confirmDeliveryMock(data: { deliveryId?: number; orderId?: number; result?: string; errorReason?: string }) {
  return http.post<unknown, ApiResponse<void>>(data.deliveryId ? `/api/settlements/${data.deliveryId}/confirm` : '/api/delivery-orders/mock-confirm', data)
}

export function confirmSettlement(data: SettlementReport) {
  return http.post<unknown, ApiResponse<void>>('/api/trades/settlements/confirm', data)
}

export function getOperationSettlementDetail(settlementId: number) {
  return http.get<unknown, ApiResponse<DeliveryOrder>>(`/api/settlements/${settlementId}`)
}

export function getOperationSettlementTrace(settlementId: number) {
  return http.get<unknown, ApiResponse<Record<string, unknown>>>(`/api/settlements/${settlementId}/trace`)
}

export function submitOperationTradeOrder(orderId: number) {
  return http.post<unknown, ApiResponse<void>>(`/api/trade-orders/${orderId}/submit`)
}

export function rejectOperationTradeOrder(orderId: number, rejectReason: string) {
  return http.post<unknown, ApiResponse<void>>(`/api/trade-orders/${orderId}/reject`, { rejectReason })
}

export function cancelOperationTradeOrder(orderId: number) {
  return http.post<unknown, ApiResponse<void>>(`/api/trade-orders/${orderId}/cancel`)
}

export function getOperationTransactionFlows(params?: { accountId?: number; customerId?: number; productId?: number; flowType?: string; pageNo?: number; pageSize?: number }) {
  return http.get<unknown, ApiResponse<PageResult<TransactionFlow>>>('/api/transaction-flows', { params })
}

export function getOperationTradeCharts(params?: { days?: number }) {
  return http.get<unknown, ApiResponse<OperationTradeCharts>>('/api/trades/charts', { params })
}
