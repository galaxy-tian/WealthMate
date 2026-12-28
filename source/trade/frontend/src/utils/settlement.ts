import type { DeliveryOrder, SettlementReport, SettlementResult, TradeOrderDetail } from '@/types/trade'

export interface SettlementDraft {
  source: DeliveryOrder
  result: SettlementResult | ''
  amount: string
  share: string
  reason: string
}

// Six-decimal fixed point, including half-up rounding of proportional units.
const scale = 1000000n
function micros(value: string) {
  if (!/^\d{1,14}(\.\d{1,6})?$/.test(value)) return -1n
  const [whole, part = ''] = value.split('.')
  return BigInt(whole) * scale + BigInt(part.padEnd(6, '0'))
}
function decimal(value: bigint) {
  return `${value / scale}.${(value % scale).toString().padStart(6, '0')}`.replace(/\.?0+$/, '')
}
function input(value?: number) {
  return value == null ? '' : value.toFixed(6).replace(/\.?0+$/, '')
}
export const byShares = (source: DeliveryOrder) => Boolean(source.tradeDate && source.applyShare && ['SELL','REDEEM'].includes(source.direction || ''))
function navScale(source: DeliveryOrder) {
  return BigInt((source.publishedNav || 0).toFixed(8).replace('.', ''))
}
export function calculateCash(row: SettlementDraft) {
  const n = micros(row.share), nav = navScale(row.source)
  if (n <= 0n || nav <= 0n) return ''
  return decimal(((n * nav + 500000000000n) / 1000000000000n) * 10000n)
}
export function calculateUnits(row: SettlementDraft) {
  const amount = micros(row.amount)
  if (row.source.tradeDate) {
    const nav = navScale(row.source)
    return amount > 0n && nav > 0n ? decimal((amount * 100000000n + nav / 2n) / nav) : ''
  }
  const { applyAmount, applyShare, referenceNav } = row.source
  const limit = micros(input(applyAmount))
  const units = micros(input(applyShare))
  const denominator = units > 0n ? limit : micros(input(referenceNav))
  if (amount <= 0n || denominator <= 0n) return ''
  return decimal((amount * (units > 0n ? units : scale) + denominator / 2n) / denominator)
}
export function chooseResult(row: SettlementDraft, result: SettlementResult) {
  row.result = result
  row.amount = result === 'SUCCESS' ? input(row.source.applyAmount) : result === 'FAILED' ? '0' : ''
  row.share = result === 'FAILED' ? '0' : calculateUnits(row)
  if (result === 'SUCCESS' && byShares(row.source)) {
    row.share = input(row.source.applyShare)
    row.amount = calculateCash(row)
  }
  if (result === 'SUCCESS') row.reason = ''
}
export function drafts(order: TradeOrderDetail, selected: DeliveryOrder): SettlementDraft[] {
  const rows = order.deliveries || []
  if (order.status !== 'SUBMITTED' || !rows.length || rows.length !== order.items?.length
    || !rows.some(d => d.deliveryId === selected.deliveryId)
    || rows.some(d => d.orderId !== order.orderId || d.wealthAccountId !== order.wealthAccountId || d.result !== 'PENDING')) {
    throw new Error('交易单已变更或明细不完整，请刷新列表后核对。')
  }
  return rows.map(source => ({ source, result: '', amount: '', share: '', reason: '' }))
}
export function reportFor(rows: SettlementDraft[]): SettlementReport {
  const orderId = rows[0]?.source.orderId
  if (!orderId) throw new Error('未找到待确认交易单')
  const items = rows.map(({source, result, amount, share, reason}, i) => {
    const {orderItemId, deliveryId} = source
    const label = `第 ${i + 1} 笔：`
    if (!deliveryId || !orderItemId || source.orderId !== orderId) throw new Error(label + '请核对交割单号')
    if (!result) throw new Error(label + '请选择交割结果')
    if (result !== 'SUCCESS' && !reason.trim()) throw new Error(label + '请填写未成交原因')
    if (result !== 'FAILED') {
      if (source.tradeDate && !source.publishedNav) throw new Error(label + '交易日净值未公布，请等待净值更新')
      const cash = micros(amount), units = micros(share)
      const max = micros(input(source.applyAmount)), cap = micros(input(source.applyShare))
      if (cash <= 0n || units <= 0n) throw new Error(label + '确认金额和份额必须大于零，最多六位小数')
      if (source.tradeDate) {
        const sale = byShares(source)
        const fixed = sale ? units : cash, limit = sale ? cap : max
        if (result === 'SUCCESS' ? fixed !== limit : fixed >= limit) throw new Error(label + '请核对原申请上限')
        if (sale ? micros(calculateCash(rows[i])) !== cash : micros(calculateUnits(rows[i])) !== units)
          throw new Error(label + '回报与交易日净值不符')
      } else if (result === 'PARTIAL_SUCCESS' && (cash >= max || (cap > 0n && units >= cap)))
        throw new Error(label + '部分成功的金额和份额必须低于对应申请上限')
      if (!source.tradeDate && result === 'SUCCESS' && (cash !== max || (cap > 0n && units !== cap)))
        throw new Error(label + '请核对全额申请金额和份额')
    }
    return {deliveryId, orderItemId, result, ...(source.tradeDate && result !== 'FAILED' ? {tradeDate:source.tradeDate,executionNav:source.publishedNav} : {}), confirmedAmount: amount, confirmedShare: share, errorReason: reason.trim() || undefined}
  })
  const result = items.every(i => i.result === 'SUCCESS') ? 'SUCCESS'
    : items.every(i => i.result === 'FAILED') ? 'FAILED' : 'PARTIAL_SUCCESS'
  return { orderId, result, items }
}
