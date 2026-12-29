import { describe, expect, it } from 'vitest'
import type { PurchasePosting } from '@/api/accountRebalance'
import { purchaseGroups, subscriptionFees } from './purchaseFees'

const debit = { feeType: 'SUBSCRIPTION_FEE', feeAmount: 1, status: 'DEBITED' }
const refund = { feeType: 'SUBSCRIPTION_REFUND', feeAmount: -0.4, status: 'REFUNDED' }
const origin: PurchasePosting = { orderId: 1, originId: 1, orderNo: 'TO1', status: 'PARTIAL_CONFIRMED',
  requested: 1000, reserved: 1000, filled: 600, released: 400, charged: 1, refunded: 0.4, pending: false, feeMismatch: false }
const retry = { ...origin, orderId: 2, orderNo: 'ER2', requested: 400, reserved: 400, filled: null,
  charged: 0, refunded: 0, released: 0, status: 'SUBMITTED', pending: true }

describe('申购凭证', () => {
  it('保留原扣收和负数退费，按凭证状态汇总', () => {
    expect(subscriptionFees([debit, refund, { ...debit, status: 'RECORDED_ONLY' }, { ...refund, status: 'PENDING' },
      { ...debit, feeType: 'REDEMPTION_FEE' }])).toEqual({ charged: 1, refunded: 0.4, net: 0.6, status: '部分已退还' })
    expect(subscriptionFees([debit, refund, { ...refund, feeAmount: -0.6 }])?.status).toBe('全部已退还')
    expect(subscriptionFees([refund])?.net).toBeNull()
    expect(subscriptionFees([{ ...debit, status: 'RECORDED_ONLY' }])).toBeNull()
  })
  it('在途补单不提前计入费用和成交，不混入同账户另一笔申购', () => {
    const groups = purchaseGroups([origin, retry, { ...origin, orderId: 3, originId: 3, orderNo: 'TO3' }])
    expect(groups).toHaveLength(2)
    expect(groups[0]).toMatchObject({ originalNet: 0.6, filled: 600, net: 0.6, retries: [retry] })
    expect(groups[1].retries).toHaveLength(0)
  })
  it('分次补成只累计已入账的补收费，不覆盖原单', () => {
    const first = { ...retry, pending: false, status: 'PARTIAL_CONFIRMED', filled: 150, released: 250, charged: 0.15 }
    const last = { ...retry, orderId: 3, pending: false, status: 'CONFIRMED', requested: 250, reserved: 250, filled: 250, charged: 0.25 }
    expect(purchaseGroups([origin, first, last])[0]).toMatchObject({ originalNet: 0.6, net: 1, filled: 1000, principalMismatch: false })
  })
  it('凭证不完整时不推算已退金额', () => {
    const [group] = purchaseGroups([{ ...origin, released: 0, refunded: 0, feeMismatch: true }])
    expect(group).toMatchObject({ principalMismatch: true, net: null, originalNet: null, origin: { released: 0, refunded: 0 } })
  })
})
