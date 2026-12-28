import type { TradeSchedule } from '@/types/trade'

export const states = {
  PENDING: '待回报', RECEIVED: '已接收', WAIT_NAV: '待净值', WAIT_DATE: '待交易日', REVIEW: '待核对',
  POSTED: '已处理', MANUAL: '已人工处理', CANCELLED: '已撤销',
}
export type ChannelState = keyof typeof states
export interface ChannelOrder extends TradeSchedule {
  orderId: number; orderNo: string; accountNo: string; productId: number; productName: string; submittedAt: string
  availableCash: number; totalAsset: number; actualFee?: number | null
  state: ChannelState; orderStatus: string; receiptNo?: string; receivedAt?: string; postedAt?: string; message?: string; attempts: number
}
export interface ChannelLeg {
  deliveryNo: string; fundCode: string; direction: string; result: string; confirmedAmount?: number; confirmedShare?: number; nav?: number; reason?: string
}
export interface ChannelReport {
  orderNo: string; accountNo: string; tradeDate: string; actualConfirmDate?: string | null; receiptNo: string; items: ChannelLeg[]
}
export type ChannelFees = Record<string, number | null>
export interface ChannelPreview extends ChannelReport { estimatedFees: ChannelFees }
export interface SettlementLine {
  deliveryNo: string; direction: string; amount: number; shares: number; fee?: number | null
}
export interface ChannelDetail extends ChannelOrder {
  funding?: import('@/types/funding').FundingSummary | null
  settlement?: {
    lines: SettlementLine[]; saleAmount?: number | null; netProceeds?: number | null
    exceptions: {errorNo: string; fundCode: string; direction: string; failedAmount: number; failedShare?: number; status: string}[]
  }
  navGaps?: {fundCode: string; latestDate?: string | null}[]
  events: {eventTime: string; receiptNo: string; detail: string; actor: string}[]
  reports: ChannelReport[]
  items: {deliveryNo: string; fundCode: string; direction: string; amount: number; shares?: number}[]
}
// Only the posted version owns the ledger entries, never an earlier conflicting report.
export function receiptFees(detail: ChannelDetail, receiptNo: string): ChannelFees | undefined {
  if (detail.state !== 'POSTED' || detail.receiptNo !== receiptNo || !detail.settlement) return
  return Object.fromEntries(detail.settlement.lines.map(item => [item.deliveryNo, item.fee ?? null]))
}
export function splitPreview({ estimatedFees, ...report }: ChannelPreview) {
  return { report, estimatedFees }
}
export function instruction(row: ChannelDetail) {
  return {orderNo: row.orderNo, accountNo: row.accountNo, tradeDate: row.tradeDate, submittedAt: row.submittedAt,
    items: row.items.map(({deliveryNo, fundCode, direction, amount, shares}) => ({deliveryNo, fundCode, direction, amount, shares}))}
}
export function readReport(text: string, row: Pick<ChannelOrder, 'orderNo'|'accountNo'|'tradeDate'>): ChannelReport {
  let report: ChannelReport
  try { report = JSON.parse(text.replace(/^\uFEFF/, '')) } catch { throw new Error('无法解析回报，请选择 UTF-8 编码的 JSON 文件。') }
  if (!report || !Array.isArray(report.items) || !report.items.length || typeof report.receiptNo !== 'string') throw new Error('回报缺少编号或交割明细。')
  if (report.orderNo !== row.orderNo || report.accountNo !== row.accountNo || report.tradeDate !== row.tradeDate) {
    throw new Error('交易单号、账户或交易日不匹配，请重新选择文件。')
  }
  return report
}
