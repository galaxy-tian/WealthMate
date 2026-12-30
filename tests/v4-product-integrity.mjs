// Isolated V4 gateway. Each product, research signal and backtest belongs to this run.
import { api, assert } from './v4-api.mjs'
const tr=(...args)=>api('trader',...args), ad=(...args)=>api('admin',...args), research=(...args)=>api('research',...args)
const stamp=String(Date.now()), base='/api/portfolio-products', save=base+'/save-form'
const funds=(await research('/fund-api/market')).funds
const ids=['000001','000008','000015','000032','110020'].map(code=>funds.find(f=>f.code===code).id)
const weights=[.01,.24,.25,.25,.25]
const holdings=ids.map((fundId,i)=>({fundId,targetWeight:weights[i],sortNo:i+1}))
// Manual legacy strategy callers use 0..100 percentages, handoff callers use 0..1 ratios.
const manualWeights=holdings.map((h,i)=>({...h,targetWeight:[1,24,25,25,25][i],lowerLimit:i===0?1:0,upperLimit:30}))
const manualAssets=[{assetType:'EQUITY',targetRatio:1,lowerLimit:1,upperLimit:100,sortNo:1},{assetType:'FIXED_INCOME',targetRatio:99,lowerLimit:0,upperLimit:100,sortNo:2}]
const manual={strategyCode:'SI'+stamp,strategyName:'权重核验 '+stamp,strategyType:'FOF',riskLevel:'HIGH',holdings:manualWeights,assetAllocations:manualAssets,targetReturn:.01,maxDrawdownLimit:.01}
const valid=await tr('/api/strategies/validate-weights',manual)
assert.equal(valid.valid,true)
assert.equal(valid.totalWeight,100)
assert.equal(valid.assetAllocationDifference.find(x=>x.assetType==='EQUITY').targetRatio,1)
assert.notEqual((await tr('/api/strategies/validate-risk',manual)).status,'BLOCKED')
const {strategyId:manualId}=await tr('/api/strategies',manual)
const manualPath='/api/strategies/'+manualId
const created=await tr(manualPath)
assert.deepEqual(created.holdings.map(h=>h.targetWeight),weights)
assert.deepEqual(created.assetAllocations.map(a=>a.targetRatio),[.01,.99])
assert.equal(created.holdings[0].lowerLimit,.01)
assert.equal(created.assetAllocations[0].upperLimit,1)
assert.equal(created.targetReturn,.01)
const observed=created.holdings[0]
assert.equal(observed.factorScore ?? null,null)
for(const [factorId,metric,sign] of [[5,'return1y',1],[7,'maxDrawdown',-1],[8,'sharpeRatio',1]]){
 const [actual]=await research('/quant-api/factors/base/value?factorId='+factorId+'&fundCode='+observed.fundCode+'&size=1')
 assert.equal(observed.metricDate,actual.dataDate)
 assert.equal(observed[metric],sign*Number(actual.value))
}
await tr(manualPath+'/funds',{holdings},'PUT')
assert.deepEqual((await tr(manualPath)).holdings.map(h=>h.targetWeight),weights)
const full={holdings:[{...holdings[0],targetWeight:1}]}
const fullCheck=await tr('/api/strategies/validate-weights',full)
assert.equal(fullCheck.totalWeight,100)
assert.equal(fullCheck.valid,false)
await tr(manualPath+'/funds',full,'PUT',400)
const product={productCode:'QF'+stamp,productName:'配置验证 '+stamp,riskLevel:'HIGH',productType:'CUSTOM_PRODUCT',investPeriod:'LONG',
 description:'组合说明',formMetadata:{managerName:'产品经理',supportBuy:true}}
