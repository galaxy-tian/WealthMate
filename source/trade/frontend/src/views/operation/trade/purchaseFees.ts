import type { FeeDetail } from '@/types/trade'
import type { PurchasePosting } from '@/api/accountRebalance'

// The ledger stores up to six decimals. Round for display only after summing vouchers.
const units = (value: number) => Math.round(value * 1_000_000)
const amount = (value: number) => value / 1_000_000

export function subscriptionFees(fees: FeeDetail[] = []) {
  let debit = 0, refund = 0
  for (const fee of fees) {
    const value = Number(fee.feeAmount)
    if (!Number.isFinite(value)) continue
    if (fee.feeType === 'SUBSCRIPTION_FEE' && ['CHARGED', 'DEBITED'].includes(fee.status || '') && value > 0)
      debit += units(value)
    if (fee.feeType === 'SUBSCRIPTION_REFUND' && fee.status === 'REFUNDED' && value < 0)
      refund += units(-value)
  }
  if (!debit && !refund) return null
  const status = refund > debit ? '凭证待核对' : refund === debit ? '全部已退还' : refund ? '部分已退还' : '已扣收'
  return { charged: amount(debit), refunded: amount(refund), net: refund > debit ? null : amount(debit - refund), status }
}

export function purchaseGroups(rows: PurchasePosting[]) {
  return rows.filter(r => r.originId === r.orderId).map(origin => {
    const orders = rows.filter(r => r.originId === origin.orderId)
    const retries = orders.filter(r => r.orderId !== origin.orderId)
    const filled = orders.reduce((sum, r) => sum + units(r.filled ?? 0), 0)
    const paid = orders.reduce((sum, r) => sum + units(r.charged) - units(r.refunded), 0)
    const principalMismatch = orders.some(r => ['PARTIAL_CONFIRMED','CONFIRMED','FAILED','CANCELLED'].includes(r.status)
      && (units(r.reserved) !== units(r.requested) || units(r.released) + units(r.filled ?? 0) !== units(r.requested)))
    return { origin, retries, principalMismatch, filled: amount(filled),
      originalNet: origin.feeMismatch ? null : amount(units(origin.charged) - units(origin.refunded)),
      net: orders.some(r => r.feeMismatch) ? null : amount(paid) }
  })
}
