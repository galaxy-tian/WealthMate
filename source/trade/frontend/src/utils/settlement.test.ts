import { describe, expect, it } from 'vitest'
import { calculateUnits, chooseResult, drafts, reportFor } from './settlement'

function entries() {
  const deliveries = [1, 2].map(id => ({deliveryId: id, orderItemId:id+3, wealthAccountId:8, orderId:7,
    result:'PENDING', applyAmount:1000, applyShare:500}))
  return drafts({orderId:7, wealthAccountId:8, status:'SUBMITTED', items:[{},{}], deliveries}, deliveries[0])
}

describe('逐笔交割', () => {
  it('要求完整逐笔结果，成功和失败汇总为部分确认', () => {
    const rows=entries()
    chooseResult(rows[0], 'SUCCESS')
    expect(()=>reportFor(rows)).toThrow('第 2 笔')
    chooseResult(rows[1], 'FAILED')
    expect(()=>reportFor(rows)).toThrow('未成交原因')
    rows[1].reason=' 暂停申购 '
    const report=reportFor(rows)
    expect(report.result).toBe('PARTIAL_SUCCESS')
    expect(report.items[1]).toMatchObject({confirmedAmount:'0',confirmedShare:'0',errorReason:'暂停申购'})
  })
  it('部分成功的金额、份额不能达到申请上限', () => {
    const [row]=entries()
    chooseResult(row,'PARTIAL_SUCCESS'); row.reason='限额';row.amount='600';row.share=calculateUnits(row)
    expect(reportFor([row]).items[0].confirmedShare).toBe('300')
    for (const amount of ['0','-1','0.0000001','1000','1001','1e1']) expect(()=>reportFor([{...row,amount}])).toThrow()
    expect(()=>reportFor([{...row,share:'500'}])).toThrow()
  })
  it('未指定份额按净值精确折算，份额保留六位', () => {
    const [row]=entries();row.source.applyShare=undefined;row.source.referenceNav=3
    chooseResult(row,'SUCCESS');expect(row.share).toBe('333.333333')
    row.amount='0.000002';expect(calculateUnits(row)).toBe('0.000001')
    row.amount='0.000001';row.source.referenceNav=2;expect(calculateUnits(row)).toBe('0.000001')
  })
  it('非待确认或仅有部分明细不能进入确认', () => {
    const [row]=entries()
    expect(()=>drafts({orderId:7,status:'CONFIRMED'},row.source)).toThrow()
    expect(()=>drafts({orderId:7,status:'SUBMITTED',items:[{},{}],deliveries:[row.source]},row.source)).toThrow()
  })
})
