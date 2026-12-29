// V4 isolated test database only. S4 product draft, positions, disclosure access and notification idempotency.
import assert from 'node:assert/strict'
const origin='http://127.0.0.1:5186', path='/api/research-activity'
const password='FundDemo@2026', stamp=String(Date.now()).slice(-10)
const tokens=[]
async function api(token,p='',b,m=b?'POST':'GET'){
 const r=await fetch(origin+p,{method:m,headers:{Authorization:'Bearer '+(token||''),'Content-Type':'application/json'},body:b?JSON.stringify(b):undefined})
 const res=await r.json()
 if(!res.success) throw Error(p+' '+res.code+' '+res.message)
 return res.data
}
async function login(username){
 const t=(await api('', '/api/auth/login',{username,password})).token
 tokens.push(t);return t
}
const admin=await login('admin'),client=await login('client')
const base='/api/portfolio-products',op='/api/operation/product-data'
try{
 const {customerId}=await api(client,'/api/client/profile/summary')
 const people=await api(admin,op+'/customers')
 await assert.rejects(api(client,op+'/customers'))
 const other=people.find(r=>r.id!==customerId).id
 const listed=(await api(client,'/api/client/products?pageNo=1&pageSize=100')).records
 const held=(await api(client,'/api/client/positions?pageSize=100')).records.find(x=>listed.some(p=>p.productId===x.productId))
 assert(held?.accountId)
 const productId=held.productId
 const visible=async()=> (await api(client,'/api/client/positions/'+held.accountId)).disclosureReport
 const body={productName:'新建产品联调'+stamp,productCode:'V4A'+stamp,riskLevel:'R3',productType:'STRATEGY_PRODUCT',investPeriod:'LONG',description:'联合产品保存测试',formMetadata:{managerName:'联调经理',tags:['稳健'],supportBuy:true,supportRedeem:true},productTags:'稳健'}
 const initialRule={minBuyAmount:10,minAppendAmount:10,minRedeemAmount:10,lockPeriodDays:0,buyFeeRate:0.001,redeemFeeRate:0.0015,advisoryFeeRate:0.003,buyConfirmDays:1,redeemConfirmDays:3}
 const {productId:id}=await api(admin,base,{...body,initialRule})
 const item=base+'/'+id
 assert.equal((await api(admin,item)).formMetadata.managerName,'联调经理')
 body.formMetadata.managerName='更新经理'
 await api(admin,item,body,'PUT')
 assert.equal((await api(admin,item)).formMetadata.managerName,'更新经理')
 const rule=(await api(admin,'/api/operation/products/'+id+'/rules')).active
 assert.equal(rule.buyFeeRate,initialRule.buyFeeRate)
 assert.equal(rule.redeemConfirmDays,3)
 assert.deepEqual(await api(admin,op+'/'+id+'/positions'),[])
 const positions=await api(admin,op+'/'+productId+'/positions')
 assert.ok(Math.abs(positions.reduce((sum,r)=>sum+Number(r.weight),0)-100)<0.00001)
 const d={title:'定向披露'+stamp,disclosureType:'ANNOUNCEMENT',status:'DRAFT',content:'联合验收'+stamp,visibilityScope:'TARGET_CUSTOMERS',targetCustomerIds:[customerId]}
 const save=data=>api(admin,base+'/'+productId+'/disclosures',data)
 await assert.rejects(save({...d,targetCustomerIds:[]}))
 const {disclosureId}=await save(d)
 const dPath='/api/product-disclosures/'+disclosureId
 assert.deepEqual((await api(admin,dPath)).targetCustomerIds,[customerId])
 const show=id=>api(client,'/api/client/disclosures/'+id)
 const status=(id,status)=>api(admin,'/api/product-disclosures/'+id+'/status',{status})
 await assert.rejects(show(disclosureId))
 await status(disclosureId,'PUBLISHED')
 await status(disclosureId,'PUBLISHED')
 assert.equal((await show(disclosureId)).title,d.title)
 const messages=await api(client,'/api/client/messages')
 assert.equal(messages.filter(r=>r.summary===d.title).length,1)
 const {disclosureId:hidden}=await save({...d,title:'其他客户'+stamp,disclosureType:'RISK_NOTICE',targetCustomerIds:[other],status:'PUBLISHED'})
 await assert.rejects(show(hidden))
 const report=await visible()
 assert.equal(report.latestDisclosure.id,disclosureId)
 assert(!report.riskNotices.includes('其他客户'+stamp))
 await status(hidden,'ARCHIVED')
 await status(disclosureId,'ARCHIVED')
 await assert.rejects(show(disclosureId))
 console.log('S4 OK: product metadata, initial pricing, actual account weights, targeted disclosures, notification dedup and archive')
}finally{
 await Promise.allSettled(tokens.map(t=>api(t,'/api/auth/logout',{})))
}


