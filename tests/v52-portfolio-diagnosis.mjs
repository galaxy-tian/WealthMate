// Offline regression. Neither the fund service nor the local Ollama process is required.
import assert from 'node:assert/strict'
import {createPortfolioDiagnosis} from '../tools/portfolio-diagnosis.mjs'

const dates=Array.from({length:252},(_,i)=>new Date(Date.UTC(2026,0,1+i)).toISOString().slice(0,10))
const rates=dates.map((_,i)=>i%2?1:-1)
const funds=[{id:3,code:'106231',name:'私有名称甲',co:'甲司',r:rates},
 {id:5,code:'972432',name:'私有名称乙',co:'乙司',r:rates.map(x=>x*.2)}]
const market={asOf:dates.at(-1),dates,funds}
const account={roles:['RESEARCHER'],username:'private-user'}
const input={ids:[3,5],weights:[50,50],date:market.asOf,period:252,notes:'private-notes',vol:987654}
let mode='',reads=0,calls=0
const requests=[]
const diagnose=createPortfolioDiagnosis(8106,'private-key',async (url,opts)=>{
 requests.push({url,opts})
 if(url==='http://127.0.0.1:8106/api/wealthmate/market'){
   reads++
   if(mode==='no-market')return Response.json({}, {status:503})
   return Response.json({success:true,data:market})
 }
 calls++
 const {format}=JSON.parse(opts.body)
 const reply=Object.fromEntries(Object.entries(format.properties).map(([k,v])=>[k,v.enum[0]]))
 if(mode==='secondary')reply.focus=format.properties.focus.enum.at(-1)
 if(mode==='change')rates[251]+=.1
 if(mode==='foreign')reply.focus='新内容999%'
 if(mode==='extra')reply.comment='不可信内容'
 if(mode==='bad')return Response.json({done:true,message:{content:'not json'}})
 if(mode==='offline')throw Error('private-error')
 if(mode==='timeout')throw new DOMException('timeout','TimeoutError')
 return Response.json({done:true,message:{content:JSON.stringify(reply)}})
})
const run=(overrides={})=>diagnose(account,{...input,...overrides})
await assert.rejects(diagnose({roles:['CLIENT']},input),{status:403})
for(const bad of [{ids:[3,3]},{ids:[3]},{ids:['3',5]},{ids:[0,5]},{weights:[100,0]},
 {weights:[-10,110]},{weights:[10,50]},{weights:[50,'50']},{weights:[NaN,1]},
 {period:64},{date:'2026-02-29'},{ids:Array.from({length:69},(_,i)=>i+1)}]){
 await assert.rejects(run(bad),{status:400})
}
assert.equal(reads,0)
await assert.rejects(run({date:dates.at(-2)}),{status:409})
await assert.rejects(run({ids:[3,6]}),{status:409})
assert.equal(calls,0)
const [a,b]=await Promise.all([run(),run()])
assert.deepEqual(a,b)
assert.equal(calls,1)
assert.match(a.summary,/252 个净值日/)
assert.match(a.risk,/106231.*83\.33%/)
assert.ok(a.review.length>8&&a.model)
assert.ok(!JSON.stringify(a).includes('987654'))
mode='secondary'
assert.match((await run()).risk,/高度集中.*106231.*83\.33%/)
mode=''
for(const period of [63,126])assert.ok((await run({period})).summary.includes(period+' 个净值日'))
for(const [type,status] of [['extra',502],['foreign',502],['bad',502],['timeout',504],['offline',503],['no-market',503],['change',409]]){
 mode=type
 await assert.rejects(run(),{status})
}
mode=''
funds.forEach(f=>f.r=dates.map(()=>0))
const flat=await run()
assert.ok(!/NaN|Infinity|null/.test(JSON.stringify(flat)))
assert.match(flat.summary,/年化波动率 0\.00%/)
for(const {url,opts} of requests){
 assert.equal(opts.redirect,'error')
 if(url.endsWith('/market')){
   assert.equal(opts.method,'GET')
   assert.equal(opts.headers['X-WealthMate-Internal'],'private-key')
 }else{
   assert.equal(url,'http://127.0.0.1:11434/api/chat')
   assert.equal(opts.method,'POST')
   assert.doesNotMatch(JSON.stringify(opts),/private-|甲司|乙司|私有名称|106231|972432|987654/)
 }
}
console.log('PASS portfolio diagnosis / validation, recomputation, privacy, constrained output, concurrent calls, stale quotes and offline service')
