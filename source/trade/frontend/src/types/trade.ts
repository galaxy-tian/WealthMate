import type { PageQuery } from '@/types/common'
import type { TradeOrder } from '@/types/client'

export interface ClientTradeRequest {
  customerId?: number
  productId: number
  wealthAccountId?: number
  amount: number
  clientRequestId?: string
}

export interface ClientRedemptionInput {
  positionId: number
  shares: number
}

export interface ClientPurchasePreviewRequest {
  accountId?: number
  productId: number
  amount: number
}

export interface ClientPurchaseSubmitRequest extends ClientPurchasePreviewRequest {
  ruleRevision?: number
  clientRequestId: string
}

export interface TradeSchedule {
  tradeDate: string
  confirmDate?: string | null
  actualConfirmDate?: string | null
  confirmDays: number
  cutoff: string
  reason: string
  state?: string
}

export interface ClientTradePreviewResponse {
  ruleRevision?: number
  schedule?: TradeSchedule
  notices?: string[]
  componentFees?: Record<number, number>
  componentRates?: Record<number, number>
  tradeType?: string
  productId?: number
  productName?: string
  productRiskLevel?: string
  productRiskLevelLabel?: string
  customerId?: number
  customerNo?: string
  customerName?: string
  accountId?: number
  accountNo?: string
  accountName?: string
  accountDisplayName?: string
  positionId?: number
  amount?: number
  shares?: number
  availableCash?: number
  availableShare?: number
  appendPurchase?: boolean
  holdingShare?: number
  pendingShare?: number
  referenceNav?: number
  navDate?: string
  allocations?: { fundId: number; fundCode: string; fundName: string; amount: number; shares: number }[]
  minBuyAmount?: number
  minAppendAmount?: number
  minRedeemAmount?: number
  feeRate?: number
  originalFeeRate?: number
  discountedFeeRate?: number
  feeWaived?: boolean
  feeDescription?: string
  estimatedFee?: number
  estimatedConfirmAmount?: number
  estimatedTotalDebit?: number
  estimatedProcessTime?: string
  suitabilityPassed?: boolean
  suitabilityCheckedAt?: string
  suitabilityExpireAt?: string
  agreementsSigned?: boolean
  agreementSignedAt?: string
  identityVerified?: boolean
  identityVerifiedAt?: string
  allowSubmit?: boolean
  blockingReasons?: string[]
  warnings?: string[]
}

export interface ClientTradeSubmitResponse {
  orderId: number
  orderNo?: string
  orderType?: string
  orderTypeLabel?: string
  status?: string
  statusLabel?: string
  productId?: number
  productName?: string
  amount?: number
  shares?: number
  feeRate?: number
  estimatedFee?: number
  estimatedTotalDebit?: number
  feeDescription?: string
  clientRequestId?: string
  duplicated?: boolean
  submittedAt?: string
}

export interface TradeOrderQuery extends PageQuery {
  taskId?: number
  productId?: number
  wealthAccountId?: number
  status?: string
  orderType?: string
  includeTestData?: boolean
}

export interface TradeOrderItem {
  orderItemId?: number
  orderId?: number
  fundId?: number
  fundCode?: string
  fundName?: string
  direction?: string
  amount?: number
  shareAmount?: number
  status?: string
}

export type SettlementResult = 'SUCCESS' | 'PARTIAL_SUCCESS' | 'FAILED'
export interface SettlementReport {
  actualConfirmDate?: string
  orderId: number
  result: SettlementResult
  items: {
    deliveryId: number
    orderItemId: number
    result: SettlementResult
    tradeDate?: string
    executionNav?: number
    confirmedAmount: string
    confirmedShare: string
    errorReason?: string
  }[]
}

export interface DeliveryOrder {
  tradeDate?: string
  executionNav?: number
  publishedNav?: number
  latestNav?: number
  orderStatus?: string
  applyAmount?: number
  applyShare?: number
  referenceNav?: number
  errorId?: number
  errorNo?: string
  failedAmount?: number
  beforeQuantity?: number
  changeQuantity?: number
  afterQuantity?: number
  flowNo?: string
  cashChange?: number
  availableCash?: number
  frozenAmount?: number
  totalAsset?: number
  snapshotCash?: number
  snapshotFrozen?: number
  snapshotTotal?: number
  snapshotDate?: string
  deliveryId?: number
  deliveryNo?: string
  orderId?: number
  orderNo?: string
  taskId?: number
  productId?: number
  productName?: string
  orderItemId?: number
  wealthAccountId?: number
  accountNo?: string
  fundId?: number
  fundCode?: string
  fundName?: string
  direction?: string
  confirmedAmount?: number
  confirmedShare?: number
  feeAmount?: number
  result?: string
  errorCode?: string
  errorReason?: string
  confirmedAt?: string
}

export interface DeliveryOrderQuery extends PageQuery {
  deliveryIdText?: string
  orderId?: number
  orderNo?: string
  deliveryNo?: string
  wealthAccountId?: number
  result?: string
  includeTestData?: boolean
}

export interface TradeOrderDetail {
  schedule?: TradeSchedule
  errorRecordId?: number
  taskNo?: string
  rebalanceNo?: string
  rejectReason?: string
  errorLinks?: Array<{
    errorId: number; errorNo: string; handleStatus: string; orderItemId: number
    originalOrderId: number; originalOrderNo: string; retryOrderId?: number; retryOrderNo?: string
  }>
  accountRebalanceId?: number
  orderId: number
  orderNo?: string
  taskId?: number
  productId?: number
  productName?: string
  wealthAccountId?: number
  accountNo?: string
  customerNo?: string
  customerName?: string
  accountName?: string
  accountDisplayName?: string
  orderType?: string
  status?: string
  items?: TradeOrderItem[]
  deliveries?: DeliveryOrder[]
  fees?: FeeDetail[]
}

export interface TransactionFlow {
  flowTypeLabel?: string
  orderId?: number
  orderNo?: string
  id?: number
  accountId?: number
  customerId?: number
  productId?: number
  flowNo?: string
  flowType?: string
  amount?: number
  beforeAmount?: number
  afterAmount?: number
  status?: string
  flowTime?: string
  remark?: string
}

export interface FeeDetail {
  id?: number
  accountId?: number
  productId?: number
  orderId?: number
  tradeOrderId?: number
  settlementId?: number
  feeType?: string
  feeAmount?: number
  feeDate?: string
  feeRate?: number
  calculationBase?: number
  feeDescription?: string
  status?: string
  remark?: string
}

export type TradeOrderListItem = TradeOrder & {
  errorRecordId?: number
  direction?: string
  settlementStatus?: string
  itemCount?: number
  pendingCount?: number
  openErrorCount?: number
  originalOrderNo?: string
}
