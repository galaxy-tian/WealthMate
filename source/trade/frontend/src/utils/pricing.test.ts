import { describe, expect, it } from 'vitest'
import { calculateCash, chooseResult, reportFor, type SettlementDraft } from './settlement'
function draft(direction: string): SettlementDraft {
  return {source:{orderId:1,deliveryId:2,orderItemId:3,direction,tradeDate:'2026-12-14',publishedNav:1.027,latestNav:1.042,applyAmount:100,applyShare:100},result:'',reason:'',amount:'',share:''}
}
describe('按交易日净值确认',()=>{
  it('金额买入按成交净值反算六位份额',()=>{
    const row=draft('BUY');chooseResult(row,'SUCCESS')
    expect(reportFor([row]).items[0]).toMatchObject({confirmedShare:'97.370983',executionNav:1.027})
    row.share='100';expect(()=>reportFor([row])).toThrow('交易日净值不符')
  })
  it('按份额卖出允许成交金额超过估算金额',()=>{
    const row=draft('SELL');chooseResult(row,'SUCCESS');expect(row.amount).toBe('102.7')
    chooseResult(row,'PARTIAL_SUCCESS');row.share='99';row.amount=calculateCash(row);row.reason='限额'
    expect(reportFor([row]).items[0].confirmedAmount).toBe('101.67')
  })
  it('缺价不使用近期净值',()=>{
    const row=draft('BUY');row.source.publishedNav=undefined;chooseResult(row,'SUCCESS')
    expect(()=>reportFor([row])).toThrow('未公布')
  })
})
