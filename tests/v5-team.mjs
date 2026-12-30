// Run on the isolated regression database immediately after check.mjs.
import {assert,api} from './v4-api.mjs'
const r=(...args)=>api('research',...args)
const snapshot=()=>r('/api/team')
for(const role of ['client','trader'])await api(role,'/api/team',undefined,'GET',403)
const initial=await snapshot()
const product=initial.links.find(x=>x.product&&x.accounts>0&&x.stage==='LISTED'&&x.name.startsWith('富伴 · 均衡优选 '))
assert.ok(product,'Missing confirmed product and account position')
const {fund}=product
const entry={fund,rev:0,due:initial.today,cycle:30,dd:0.001,vol:0.001,floorRet:999,state:'正式入池',thesis:'组合长期配置',risk:'关注风格变化'}
await r('/api/team/pool',entry)
await r('/api/team/pool',entry,'POST',400)
const event={fund,kind:'主动复评',detail:'核对风险预算与权重',day:initial.today}
await r('/api/team/event',event)
await r('/api/team/event',event)
await r('/api/team/scan',{})
const s=await snapshot(),events=s.events.filter(t=>t.fund===fund)
assert.deepEqual(events.map(x=>x.kind).sort(),['定期复评','指标异动','主动复评'].sort())
const id=events.find(t=>t.kind===event.kind).id
const links=s.links.filter(p=>p.fund===fund)
assert.ok(links.length>=2)
const decisions=links.map(({ref,stage,accounts})=>({ref,stage,accounts,choice:ref===product.ref?'调整权重':'维持配置',reason:'核对该组合的目标配置'}))
const data={fund,rev:1,event:id,conclusion:'调整产品权重，维持研究对照',next:'2099-01-01',state:'重点观察',decisions}
await r('/api/team/review',{...data,decisions:decisions.slice(1)},'POST',400)
await r('/api/team/review',data)
await r('/api/team/review',data,'POST',400)
const closed=(await snapshot()).events.find(t=>t.id===id)
const d=closed.result.decisions.find(d=>d.link.ref===product.ref)
assert.equal(d.link.accounts,product.accounts)
assert.equal(d.link.weight,product.weight)
const key='team'+Date.now()
const draft={revision:0,name:'投后调整 '+key,ids:d.basket.map(x=>x.id),weights:d.basket.map(x=>x.weight),
 reasons:{[fund]:{role:'核心',why:'风险预算'}},origin:{event:id,ref:product.ref}}
const url='/api/me/simulations/'+key
await r(url,draft,'PUT',400)
const k=draft.ids.indexOf(fund),j=(k+1)%draft.ids.length
draft.weights[k]=+(draft.weights[k]-0.1).toFixed(4)
draft.weights[j]=+(draft.weights[j]+0.1).toFixed(4)
const saved=await r(url,draft,'PUT')
assert.deepEqual(saved.reasons,draft.reasons)
const src=await r('/quant-api/publish',{ackWarnings:true,key,revision:1,requestId:key})
assert.ok((await snapshot()).plans.some(x=>x.eventId===id&&x.digest===src.digest))
const form={source:src.digest,factor:'BALANCED',direction:'HIGH',date:''}
const preview=await r('/quant-api/handoff/preview',form)
await r('/quant-api/handoff/submit',{...form,preview:preview.digest})
assert.ok((await api('trader','/api/operation/handoff')).signals.some(x=>x.packet.digest===preview.digest))
assert.equal((await snapshot()).links.find(x=>x.fund===fund&&x.ref===product.ref).weight,product.weight)
console.log('V5 OK: confirmed holdings, automatic/manual checks, duplicate rejection, complete decisions, versioned publication, operation receipt')
