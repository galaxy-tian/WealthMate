// V4 isolated gateway only. Verify the published lineage and two different allocations per version.
import {api,assert} from './v4-api.mjs'
const path='/api/research-activity/tracking'
const admin=(...args)=>api('admin',...args)
const stamp=Date.now()
const role=(await admin('/api/system/roles?pageNo=1&pageSize=100')).records.find(r=>r.roleCode==='RESEARCHER')
const user='rt'+stamp
const id=await admin('/api/system/users',{username:user,password:'FundDemo@2026',displayName:'成果联调'+stamp,status:1})
const me=(...args)=>api(user,...args)
try{
 await admin('/api/system/users/'+id+'/roles',{roleIds:[role.id]})
 assert.deepEqual(await me(path),[])
 for(const roleName of ['client','trader'])await api(roleName,path,undefined,'GET',403)
 const market=await me('/fund-api/market')
 const ids=['000001','000008','000015','000032','110020'].map(code=>market.funds.find(f=>f.code===code).id)
 const key='rt'+stamp, save='/api/me/simulations/'+key
 const name='稳健优选组合 '+stamp
 const publish=async revision=>{
  const saved=await me(save,{name,revision,ids,weights:[20,20,20,20,20]},'PUT')
  return (await me('/quant-api/publish',{ackWarnings:true,key,revision:saved.revision,requestId:key+revision})).digest
 }
 const v1=await publish(0),src=await publish(1)
 const bySource=path+'?source='+src
 assert.deepEqual(await api('research',bySource),[])
 const before=(await me(bySource))[0]
 assert.equal(before.status,'WAIT_ALLOCATION')
 assert.equal(before.revision,2)
 assert.equal(before.funds.length,5)
 const allocate=async direction=>{
  const form={source:src,factor:'BALANCED',direction,date:''}
  const preview=(await me('/quant-api/handoff/preview',form)).digest
  return me('/quant-api/handoff/submit',{...form,preview})
 }
 const chosen=await allocate('HIGH'),other=await allocate('LOW')
 const row=async digest=>(await me(bySource+'&signal='+digest))[0]
 assert.equal((await me(bySource)).length,2)
 assert.equal((await me(path+'?limit=1')).length,1)
 assert.deepEqual(await me(path+'?source='+v1+'&signal='+chosen.digest),[])
 assert.deepEqual(await api('research',path+'?signal='+chosen.digest),[])
 const current=()=>row(chosen.digest)
 const sent=await current()
 assert.equal(sent.status,'WAIT_ACCEPT')
 for(const f of sent.funds){
  assert.equal(f.originalPpm,200000)
  assert.equal(f.adjustedPpm,chosen.body.signal.grades.find(g=>g.code===f.code).ppm)
 }
 const step=async action=>{
  await api('trader','/api/operation/handoff/'+chosen.digest+'/'+action,{name})
  return current()
 }
 const drafted=await step('draft')
 assert.equal(drafted.status,'STRATEGY_CREATED')
 assert(drafted.strategy.id)
 const backtested=await step('backtest')
 assert.equal(backtested.status,'BACKTESTED')
 assert(Number.isFinite(backtested.backtest.totalReturn))
 assert(Number.isFinite(backtested.backtest.maxDrawdown))
 assert.equal(backtested.backtest.startDate,chosen.body.signal.start)
 const submitted=await step('product')
 assert.equal(submitted.steps.find(s=>s.key==='REVIEW_SUBMIT').status,'DONE')
 const approval=(await admin('/api/product-approvals?productId='+submitted.product.id)).find(r=>r.status==='PENDING')
 const opinion='退回核对成分及风险等级'
 await admin('/api/product-approvals/decision',{approvalId:approval.approvalId,decision:'REJECTED',opinion})
 const rejected=await current()
 assert.equal(rejected.status,'REJECTED')
 assert.equal(rejected.steps[5].opinion,opinion)
 assert.equal(rejected.steps[5].status,'REJECTED')
 assert(rejected.steps.slice(0,6).every(s=>s.actor&&s.at))
 assert.equal(rejected.steps[6].status,'PENDING')
 const productId=rejected.product.id
 const again=()=>api('trader','/api/product-approvals/submit',{productId,opinion:'复核申请'})
 await again()
 const resubmitted=await current()
 assert.deepEqual(resubmitted.reviews.map(r=>r.status),['REJECTED','PENDING'])
 assert.equal(resubmitted.reviews[0].opinion,opinion)
 await api('trader','/api/portfolio-products/'+productId+'/withdraw-audit',{})
 const withdrawn=await current()
 assert.equal(withdrawn.status,'DRAFT')
 assert.equal(withdrawn.stage,'BACKTEST')
 assert.equal(withdrawn.steps[4].status,'PENDING')
 assert.equal(withdrawn.reviews.at(-1).status,'CANCELLED')
 assert(withdrawn.reviews.at(-1).operator)
 await again()
 const final=await current()
 assert.deepEqual(final.reviews.map(r=>r.status),['REJECTED','CANCELLED','PENDING'])
 assert.equal(final.steps[4].status,'DONE')
 assert.equal((await row(other.digest)).status,'WAIT_ACCEPT')
 assert.equal((await me(path+'?source='+v1))[0].status,'WAIT_ALLOCATION')
 const ordered=await me(path)
 assert(ordered.every((r,i)=>!i||r.updatedAt<=ordered[i-1].updatedAt))
 console.log('Tracking PASS | owner isolation, revisions, parallel signals, strategy, backtest and rejected approval')
}finally{
 await admin('/api/system/users/'+id+'/status',{status:0})
}
