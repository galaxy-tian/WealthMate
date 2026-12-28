// Isolated 5186 fixtures created by check.mjs. Never points to normal data.
import {api,assert} from './v4-api.mjs'
const c=(p,b,e)=>api('client','/api/client/'+p,b,b?'POST':'GET',e)
const customer=(await c('profile/summary')).customerId
const accounts=(await api('client','/api/wealth-accounts?customerId='+customer+'&pageSize=100&pageNo=1')).records
const sample=accounts.filter(a=>a.productName?.startsWith('富伴 · 均衡优选')).sort((a,b)=>b.productId-a.productId)[0]
assert(sample,'先运行 node check.mjs')
const productId=sample.productId,accountId=sample.wealthAccountId
const rule='/api/operation/products/'+productId+'/rules'
const old=await api('trader',rule)
assert.ok(old.active)
const quote=await c('purchases/preview',{productId,accountId,amount:1000})
const rev=old.versions[0]?.revision??0
const rate=Number(old.active.buyFeeRate)===0.002?0.003:0.002
const draft=await api('trader',rule+'/draft',{revision:rev,rule:{...old.active,buyFeeRate:rate,feeRule:'实训费率调整'}})
assert.equal(draft.versions[0].status,'DRAFT')
const submit={revision:rev+1}
await api('trader',rule+'/submit',submit)
await api('trader',rule+'/publish',submit,'POST',403)
assert.equal(Number((await api('admin',rule)).active.buyFeeRate),Number(old.active.buyFeeRate))
assert.equal(Number((await api('admin',rule+'/publish',submit)).active.buyFeeRate),rate)
console.log('S4 PASS: draft, submit, separate reviewer, published fee version')
const req={productId,accountId,amount:1000,clientRequestId:'cancel-'+Date.now()}
await c('purchases',{...req,ruleRevision:quote.ruleRevision},409)
const current=await c('purchases/preview',req)
assert.equal(current.feeRate,rate)
assert.equal(current.ruleRevision,rev+1)
const newOrder=await c('purchases',{...req,ruleRevision:current.ruleRevision})
assert.equal((await c('purchases',req)).orderId,newOrder.orderId)
await c('orders/'+newOrder.orderId+'/cancel',{})
await c('orders/'+newOrder.orderId+'/cancel',{})
assert.equal((await api('trader','/api/trade-orders/'+newOrder.orderId)).status,'CANCELLED')
const after=(await api('client','/api/wealth-accounts?customerId='+customer+'&pageSize=100&pageNo=1')).records.find(x=>x.wealthAccountId===accountId)
assert.equal(after.availableCash,sample.availableCash)
console.log('S5 PASS: stale quote blocked, duplicate order, cancellation, refund',newOrder.orderId)
const prevPos=(await c('positions?pageNo=1&pageSize=100')).records.find(a=>a.productId===productId)
const r={positionId:accountId,shares:100}
const pre=await c('redemptions/preview',r)
assert(pre.allowSubmit,JSON.stringify(pre.blockingReasons))
const redeem=await c('redemptions',{...r,ruleRevision:pre.ruleRevision,clientRequestId:'exit-'+Date.now()})
const outcome=await api('trader','/api/trade-orders/'+redeem.orderId)
const actualConfirmDate=outcome.schedule?.confirmDate || '2026-12-21'
await api('trader','/api/trades/settlements/confirm',{orderId:redeem.orderId,result:'SUCCESS',actualConfirmDate})
const posted=await c('orders/'+redeem.orderId)
assert.equal(posted.tradeOrder.status,'CONFIRMED')
assert.equal(posted.deliveries.length,5)
const pos=(await c('positions?pageNo=1&pageSize=100')).records.find(a=>a.productId===productId)
assert.equal(pos.holdingShare,prevPos.holdingShare-100)
assert.equal(pos.marketValue,prevPos.marketValue-Number(pre.amount))
console.log('S5 PASS: redemption settled',redeem.orderId,pos.holdingShare,pos.marketValue)
const competing=await c('purchases',{...req,clientRequestId:'race-'+Date.now(),ruleRevision:current.ruleRevision})
const detail=await api('trader','/api/trade-orders/'+competing.orderId)
const results=await Promise.allSettled([
 c('orders/'+competing.orderId+'/cancel',{}),
 api('trader','/api/trades/settlements/confirm',{orderId:competing.orderId,result:'SUCCESS',actualConfirmDate:detail.schedule.confirmDate})
])
assert.equal(results.filter(x=>x.status==='fulfilled').length,1,JSON.stringify(results))
const terminal=await c('orders/'+competing.orderId)
const status=terminal.tradeOrder.status
assert.ok(['CONFIRMED','CANCELLED'].includes(status))
assert.equal(terminal.deliveries.filter(x=>x.status==='SUCCESS').length,status==='CONFIRMED'?5:0)
const finalPos=(await c('positions?pageNo=1&pageSize=100')).records.find(a=>a.productId===productId)
assert.equal(finalPos.holdingShare,pos.holdingShare+(status==='CONFIRMED'?1000:0))
console.log('S5 PASS: cancellation/settlement race',competing.orderId,status,finalPos.holdingShare)
