// Isolated V4 gateway. Existing signals must survive new NAVs, and reject corrected inputs.
import {api,assert} from './v4-api.mjs'
const tr=(...args)=>api('trader',...args), q=(...args)=>api('research',...args), admin=(...args)=>api('admin',...args)
const market=await q('/fund-api/market')
const signals=(await q('/quant-api/handoff?mine=1')).signals
const entry=signals.find(x=>x.packet.body.basket.name.startsWith('配权审计 ')&&!x.strategyId)
assert(entry)
const {body,digest}=entry.packet
assert.match(body.signal.navFingerprint,/^[0-9a-f]{64}$/)
assert(body.signal.end<market.latestDate)
const op='/api/operation/handoff/'+digest
const id=await tr(op+'/draft',{})
const day=market.dates.findIndex(d=>d>body.signal.start&&d<body.signal.end)
assert(day>=0)
const f=market.funds.find(x=>x.code===body.basket.items[0].code)
const upload=nav=>admin('/api/research-activity/import',{kind:'NAV',source:'隔离验收 · 交接修订',rows:[[f.code,market.dates[day],nav.toFixed(8),Number(f.r[day]).toFixed(6)]]})
try{
 await upload(Number(f.navs[day])+.002)
 const failed=await tr(op+'/backtest',{},'POST',400)
 assert.match(failed.message,/已修订/)
 const old=(await q('/api/research-activity/tracking?signal='+digest))[0]
 assert.equal(old.status,'STRATEGY_CREATED')
 assert.equal(old.strategy.id,id)
}finally{await upload(Number(f.navs[day]))}
const backtest=await tr(op+'/backtest',{})
const result=(await q('/api/research-activity/tracking?signal='+digest))[0]
assert.equal(result.backtest.id,backtest)
assert.equal(result.backtest.startDate,body.signal.start)
assert.equal(result.backtest.endDate,body.signal.end)
const form={source:result.source,factor:body.signal.factor.code,direction:body.signal.direction,date:body.signal.asOf}
const current=await q('/quant-api/handoff/preview',form)
assert.notEqual(current.digest,digest)
assert(current.body.signal.end>body.signal.end)
console.log('Replay PASS | original interval, price correction, rollback, new digest',digest.slice(0,10))
// Use an approved product from the isolated integration test, with purchase disabled before approval.
const list=await tr('/api/portfolio-products?pageNo=1&pageSize=100')
const locked=list.records.find(x=>x.productCode.startsWith('VA')&&x.status==='APPROVED')
assert(locked)
await admin('/api/portfolio-products/'+locked.productId+'/list',{})
const client=p=>api('client','/api/client/'+p)
const detail=await client('products/'+locked.productId)
assert.equal(detail.formMetadata.supportBuy,false)
assert.equal(detail.rule.status,'ACTIVE')
assert((await client('recommendations')).records.every(x=>x.productId!==locked.productId))
console.log('Client PASS | closed product detail, rule and recommendation',locked.productId)
