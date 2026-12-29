import { beforeEach, describe, expect, it, vi } from 'vitest'
import {
  buyPortfolio,
  getDeliveryOrders,
  getFeeDetails,
  getTradeOrderDetail,
  getTradeOrders,
  getTransactionFlows,
  redeemPortfolio,
} from './trade'
import {
  getPositionChangeLogs,
  getReconciliationIssue,
  getReconciliationIssues,
  getReconciliationSummary,
  getSettlementLedgerTrace,
  getTradeLedgerTrace,
  querySettlementLedgerTrace,
  queryTradeLedgerTrace,
} from './reconciliation'
import {
  cancelOperationTradeOrder,
  confirmDeliveryMock,
  getOperationDeliveryOrders,
  getOperationSettlementDetail,
  getOperationSettlementTrace,
  getOperationTradeCharts,
  getOperationTradeOrderDetail,
  getOperationTradeOrders,
  getOperationTransactionFlows,
  rejectOperationTradeOrder,
  submitOperationTradeOrder,
} from './operationTrade'

const httpMock = vi.hoisted(() => ({
  get: vi.fn(),
  post: vi.fn(),
}))

vi.mock('@/api/http', () => ({
  default: httpMock,
}))

describe('trade and reconciliation api wrappers', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('builds client trade requests without real network access', () => {
    const payload = { productId: 21, amount: 1000, wealthAccountId: 8 } as never

    buyPortfolio(payload)
    redeemPortfolio({ productId: 21, share: 50, wealthAccountId: 8 } as never)
    getTradeOrders({ status: 'SUBMITTED', pageNo: 2, pageSize: 20 })
    getTradeOrderDetail(99)
    getDeliveryOrders({ result: 'SUCCESS', pageNo: 1 })
    getFeeDetails({ accountId: 8, productId: 21 })
    getTransactionFlows({ accountId: 8, flowType: 'BUY_CONFIRM' })

    expect(httpMock.post).toHaveBeenCalledWith('/api/client/trades/buy', payload)
    expect(httpMock.post).toHaveBeenCalledWith('/api/client/trades/redeem', {
      productId: 21,
      share: 50,
      wealthAccountId: 8,
    })
    expect(httpMock.get).toHaveBeenCalledWith('/api/trade-orders', {
      params: { status: 'SUBMITTED', pageNo: 2, pageSize: 20 },
    })
    expect(httpMock.get).toHaveBeenCalledWith('/api/trade-orders/99')
    expect(httpMock.get).toHaveBeenCalledWith('/api/delivery-orders', { params: { result: 'SUCCESS', pageNo: 1 } })
    expect(httpMock.get).toHaveBeenCalledWith('/api/fee-details', { params: { accountId: 8, productId: 21 } })
    expect(httpMock.get).toHaveBeenCalledWith('/api/transaction-flows', { params: { accountId: 8, flowType: 'BUY_CONFIRM' } })
  })

  it('encodes reconciliation issue codes and forwards query params', () => {
    getReconciliationSummary({ includeTestData: false })
    getReconciliationIssues({ status: 'OPEN', includeTestData: true })
    getReconciliationIssue('ISSUE A/1', { includeTestData: true })
    getTradeLedgerTrace(88, { includeTestData: true })
    queryTradeLedgerTrace({ businessKey: 'TRADE:2026:001', includeTestData: false })
    getSettlementLedgerTrace(7)
    querySettlementLedgerTrace({ deliveryNo: 'SETTLE-001', includeTestData: false })
    getPositionChangeLogs({ wealthAccountId: 8, includeTestData: true })

    expect(httpMock.get).toHaveBeenCalledWith('/api/operation/reconciliation/summary', {
      params: { includeTestData: false },
    })
    expect(httpMock.get).toHaveBeenCalledWith('/api/operation/reconciliation/issues', {
      params: { status: 'OPEN', includeTestData: true },
    })
    expect(httpMock.get).toHaveBeenCalledWith('/api/operation/reconciliation/issues/ISSUE%20A%2F1', {
      params: { includeTestData: true },
    })
    expect(httpMock.get).toHaveBeenCalledWith('/api/operation/trades/88/ledger-trace', {
      params: { includeTestData: true },
    })
    expect(httpMock.get).toHaveBeenCalledWith('/api/operation/trades/ledger-trace', {
      params: { businessKey: 'TRADE:2026:001', includeTestData: false },
    })
    expect(httpMock.get).toHaveBeenCalledWith('/api/operation/settlements/7/ledger-trace', { params: undefined })
    expect(httpMock.get).toHaveBeenCalledWith('/api/operation/settlements/ledger-trace', {
      params: { deliveryNo: 'SETTLE-001', includeTestData: false },
    })
    expect(httpMock.get).toHaveBeenCalledWith('/api/operation/positions/change-logs', {
      params: { wealthAccountId: 8, includeTestData: true },
    })
  })

  it('routes operation trade state changes to the expected endpoints', () => {
    getOperationTradeOrders({ status: 'EXECUTING', pageNo: 3 })
    getOperationTradeOrderDetail(10)
    submitOperationTradeOrder(10)
    rejectOperationTradeOrder(10, 'missing docs')
    cancelOperationTradeOrder(10)
    getOperationDeliveryOrders({ result: 'PENDING' })
    getOperationSettlementDetail(3)
    getOperationSettlementTrace(3)
    confirmDeliveryMock({ deliveryId: 3, result: 'SUCCESS' })
    confirmDeliveryMock({ orderId: 10, result: 'FAILED', errorReason: 'nav_missing' })
    getOperationTransactionFlows({ customerId: 1, pageSize: 50 })
    getOperationTradeCharts({ days: 30 })

    expect(httpMock.get).toHaveBeenCalledWith('/api/trade-orders', { params: { status: 'EXECUTING', pageNo: 3 } })
    expect(httpMock.get).toHaveBeenCalledWith('/api/trade-orders/10')
    expect(httpMock.post).toHaveBeenCalledWith('/api/trade-orders/10/submit')
    expect(httpMock.post).toHaveBeenCalledWith('/api/trade-orders/10/reject', { rejectReason: 'missing docs' })
    expect(httpMock.post).toHaveBeenCalledWith('/api/trade-orders/10/cancel')
    expect(httpMock.get).toHaveBeenCalledWith('/api/settlements', { params: { result: 'PENDING' } })
    expect(httpMock.get).toHaveBeenCalledWith('/api/settlements/3')
    expect(httpMock.get).toHaveBeenCalledWith('/api/settlements/3/trace')
    expect(httpMock.post).toHaveBeenCalledWith('/api/settlements/3/confirm', { deliveryId: 3, result: 'SUCCESS' })
    expect(httpMock.post).toHaveBeenCalledWith('/api/delivery-orders/mock-confirm', {
      orderId: 10,
      result: 'FAILED',
      errorReason: 'nav_missing',
    })
    expect(httpMock.get).toHaveBeenCalledWith('/api/transaction-flows', { params: { customerId: 1, pageSize: 50 } })
    expect(httpMock.get).toHaveBeenCalledWith('/api/trades/charts', { params: { days: 30 } })
  })
})
