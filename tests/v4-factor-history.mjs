// Isolated 5186 only. Use the original Dec 15 -> 16 partially observed cross-section.
// Run after v4-factor --recompute and before filling the two missing Dec 16 NAVs.
import {api,assert} from './v4-api.mjs'
import {readFileSync} from 'node:fs'
const engine=module=>readFileSync(new URL('../source/'+module+'/src/main/java/com/unified/flow/NavFactorCalculator.java',import.meta.url),'utf8')
assert.equal(engine('factor'),engine('trade'),'two services must use exactly the same NAV formulas')
const q=(p,b,m)=>api('research','/quant-api/factors/'+p,b,m)
const upload=rows=>api('admin','/api/research-activity/import',{kind:'NAV',rows,source:'隔离验收 · 因子历史更正'})
const day='2026-12-15', next='2026-12-16'
const market=await api('research','/fund-api/market')
const fund=market.funds[0],ticker=fund.code
const mark='HIST_'+Date.now()
const def={categoryId:'cat-4',dataType:'DECIMAL',unit:'倍',updateFrequency:'DAILY',enabled:true,derivable:true}
const create=async fetchLogic=>{
  const body={...def,fetchLogic,code:mark+'_'+fetchLogic,name:mark+'_'+fetchLogic}
  const {id}=await q('base',body)
  return {...body,id}
}
const series=(id,n=252)=>q('base/value?factorId='+id+'&fundCode='+ticker+'&endDate='+day+'&size='+n)
const point=async(kind,id,when=day)=>(await q(kind+'/value?factorId='+id+'&fundCode='+ticker+'&startDate='+when+'&endDate='+when))[0]?.value
const growth=await create('DAILY_RETURN'),prices=await create('NAV'),sharpe=await create('SHARPE_252')
const derived=await q('derived',{name:mark+'衍生',items:[{baseFactorId:sharpe.id,weight:100}]})
const style=await q('style',{name:mark+'风格',items:[{derivativeFactorId:derived.id,weight:100}]})
const chain=()=>Promise.all([point('base',8),point('base',sharpe.id),point('derived',derived.id),point('style',style.id)])
const nav=new Map((await series(prices.id,500)).map(v=>[v.dataDate,v.value]))
const original=(await series(growth.id)).map(v=>[ticker,v.dataDate,Number(nav.get(v.dataDate)).toFixed(8),Number(v.value).toFixed(6)])
assert.equal(original.length,252)
assert.equal(original[0][1],day)
const previous=await chain()
assert(Number.isFinite(previous[0]))
const change=original[121].slice()
change[3]=(Number(change[3])+1).toFixed(6)
try{
  await assert.rejects(upload([change,change]),/重复/)
  assert.equal(await point('base',growth.id,change[1]),Number(original[121][3]),'invalid upload rolls back the NAV')
  const receipt=await upload([change])
  const activity=await api('research','/api/research-activity/data')
  assert.equal(activity.factorBatch,receipt.factorBatch)
  assert.equal(activity.batch[0].batchNo,receipt.batchNo)
  assert.equal(await point('base',growth.id,change[1]),Number(change[3]),'older than 90 observations')
  const values=await chain()
  assert.notEqual(values[0],previous[0])
  assert(values.every(x=>x===values[0]),'base, derived and style must commit with the corrected NAV')
  const job=(await q('workspace')).jobs.find(x=>x.batch===receipt.factorBatch && x.code===sharpe.code)
  assert.equal(job?.navBatch,receipt.batchNo)
  await upload(original.map(([code,d,p])=>[code,d,p,'0.100000']))
  assert.deepEqual(await chain(),Array(4).fill(undefined),'undefined Sharpe and its dependents must be removed')
}finally{
  await upload(original)
}
assert.deepEqual(await chain(),previous)
console.log('S2 PASS | historical correction, invalidation, dependency refresh, batch log and rollback')
const daily=async d=>q('base/value?factorId='+growth.id+'&startDate='+d+'&endDate='+d+'&size=200')
const id=new Map(market.funds.map(f=>[f.code,f.id]))
const ranked=(await daily(day)).sort((a,b)=>b.value-a.value||id.get(a.fundCode)-id.get(b.fundCode))
const known=new Set((await daily(next)).map(v=>v.fundCode))
const group=ranked.slice(0,Math.ceil(ranked.length/5))
assert(known.size<ranked.length,'run before filling the Dec 16 NAV gap')
const flatDate='2026-12-14'
const i=market.dates.indexOf(flatDate)
assert(i>=0)
const cross=market.funds.map(f=>[f.code,flatDate,Number(f.navs[i]).toFixed(8),Number(f.r[i]).toFixed(6)])
try{
  await upload(cross.map(([code,d,p])=>[code,d,p,'0']))
  const perf=(await q('analysis/performance')).find(f=>String(f.id)===String(growth.id))
  const partial=perf.series.find(x=>x.date===next)
  assert.equal(partial.observationDate,day)
  assert.equal(partial.universe,ranked.length)
  assert.equal(partial.sampleCount,known.size)
  assert.equal(partial.topCount,group.length)
  assert.equal(partial.topObserved,group.filter(v=>known.has(v.fundCode)).length)
  assert.equal(partial.nav,null,'incomplete baskets cannot be repriced by replacing missing funds')
  assert(Number.isFinite(partial.ic))
  const flat=perf.series.find(x=>x.date===flatDate)
  assert.equal(flat.ic,null,'constant cross-section has undefined correlation')
  assert(Number.isFinite(flat.nav),'a valid zero return still counts')
  assert.equal(perf.icDays,perf.series.filter(x=>Number.isFinite(x.ic)).length)
  assert.equal(perf.returnDays,perf.series.filter(x=>Number.isFinite(x.nav)).length)
  assert.equal(perf.incompleteDays,perf.series.length-perf.returnDays)
}finally{
  await upload(cross)
  await q('style/'+style.id,undefined,'DELETE')
  await q('derived/'+derived.id,undefined,'DELETE')
  for(const base of [growth,prices,sharpe])await q('base',{...base,enabled:false})
}
console.log('S2 PASS | pre-ranked groups, sample coverage, IC and portfolio days counted independently')