const initialRule={minBuyAmount:10,minAppendAmount:10,minRedeemAmount:10,lockPeriodDays:0,buyFeeRate:.001,redeemFeeRate:.0015,advisoryFeeRate:.003,buyConfirmDays:1,redeemConfirmDays:3}
const create={product:{...product,initialRule},holdings,submit:false}
const find=async()=>(await tr(base+'?productCode='+product.productCode)).records
await api('client',save,create,'POST',403)
await tr(save,{...create,holdings:holdings.slice(1)},'POST',400)
assert.equal((await find()).length,0)
await tr(save,{...create,submit:true,holdings:[{...holdings[0],targetWeight:1}]},'POST',400)
assert.equal((await find()).length,0)
const {productId}=await tr(save,create)
const item=base+'/'+productId
const original=await tr(item)
assert.equal(original.status,'DRAFT')
assert.equal(original.investmentLocked,false)
assert.deepEqual(original.holdings.map(x=>x.targetWeight),weights)
assert(original.assetAllocations.length>=2)
assert.equal(Math.round(original.assetAllocations.reduce((sum,a)=>sum+a.targetRatio,0)*1e6),1000000)
const update={productId,product:{...product,productName:'不可部分生效',formMetadata:{managerName:'变更经理'}},holdings,submit:true}
await tr(save,{...update,holdings:[{...holdings[1],targetWeight:1}]},'POST',400)
const preserved=await tr(item)
assert.equal(preserved.productName,product.productName)
assert.deepEqual(preserved.formMetadata,original.formMetadata)
assert.deepEqual(preserved.holdings,original.holdings)
assert.deepEqual(preserved.assetAllocations,original.assetAllocations)
assert.equal(preserved.approvals.length,0)
// A standalone holding edit must recalculate asset totals, not retain the former distribution.
const solo={productId, holdings:[{...holdings[0],targetWeight:1}]}
await tr('/api/portfolio-holdings',solo)
const one=await tr(item)
assert.equal(one.assetAllocations.length,1)
assert.equal(one.assetAllocations[0].targetRatio,1)
await tr(item+'/submit-audit',{},'POST',400)
await tr(save,{productId,product,holdings,submit:true,opinion:'配置核验'})
const saved=await tr(item)
assert.equal(saved.status,'SUBMITTED')
assert.equal(saved.approvals.length,1)
assert.deepEqual(saved.holdings.map(x=>x.targetWeight),weights)
await tr(item+'/withdraw-audit',{})
const cancelled=await tr(item)
assert.equal(cancelled.approvals[0].status,'CANCELLED')
assert.equal(cancelled.approvals[0].opinion,'配置核验')
assert(cancelled.approvals[0].auditorName)

const key='hold_'+stamp, name='配权复核 '+stamp
const basket=await research('/api/me/simulations/'+key,{revision:0,name,ids,weights:[20,20,20,20,20]},'PUT')
const source=(await research('/quant-api/publish',{ackWarnings:true,key,revision:basket.revision,requestId:key})).digest
const form={source,factor:'BALANCED',direction:'HIGH',date:''}
const preview=(await research('/quant-api/handoff/preview',form)).digest
await research('/quant-api/handoff/submit',{...form,preview})
const step=action=>tr('/api/operation/handoff/'+preview+'/'+action,{name})
const strategyId=await step('draft')
const test=await step('backtest')
const linked=await step('product')
const path=base+'/'+linked
const before=await tr(path)
assert.equal(before.investmentLocked,true)
assert.equal(before.strategyId,strategyId)
const decide=(approvalId,decision)=>ad('/api/product-approvals/decision',{approvalId,decision,opinion:'核对策略配权'})
await decide(before.approvals[0].approvalId,'REJECTED')
const metadata={productCode:before.productCode,productName:before.productName,riskLevel:before.riskLevel,strategyId,productType:before.productType,
 investPeriod:before.investPeriod,description:'调整产品说明',formMetadata:{rebalanceFrequency:'NONE',supportBuy:true}}
const linkedForm={productId:linked,product:metadata,holdings:before.holdings,submit:true,opinion:'文案已补充'}
await tr(path,{...metadata,strategyId:null},'PUT',409)
await tr('/api/strategies/'+strategyId+'/create-product',{...metadata,productCode:'DU'+stamp},'POST',409)
await tr(save,{...create,product:{...create.product,productCode:'DC'+stamp,strategyId}},'POST',409)
await tr(path+'/funds',{productId:linked,holdings},'PUT',409)
await tr(path+'/asset-allocation',[{assetType:'EQUITY',targetRatio:.4},{assetType:'FIXED_INCOME',targetRatio:.6}],'PUT',409)
await tr(path+'/sync-strategy',{},'POST',409)
await tr(save,{...linkedForm,holdings},'POST',409)
await tr('/api/strategies/'+strategyId+'/funds',{strategyId,holdings},'PUT',409)
const intact=await tr(path)
assert.equal(intact.status,'REJECTED')
assert.equal(intact.description,before.description)
assert.deepEqual(intact.holdings,before.holdings)
assert.deepEqual(intact.assetAllocations,before.assetAllocations)
await tr(save,linkedForm)
const resubmitted=await tr(path)
assert.equal(resubmitted.description,metadata.description)
assert.equal(resubmitted.approvals.length,2)
assert.deepEqual(resubmitted.holdings,before.holdings)
await decide(resubmitted.approvals.find(a=>a.status==='PENDING').approvalId,'APPROVED')
assert.equal((await tr(path)).status,'APPROVED')
const progress=(await tr('/api/operation/handoff')).signals.find(s=>s.packet.digest===preview)
assert.equal(progress.backtestId,test)
assert.equal(progress.productId,linked)
assert.equal(progress.strategyId,strategyId)
console.log('Product integrity PASS | 1%, atomic create/update/submit, withdrawal, immutable research allocation and reviewed copy edit')
