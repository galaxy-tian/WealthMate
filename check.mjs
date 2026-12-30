// Only targets node start.mjs --test; never target the normal V4 database. Writes one research record and lists one simulated product.
import assert from 'node:assert/strict'
let tokens={}
async function call(u,path,b){
 const r=await fetch('http://127.0.0.1:5186'+path,{method:b?'POST':'GET',headers:{Authorization:tokens[u]?'Bearer '+tokens[u]:'','Content-Type':'application/json'},body:b?JSON.stringify(b):undefined})
 const res=await r.json()
 if(!res.success)throw Error(path+' '+JSON.stringify(res).slice(0,220))
 console.log(u,path,'OK')
 return res.data
}
for (const u of ['research','trader','admin','client'])tokens[u]=(await call(u,'/api/auth/login',{username:u,password:'FundDemo@2026'})).token
const q=(p,b)=>call('research','/quant-api/'+p,b),base='/api/operation/handoff'
const name='富伴 · 均衡优选 '+(process.argv[2]||String(Date.now()).slice(-7))
const basket={name,items:['000001','000008','000015','000032','110020'].map(code=>({code,ppm:200000}))}
const funds=(await call('research','/fund-api/market')).funds
const ids=basket.items.map(({code})=>funds.find(f=>f.code===code).id)
const key='course_'+Date.now()
const saved=await (await fetch('http://127.0.0.1:5186/api/me/simulations/'+key,{method:'PUT',headers:{Authorization:'Bearer '+tokens.research,'Content-Type':'application/json'},body:JSON.stringify({revision:0,name,ids,weights:ids.map(()=>20),reasons:Object.fromEntries(ids.map((id,i)=>[id,{role:['主动权益','中盘指数','纯债配置','信用债配置','大盘指数'][i],why:['控制主动管理风险，定期复核管理团队。','分散大盘风格暴露。','缓冲权益资产波动。','观察信用债与纯债的收益差异。','保留大盘基准敞口。'][i]}]))})})).json()
assert.ok(saved.success)
const source=(await q('publish',{ackWarnings:true,key,revision:saved.data.revision,requestId:key})).digest
const copy=(await q('handoff?mine=1')).research.find(x=>x.packet.digest===source).packet.body.basket
assert.equal(copy.source.portfolioId,saved.data.portfolioId)
assert.deepEqual(copy.items,basket.items)
const form={source,factor:'BALANCED',direction:'HIGH',date:''}
const preview=(await q('handoff/preview',form)).digest
const signal=await q('handoff/submit',{...form,preview})
assert.deepEqual((await call('trader',base)).signals.find(s=>s.packet.digest===preview).packet,signal)
for(const step of ['draft','backtest','product'])console.log(step,await call('trader',base+'/'+preview+'/'+step,{name}))
const progress=async()=> (await q('handoff')).signals.find(r=>r.packet.digest===preview)
const {productId,productStatus}=await progress()
console.log(productId,productStatus)
if(productStatus!=='LISTED'){
 const rows=await call('admin','/api/product-approvals?productId='+productId)
 
 if(rows[0].status!=='APPROVED')await call('admin','/api/product-approvals/decision',{approvalId:rows[0].approvalId,decision:'APPROVED',opinion:'已核验成分、权重和回测区间'})
 await call('admin','/api/portfolio-products/'+productId+'/list',{})
}
assert.equal((await progress()).productStatus,'LISTED')
const outcome=(await call('research','/api/research-activity/tracking?source='+source+'&signal='+preview))[0]
assert.equal(outcome.status,'LISTED')
assert.equal(outcome.product.id,productId)
assert.equal(outcome.steps.length,7)
assert.ok(outcome.steps.every(step=>step.status==='DONE'&&step.at&&step.actor))
assert.equal(outcome.steps[5].opinion,'已核验成分、权重和回测区间')
assert.deepEqual(outcome.funds.map(f=>f.adjustedPpm),signal.body.signal.grades.map(g=>g.ppm))
assert.equal(outcome.backtest.totalReturn,(await progress()).profit)
const product=await call('client','/api/client/products/'+productId)
assert.equal(product.productName,name)
console.log(product.riskLevel,product.holdings?.map(x=>[x.fundCode,x.targetWeight]))
const c=(p,b)=>call('client','/api/client/'+p,b)
const agreements=await c('agreements/required?productId='+productId)
console.log(agreements.map(x=>[x.agreementId,x.id,x.signed]))
const req={productId,amount:1000}
const {customerId}=await c('profile/summary')
const suit=await c('suitability/check',{productId,tradeScene:'PURCHASE'})
assert.equal(suit.passed,true)
await c('identity-verification/verify',{productId,tradeScene:'PURCHASE'})
for(const a of agreements)if(!a.signed)await c('agreements/'+a.templateId+'/sign',{productId,tradeScene:'PURCHASE',confirmed:true})
const signed=await c('agreements/required?productId='+productId)
assert.ok(signed.length&&signed.every(a=>a.signed))
const accounts=await call('client','/api/wealth-accounts?customerId='+customerId+'&pageSize=100&pageNo=1')
const accountId=accounts.records.find(a=>a.productId===productId)?.wealthAccountId||await call('client','/api/wealth-accounts/open',{productId,customerId,agreementId:signed[0].agreementId,initialAmount:10000})
const previewOrder=await c('purchases/preview',{...req,accountId})
console.log(previewOrder.blockingReasons)
assert.ok(previewOrder.allowSubmit)
const order=await c('purchases',{...req,accountId,ruleRevision:previewOrder.ruleRevision,clientRequestId:'fp-check-'+productId})
console.log(order.orderNo,order.amount,order.estimatedFee)
const ops=await call('trader','/api/trade-orders/'+order.orderId)
const mine=await c('orders/'+order.orderId)
assert.equal(ops.schedule?.tradeDate,'2026-12-16')
assert.equal(ops.orderNo,order.orderNo)
assert.equal(mine.tradeOrder.tradeOrderNo,order.orderNo)
assert.equal(ops.productName,name)
assert.equal(ops.status,'SUBMITTED')
{
 await call('trader','/api/trades/settlements/confirm',{orderId:order.orderId,actualConfirmDate:'2026-12-17',result:'SUCCESS'})
 const posted=await c('orders/'+order.orderId)
 console.log('posting',posted.tradeOrder.status,posted.deliveries.length)
 const position=(await c('positions?pageNo=1&pageSize=100')).records.find(x=>x.productId===productId)
 assert.equal(position.holdingShare,1000);assert.equal(position.marketValue,1000);assert.equal(posted.deliveries.length,5);assert.equal(posted.tradeOrder.status,"CONFIRMED");console.log("CONFIRMED",position.marketValue,position.holdingShare)
}
assert.equal(mine.tradeOrder.tradeOrderNo,ops.orderNo)
const redeem=await c('redemptions/preview',{positionId:accountId,shares:100})
console.log('赎回预览',redeem.allowSubmit,redeem.blockingReasons)

assert.equal(redeem.allowSubmit,true)
console.log('富伴WealthMate 端到端验收通过')
