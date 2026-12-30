import assert from 'node:assert/strict'
import {createAdmissionAI} from '../tools/admission-ai.mjs'
const x={version:1,type:1,risk:4,n:6,date:'2026-12-15',rank:[80,40,20,0,70],values:[1.62,33.75,29.09,-18.42,51.19],score:41,advice:'暂不推荐',errors:[]}
const rule={formal:68,observe:48,risk:5,limits:[[],[1,50,55]],weights:[25,25,20,20,10]}
const body={fund:3,version:1,date:x.date,score:41,rank:x.rank,thesis:'private-analyst-note'}
const token='private-auth'
let reads=0,calls=0,change=false,broken=false,blocked=false
const ai=createAdmissionAI(18093,async (url,opts)=>{
 if(url==='http://127.0.0.1:18093/api/team'){
   reads++
   assert.equal(opts.headers.Authorization,'Bearer '+token)
   const sample={...x,...(change&&reads>1?{score:42}:{}),...(blocked?{errors:['类别未开放'],advice:'未通过'}:{})}
   return Response.json({data:{rule,scores:{3:sample},pool:[{thesis:'other-private-note'}]}})
 }
 assert.equal(url,'http://127.0.0.1:11434/api/chat')
 assert(!JSON.stringify(opts).includes(token)&&!opts.body.includes('private-note')&&!opts.body.includes('private-analyst-note'))
 assert.equal(opts.redirect,'error')
 calls++
 const {format}=JSON.parse(opts.body)
 const answer=Object.fromEntries(Object.entries(format.properties).map(([k,v])=>[k,v.enum?.[0]||'不应显示的外部数字9999%']))
 if(blocked)assert.deepEqual(format.properties.decision.enum,['暂缓入池'])
 if(broken)answer.research='未核实信息'
 return Response.json({done:true,message:{content:JSON.stringify(answer)}})
})
await assert.rejects(ai(token,{...body,fund:'3'}),{status:400})
await assert.rejects(ai(token,{...body,version:2}),{status:409})
assert.equal(calls,0)
const [a,b]=await Promise.all([ai(token,body),ai(token,body)])
await ai(token,body)
assert.equal(calls,1)
assert.deepEqual(a,b)
assert.match(a.research,/63 日收益 -18.42%/)
assert(!a.advice.includes('9999'))
blocked=true
assert.match((await ai(token,body)).advice,/类别未开放/)
blocked=false;broken=true
await assert.rejects(ai(token,{...body,refresh:true}),{status:502})
broken=false;reads=0;change=true
await assert.rejects(ai(token,{...body,refresh:true}),{status:409})
console.log('PASS admission snapshot, model input, concurrent calls, hard limits, malformed output, stale results')
