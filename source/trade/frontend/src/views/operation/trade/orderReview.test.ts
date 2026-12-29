import { describe, expect, it } from 'vitest'
import { progress, reviewable, summary, typeName, stateName, directionName } from './orderReview'

describe('交易员复核', () => {
  it('区分指令类型和交易方向', () => {
    expect(['BUY','REDEEM','REBALANCE','ACCOUNT_REBALANCE','ERROR_RETRY','AUTO_INVEST'].map(typeName)).toEqual(['申购','赎回','组合调仓','账户调仓','差错补单','定投'])
    expect(directionName('MIXED')).toBe('买入 / 卖出')
    expect(stateName('CREATED')).toBe('待下单')
  })
  it('不为审批中、已提交或客户委托提供下单', () => {
    const row = { orderId:1, orderType:'REBALANCE', status:'CREATED' }
    expect(reviewable(row)).toBe(true)
    for (const status of ['PENDING_APPROVAL','SUBMITTED','REJECTED','CANCELLED','CONFIRMED']) expect(reviewable({...row,status})).toBe(false)
    expect(reviewable({...row,orderType:'BUY'})).toBe(false)
  })
  it('买入卖出分别合计', () => {
    const text=summary({orderId:1,items:[{direction:'BUY',amount:600},{direction:'SELL',amount:400}]})
    expect(text).toContain('2 条明细。买入 600.00 元，卖出 400.00 元')
  })
  it('补单不增加入选户数', () => {
    expect(progress([{orderId:1,wealthAccountId:7,openErrorCount:1},{orderId:2,wealthAccountId:8},
      {orderId:3,wealthAccountId:7,orderType:'ERROR_RETRY',status:'SUBMITTED',pendingCount:1}])).toEqual({accounts:2,open:1,retry:1,pending:1})
  })
})
