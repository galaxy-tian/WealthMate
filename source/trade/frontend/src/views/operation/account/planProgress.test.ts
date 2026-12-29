import { describe, expect, it } from 'vitest'
import { planProgress, tradeStatusText } from './planProgress'

describe('单户调仓进度', () => {
  const plan = { status: 'ANALYZED', approvalTaskId: 7 }
  it('审批、确认和制单分别显示', () => {
    expect(planProgress({ ...plan, approvalStatus: 'UNDER_REVIEW' })).toBe('待独立审批')
    const approved = { ...plan, approvalStatus: 'APPROVED' }
    expect(planProgress(approved)).toBe('审批通过，待确认')
    expect(planProgress({ ...approved, status: 'CONFIRMED' })).toBe('已确认，待制单')
    expect(planProgress({ ...approved, tradeOrderId: 8, tradeOrderStatus: 'CREATED' })).toBe('交易单待下单')
  })
  it('审批驳回和原单驳回不会混淆', () => {
    const rejected = { ...plan, status: 'REJECTED', approvalStatus: 'REJECTED' }
    expect(planProgress(rejected)).toBe('审批已驳回')
    expect(planProgress({ ...rejected, tradeOrderId: 8, tradeOrderStatus: 'REJECTED' })).toBe('交易单已驳回')
  })
  it('补单解决后保留原单部分确认事实', () => {
    expect(planProgress({status:'COMPLETED',tradeOrderId:8,tradeOrderStatus:'PARTIAL_CONFIRMED'})).toBe('已完成（原单部分确认）')
  })
  it('取消方案、取消审批和取消原单分别显示', () => {
    expect(planProgress({ ...plan, approvalStatus: 'CANCELLED' })).toBe('审批已取消')
    const cancelled = { ...plan, status: 'CANCELLED', approvalStatus: 'CANCELLED' }
    expect(planProgress(cancelled)).toBe('方案已取消')
    expect(planProgress({ ...cancelled, tradeOrderId: 8, tradeOrderStatus: 'CANCELLED' })).toBe('交易单已取消')
  })
  it('关联编号存在但状态缺失时不虚构待下单状态', () => {
    expect(planProgress({ ...plan, tradeOrderId: 8 })).toBe('交易单待核对')
    expect(tradeStatusText('UNKNOWN')).toBe('待核对')
  })
})
