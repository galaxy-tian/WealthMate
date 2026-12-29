import type { PageQuery } from '@/types/common'

export interface ReconciliationSummary {
  openIssueCount: number
  p0IssueCount: number
  p1IssueCount: number
  p2IssueCount: number
  pendingManualEvidenceCount: number
  blockedIssueCount: number
  newTraceCompleteCount: number
  newTraceTotalCount: number
  newTraceCompleteRate: number
  historicalMissingFlowCount: number
  historicalMissingFeeCount: number
}

export interface ReconciliationIssue {
  accountNo?: string
  orderNo?: string
  deliveryNo?: string
  id?: number
  issueCode?: string
  issueType?: string
  riskLevel?: string
  status?: string
  title?: string
  description?: string
  wealthAccountId?: number
  sourceTradeOrderId?: number
  sourceDeliveryOrderId?: number
  sourceAuditNo?: string
  blockingReasons?: string
  evidenceLevel?: string
  detailJson?: string | Record<string, unknown>
  discoveredAt?: string
  lastReviewedAt?: string
  resolutionNote?: string
}

export interface ReconciliationIssueQuery extends PageQuery {
  wealthAccountIdText?: string
  sourceTradeOrderIdText?: string
  sourceDeliveryOrderIdText?: string
  issueCode?: string
  issueType?: string
  riskLevel?: string
  status?: string
  wealthAccountId?: number
  sourceTradeOrderId?: number
  sourceDeliveryOrderId?: number
  discoveredFrom?: string
  discoveredTo?: string
  includeTestData?: boolean
}

export interface ChainNode {
  nodeKey?: string
  nodeName?: string
  status?: string
  statusText?: string
  message?: string
}

export interface TraceTradeOrder {
  id?: number
  orderNo?: string
  wealthAccountId?: number
  productId?: number
  orderType?: string
  sourceType?: string
  status?: string
  businessKey?: string
  submittedAt?: string
  createdAt?: string
}

export interface TraceDeliveryOrder {
  id?: number
  deliveryNo?: string
  orderId?: number
  orderItemId?: number
  wealthAccountId?: number
  fundId?: number
  direction?: string
  confirmedAmount?: number
  confirmedShare?: number
  result?: string
  confirmedAt?: string
  errorCode?: string
  errorReason?: string
}

export interface PositionChangeLog {
  id?: number
  wealthAccountId?: number
  fundId?: number
  tradeOrderId?: number
  deliveryOrderId?: number
  businessKey?: string
  sourceType?: string
  sourceId?: number
  changeType?: string
  beforeQuantity?: number
  changeQuantity?: number
  afterQuantity?: number
  unitNav?: number
  changeAmount?: number
  isReversal?: boolean
  reversalOfLogId?: number
  remark?: string
  createdAt?: string
}

export interface TraceTransactionFlow {
  beforeAmount?: number
  afterAmount?: number
  id?: number
  accountId?: number
  tradeOrderId?: number
  deliveryOrderId?: number
  businessKey?: string
  flowNo?: string
  flowType?: string
  amount?: number
  status?: string
  flowTime?: string
}

export interface TraceFeeDetail {
  id?: number
  feeNo?: string
  accountId?: number
  tradeOrderId?: number
  deliveryOrderId?: number
  transactionFlowId?: number
  businessKey?: string
  feeType?: string
  feeAmount?: number
  status?: string
  feeDate?: string
}

export interface TraceErrorRecord {
  id?: number
  errorNo?: string
  settlementId?: number
  orderId?: number
  errorType?: string
  errorReason?: string
  failedAmount?: number
  failedShare?: number
  handleStatus?: string
  handleMethod?: string
  replacementFundId?: number
  retryOrderId?: number
  createTime?: string
  updateTime?: string
}

export interface WealthAccountAssetTrace {
  id?: number
  accountId?: number
  assetDate?: string
  totalAsset?: number
  availableAmount?: number
  frozenAmount?: number
  marketValue?: number
}

export interface LedgerTrace {
  accountNo?: string
  tradeOrder?: TraceTradeOrder
  deliveryOrder?: TraceDeliveryOrder
  deliveries?: TraceDeliveryOrder[]
  positionChanges?: PositionChangeLog[]
  transactionFlows?: TraceTransactionFlow[]
  fees?: TraceFeeDetail[]
  assetSnapshots?: WealthAccountAssetTrace[]
  errorRecords?: TraceErrorRecord[]
  retryOrders?: TraceTradeOrder[]
  retrySummaries?: import('@/views/operation/trade/retry').RetrySummary[]
  chainNodes?: ChainNode[]
  consistencyMessages?: string[]
}

export interface PositionChangeLogQuery extends PageQuery {
  wealthAccountIdText?: string
  fundIdText?: string
  tradeOrderIdText?: string
  deliveryOrderIdText?: string
  wealthAccountId?: number
  fundId?: number
  sourceType?: string
  tradeOrderId?: number
  deliveryOrderId?: number
  createdFrom?: string
  createdTo?: string
  includeTestData?: boolean
}

export interface TraceCoverage extends Pick<ReconciliationSummary, 'newTraceCompleteCount' | 'newTraceTotalCount' |
  'newTraceCompleteRate' | 'historicalMissingFlowCount' | 'historicalMissingFeeCount'> {
  accountNo: string
  pageNo: number
  pageSize: number
  records: Array<TraceTransactionFlow & {
    orderNo?: string
    deliveryNo?: string
    sourceType?: string
    idempotencyKey?: string
    missing: string
  }>
}
