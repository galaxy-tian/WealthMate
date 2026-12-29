// For a separate --test database only. Changes the team policy, then restores the original settings.
import {api,assert} from './v4-api.mjs'
const r=(...args)=>api('research',...args),team=()=>r('/api/team')
const policy='/api/team/rule',pool='/api/team/pool'
const initial=await team(),c=initial.rule
for(const u of ['client','trader'])await api(u,policy,c,'POST',403)
await r(policy,{...c,weights:[0,0,0,0,0]},'POST',400)
await r(policy,{...c,observe:100},'POST',400)
const candidates=Object.entries(initial.scores).filter(([id,x])=>!initial.pool.some(p=>p.fund===+id))
const [good,x]=candidates.find(([,q])=>q.advice==='正式入池')
const [bad]=candidates.find(([,q])=>q.errors.length)
const entry={rev:0,cycle:30,due:'2099-12-31',thesis:'同类评分核验',risk:'复核波动',state:'正式入池'}
assert.equal(Math.round(x.rank.reduce((s,v,i)=>s+v*c.weights[i],0)/100),x.score)
await r(pool,{...entry,fund:bad,score:99},'POST',400)
await r(pool,{...entry,fund:good,evaluated:{...x,score:200}},'POST',400)
await r(pool,{...entry,fund:good,evaluated:x})
await r(pool,{...entry,fund:good},'POST',400)
const limits=structuredClone(c.limits)
limits[x.type][0]=0
const version=await r(policy,{...c,limits,weights:[0,0,0,0,100],name:'自定义'})
await r(policy,c,'POST',400)
await r('/api/team/scan',{})
const after=await team()
const events=after.events.filter(t=>t.kind==='准入复核'&&t.fund===+good)
assert.equal(events.length,1)
assert.equal(after.scores[good].score,x.rank[4])
assert.equal(after.scores[good].advice,'未通过')
assert.equal(after.pool.find(t=>t.fund===+good).entryScore.score,x.score)
assert.equal(events[0].evidence.assessment.version,version)
const decisions=after.links.filter(l=>l.fund===+good).map(({ref,stage,accounts})=>({ref,stage,accounts,choice:'持续观察',reason:'核对新标准'}))
const review={event:events[0].id,fund:+good,rev:1,next:entry.due,conclusion:'调整至观察',state:'重点观察',decisions}
await r('/api/team/review',{...review,state:'正式入池'},'POST',400)
await r('/api/team/review',review)
await r('/api/team/scan',{})
assert.equal((await team()).events.filter(t=>t.kind==='准入复核'&&t.fund===+good).length,1)
await r(policy,{...c,version})
assert.equal((await team()).scores[good].score,x.score)
console.log('PASS V5.1 / scoring, policy version, conflicts, admission, snapshot, recheck, review, deduplication and roles')
