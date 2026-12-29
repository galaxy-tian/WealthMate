import { describe, expect, it } from 'vitest'
import { instruction, readReport, receiptFees, splitPreview, type ChannelDetail } from './tradeChannel'
const row={orderNo:'TO1',accountNo:'WA1',tradeDate:'2026-12-14'}
const data={...row,receiptNo:'CH1',items:[{deliveryNo:'D1',fundCode:'000001'}]}
describe('渠道文件核对',()=>{
  it('保留带前导零的基金代码',()=>{expect(readReport('\uFEFF'+JSON.stringify(data),row).items[0].fundCode).toBe('000001')})
  it('拒绝错单、错账号和日期冲突',()=>{
    for(const key of Object.keys(row)) expect(()=>readReport(JSON.stringify({...data,[key]:'X'}),row)).toThrow(/不匹配/)
  })
  it('无法解析或缺少明细时不可预览',()=>{
    for(const text of ['{','null',JSON.stringify({...data,items:[]})]) expect(()=>readReport(text,row)).toThrow()
  })
  it('预览费用不会跟随回报提交', () => {
    const report = {...data, items:[{...data.items[0],direction:'SELL',result:'SUCCESS'}]}
    const quote = splitPreview({...report,estimatedFees:{D1:0.15}})
    expect(quote.report).toEqual(report)
    expect(quote.estimatedFees.D1).toBe(0.15)
  })
  it('按交割单号对应实扣费用，区分零费用与无分摊', () => {
    const detail = {state:'POSTED',receiptNo:'CH2',settlement:{lines:[
      {deliveryNo:'D2',fee:0.20},{deliveryNo:'D1',fee:0.15},{deliveryNo:'D3',fee:0},{deliveryNo:'D4',fee:null}
    ]}} as unknown as ChannelDetail
    expect(receiptFees(detail,'CH2')).toEqual({D1:0.15,D2:0.20,D3:0,D4:null})
    expect(receiptFees(detail,'CH1')).toBeUndefined()
    for (const state of ['WAIT_NAV','REVIEW','RECEIVED','MANUAL'] as const) {
      expect(receiptFees({...detail,state},'CH2')).toBeUndefined()
    }
  })
  it('指令排除客户资料、内部 ID 和回报记录',()=>{
    const input={...data,orderId:11,events:[{actor:'person'}],items:[{...data.items[0],id:22}]} as unknown as ChannelDetail
    const result=JSON.stringify(instruction(input));expect(result).not.toMatch(/orderId|actor|receiptNo|"id"/)
  })
})
