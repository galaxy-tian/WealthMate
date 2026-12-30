import {api,assert} from './v4-api.mjs'
import {readFileSync} from 'node:fs'
const contract=m=>readFileSync(new URL('../source/'+m+'/src/main/java/com/unified/flow/FlowBook.java',import.meta.url),'utf8')
for(const system of ['fund','factor'])assert.equal(contract(system),contract('trade'))
const key='v4_'+Date.now(), path='/api/me/simulations/'+key
const q=(p,b,m,e)=>api('research',p,b,m,e)
const f=(await q('/fund-api/market')).funds
const ids=['000001','000008','000015','000032','110020'].map(code=>f.find(x=>x.code===code).id)
const body={revision:0,name:'配权审计 '+Date.now(),ids,weights:[20,22,18,20,20]}
const s=await q(path,body,'PUT')
const send=(revision,requestId)=>q('/quant-api/publish',{ackWarnings:true,key,revision,requestId})
const p=await send(1,key)
assert.equal(p.body.basket.source.portfolioId,s.portfolioId)
assert.equal(p.digest,(await send(1,key)).digest)
const version=await q(path,{...body,revision:1},'PUT')
await q('/quant-api/publish',{ackWarnings:true,key,revision:1,requestId:key+'x'},'POST',409)
const next=await send(version.revision,key+'2')
assert.notEqual(next.digest,p.digest)
assert.deepEqual(next.body.basket.items,p.body.basket.items)
const form={source:next.digest,factor:'BALANCED',direction:'HIGH',date:''}
const preview=(await q('/quant-api/handoff/preview',form)).digest
const signal=await q('/quant-api/handoff/submit',{...form,preview})
assert.match(signal.body.signal.navFingerprint,/^[0-9a-f]{64}$/)
const mine=await q('/quant-api/handoff?mine=1')
assert(mine.signals.some(x=>x.packet.digest===signal.digest))
assert((await api('trader','/api/operation/handoff')).signals.some(x=>x.packet.digest===signal.digest))
assert.equal(signal.body.signal.grades.reduce((s,x)=>s+x.ppm,0),1000000)
await api('client','/api/operation/handoff',undefined,'GET',403)
console.log('S3 PASS: saved version, conflict, idempotency, lineage, allocation, trader inbox and access checks')