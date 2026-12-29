import http from '@/api/http'
import type { ApiResponse, PageResult } from '@/types/common'
import type {
  ClientRedemptionInput,
  ClientPurchasePreviewRequest,
  ClientPurchaseSubmitRequest,
  ClientTradePreviewResponse,
  ClientTradeRequest,
  ClientTradeSubmitResponse,
  DeliveryOrder,
  DeliveryOrderQuery,
  FeeDetail,
  TradeOrderDetail,
  TradeOrderListItem,
  TradeOrderQuery,
  TransactionFlow,
} from '@/types/trade'

export function buyPortfolio(data: ClientTradeRequest) {
  return http.post<unknown, ApiResponse<number>>('/api/client/trades/buy', data)
}

export function previewClientPurchase(data: ClientPurchasePreviewRequest) {
  return http.post<unknown, ApiResponse<ClientTradePreviewResponse>>('/api/client/purchases/preview', data)
}

export function submitClientPurchase(data: ClientPurchaseSubmitRequest) {
  return http.post<unknown, ApiResponse<ClientTradeSubmitResponse>>('/api/client/purchases', data)
}

export function previewClientRedemption(data: ClientRedemptionInput) {
  return http.post<unknown, ApiResponse<ClientTradePreviewResponse>>('/api/client/redemptions/preview', data)
}

export function submitClientRedemption(data: ClientRedemptionInput & { clientRequestId: string; ruleRevision?:number }) {
  return http.post<unknown, ApiResponse<ClientTradeSubmitResponse>>('/api/client/redemptions', data)
}

export function findTradeResult(tradeType: 'PURCHASE' | 'REDEMPTION', clientRequestId: string) {
  return http.get<unknown, ApiResponse<ClientTradeSubmitResponse>>('/api/client/trades/result', {
    params: { tradeType, clientRequestId },
  })
}

export function redeemPortfolio(data: ClientTradeRequest) {
  return http.post<unknown, ApiResponse<number>>('/api/client/trades/redeem', data)
}

export function getTradeOrders(params?: TradeOrderQuery) {
  return http.get<unknown, ApiResponse<PageResult<TradeOrderListItem>>>('/api/trade-orders', { params })
}

export function getTradeOrderDetail(orderId: number) {
  return http.get<unknown, ApiResponse<TradeOrderDetail>>(`/api/trade-orders/${orderId}`)
}

export function getDeliveryOrders(params?: DeliveryOrderQuery) {
  return http.get<unknown, ApiResponse<PageResult<DeliveryOrder>>>('/api/delivery-orders', { params })
}

export function getFeeDetails(params?: { accountId?: number; productId?: number; pageNo?: number; pageSize?: number }) {
  return http.get<unknown, ApiResponse<PageResult<FeeDetail>>>('/api/fee-details', { params })
}

export function getTransactionFlows(params?: { accountId?: number; customerId?: number; productId?: number; flowType?: string; pageNo?: number; pageSize?: number }) {
  return http.get<unknown, ApiResponse<PageResult<TransactionFlow>>>('/api/transaction-flows', { params })
}
