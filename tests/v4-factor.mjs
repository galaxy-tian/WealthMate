// Writes exclusively to the isolated --test gateway, never the classroom data.
import {api,assert} from './v4-api.mjs'
const origin='http://127.0.0.1:5186'
let token=''
async function req(path,body,method=body?'POST':'GET',fail=false){
 const r=await fetch(origin+path,{method,headers:{Authorization:'Bearer '+token,'Content-Type':'application/json'},body:body?JSON.stringify(body):undefined})
 const res=await r.json()
 if(fail){assert.ok(!r.ok||!res.success,'request should have been rejected');return}
 if(!r.ok||!res.success)throw Error(path+' '+JSON.stringify(res).slice(0,320))
 return res.data
}
const q=(p,...args)=>req('/quant-api/factors/'+p,...args)
async function login(username){
 token=(await req('/api/auth/login',{username,password:process.env.WM_TEST_PASSWORD||'FundDemo@2026'})).token
}
await login('client')
await q('workspace',undefined,'GET',true)
await login('research')
const mark='TEST_'+Date.now()
const baseBody={name:mark,code:mark,categoryId:'cat-3',unit:'%',dataType:'DECIMAL',updateFrequency:'DAILY',enabled:true,derivable:true,fetchLogic:'DAILY_RETURN'}
const base=await q('base',baseBody)
const values=await q('base/value?factorId='+base.id+'&size=5')
assert.equal(values.length,5)
const payload={name:mark+'衍生',items:[{baseFactorId:base.id,weight:100}]}
await q('derived',{...payload,formula:'UNSUPPORTED'},'POST',true)
const preview=await q('derived/preview',[{id:base.id,weight:100}])
await q('derived/preview',[{id:base.id,weight:99}],'POST',true)
const d=await q('derived',payload)
const path='/api/derived-factors/'+d.id
const detail=await req(path)
assert.equal(detail.factorName,payload.name)
const scores=await req(path+'/results?pageSize=200&pageNo=1')
assert.equal(detail.scoreDistribution.reduce((a,b)=>a+b),scores.total)
// New imported slices can be positive-only or incomplete. Test sign and pagination on a complete historical date.
const completeDate='2026-12-15'
const fixed=await req(path+'/results?calculationDate='+completeDate+'&pageSize=200&pageNo=1')
assert(fixed.records.some(x=>x.rawScore<0))
assert(fixed.records.every(x=>x.normalizedScore>=0&&x.normalizedScore<=100))
assert.equal(detail.topFunds[0].rawScore,preview[0].rawScore)
assert.equal(detail.topFunds[0].normalizedScore,preview[0].normalizedScore)
assert.equal(detail.topFunds[0].fundCode,preview[0].code)
assert.equal(detail.scoreDate,preview[0].tradeDay)
assert.deepEqual(fixed.records.slice(10,20), (await req(path+'/results?calculationDate='+completeDate+'&pageSize=10&pageNo=2')).records)
console.log('S2 OK | preview, negative scores, top funds and server-side histogram',scores.total)
const dv=await q('derived/value?factorId='+d.id+'&size=5')
assert.deepEqual(dv.map(v=>v.value),values.map(v=>v.value))
const style={name:mark+'风格',items:[{derivativeFactorId:d.id,weight:100}]}
const stylePreview=await q('style/preview',[{id:d.id,weight:100}])
assert.equal(stylePreview[0].rawScore,preview[0].rawScore)
const st=await q('style',style)
await q('style/'+st.id,{...style,name:mark+'修改'},'PUT')
await q('style/'+st.id+'/pin',{pinned:true},'PATCH')
const ws=await q('workspace')
assert.ok(ws.runs.some(run=>run.actor==="research"&&run.state==="SUCCESS"))
assert.ok(ws.factors.find(row=>row.id===st.id&&Number(row.pinned)===1))
assert.ok(ws.components.some(c=>c.parent===st.id&&c.id===d.id))
assert.ok(ws.jobs.some(row=>row.code===d.code&&row.actor==='research'&&row.num>0))
assert.equal((await q('style')).find(row=>row.id===st.id).name,mark+'修改')
await q('derived/'+d.id,undefined,'DELETE',true)
console.log('S1 OK | request identity, read-back, dependency guard, style pin and edit')
const model=[{id:1,weight:30},{id:6,weight:70}]
const result=await q('analysis/model?run=true',model)
assert.ok(result.series.length>0&&result.runId)
assert.deepEqual((await q('analysis/model')).items,model)
const corr=await q('analysis/correlation?selected=1,6')
assert.equal(corr.factors.length,2)
assert.ok(corr.matrix[0][0]>.99)
const list=(await q('analysis/performance'))
assert.ok(list.some(x=>x.id===String(d.id)))
console.log('S2 OK |',result.series.length,'model dates, selected matrix, IC')
if(process.argv.includes('--recompute')){
 const receipt=await q('recompute',{})
 assert.ok(receipt.coreRows>0)
 const current=(await api('admin','/api/operation/valuation')).latest
 assert.equal(receipt.asOf,current)
 console.log('S2 OK | NAV recalculation',receipt.asOf,receipt.coreRows)
}
await q('style/'+st.id,undefined,'DELETE')
await q('derived/'+d.id,undefined,'DELETE')
assert.ok(!(await q('derived')).some(row=>row.id===d.id))
await q('base',{...baseBody,id:base.id,enabled:false})
console.log('S2 OK | independent archive / disable')
