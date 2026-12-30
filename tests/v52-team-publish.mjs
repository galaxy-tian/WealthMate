// Run against this checkout's separate --test database. Never use the shared demo gateway.
import {api,assert} from './v4-api.mjs'
import {createHash,randomUUID} from 'node:crypto'
import {existsSync,realpathSync} from 'node:fs'
import {tmpdir} from 'node:os'
import {join} from 'node:path'
import {fileURLToPath} from 'node:url'
import net from 'node:net'

process.chdir(fileURLToPath(new URL('..',import.meta.url)))
const tag=process.env.WM_TEST_RUN||''
assert.match(tag,/^[a-zA-Z0-9_-]{0,32}$/)
const hash=s=>createHash('sha256').update(s).digest('hex')
const state=join(tmpdir(),'WealthMate-V5-'+hash(process.cwd()).slice(0,12)+'-test'+(tag?'-'+tag:''))
assert.ok(existsSync(join(state,'ready')),'请先在同一目录以相同 WM_TEST_RUN 启动 node start.mjs --test')
if(process.platform==='win32'){
 const id=hash(realpathSync.native(state).toLowerCase()).slice(0,16)
 const url=await new Promise((resolve,reject)=>{
  const c=net.createConnection('\\\\.\\pipe\\WealthMate-'+id)
  let value=''
  c.setTimeout(5000,()=>c.destroy(Error('验收实例无响应')))
  c.once('error',reject)
  c.once('connect',()=>c.write('status'))
  c.on('data',b=>{value+=b})
  c.once('end',()=>resolve(value))
 })
 assert.equal(url,'http://127.0.0.1:5186','只允许使用独立验收实例')
}

const r=(...args)=>api('research',...args),team=()=>r('/api/team')
const initial=await team(),original=initial.rule,policyPath='/api/team/rule'
assert.ok(['strict','warn'].includes(initial.publishPolicy))
const ids=Object.entries(initial.scores)
 .filter(([id,s])=>!s.errors.length&&!initial.pool.some(p=>p.fund===Number(id)))
 .slice(0,4).map(([id])=>Number(id))
assert.equal(ids.length,4,'验收库需要 4 只通过准入且未建档的基金')
const [fund,second,third]=ids,key='verify-'+randomUUID(),base='/api/me/simulations/'+key
const reasons=Object.fromEntries(ids.map(id=>[id,{role:'核心配置',why:'验证组合配置依据'}]))
const url='/quant-api/publish'
let version=original.version,revision=0
const save=async rationale=>{
 const data=await r(base,{revision,ids,weights:null,reasons:rationale,name:'交接规则核验 '+key.slice(-8)},'PUT')
 revision=data.revision
}
const request=()=>({key,revision,requestId:randomUUID()})
const blocked=async (data,...parts)=>{
 const {message}=await r(url,data,'POST',400)
 for(const part of parts)assert.ok(message.includes(part),'缺少交接提醒 '+part+'，实际返回 '+message)
}
async function policy(value){
 const {publishPolicy,...config}=original
 if(value!==undefined)config.publishPolicy=value
 version=await r(policyPath,{...config,version})
}
const created=new Set()
async function setState(id,state){
 const p=(await team()).pool.find(p=>p.fund===id)
 await r('/api/team/pool',{fund:id,rev:p?.rev||0,state,cycle:90,due:'2099-12-31',thesis:'交接校验专用',risk:'关注组合变动'})
 created.add(id)
}
const detail='交接前复评 '+key
async function closeReview(){
 const t=await team(),event=t.events.find(e=>e.fund===fund&&e.detail===detail&&!e.closed)
 if(!event)return
 const decisions=t.links.filter(p=>p.fund===fund).map(({ref,stage,accounts})=>({
  ref,stage,accounts,choice:'维持配置',reason:'复核通过，保留原配置'
 }))
 await r('/api/team/review',{fund,event:event.id,rev:t.pool.find(p=>p.fund===fund).rev,
  conclusion:'已逐项核实',next:'2099-12-31',state:'正式入池',decisions})
}
try{
 for(const invalid of ['legacy',null,'unrecognized'])await r(policyPath,{...original,publishPolicy:invalid},'POST',400)
 await policy('strict')
 await policy() // An older client may omit the field. This must not disable the active check.
 assert.equal((await team()).publishPolicy,'strict')
 const missing=structuredClone(reasons)
 delete missing[second].role
 missing[third].why='   '
 await save(missing)
 const spoof={...request(),ackWarnings:true,publishPolicy:'warn',reasons}
 await blocked(spoof,'未加入团队基金池')
 for(const id of ids)await setState(id,id===fund?'重点观察':'正式入池')
 const code=(await team()).pool.find(p=>p.fund===fund).code
 await blocked(spoof,code,'重点观察','缺少配置作用','缺少配置依据')
 await setState(fund,'已移出')
 await blocked(spoof,code,'已移出')
 await setState(fund,'正式入池')
 await blocked(spoof,'缺少配置作用','缺少配置依据')
 await save(reasons)
 await blocked({name:'未保存组合',items:[]},'请先保存组合')
 const accepted=request(),[first,repeated]=await Promise.all([r(url,accepted),r(url,request())])
 assert.equal(repeated.digest,first.digest,'并发重试应返回同一版本')
 assert.ok(first.digest)
 await r('/api/team/event',{fund,kind:'主动复评',day:initial.today,detail})
 assert.equal((await r(url,accepted)).digest,first.digest,'复评不应撤销已提交版本')
 await save(reasons)
 const pending=request()
 await blocked({...pending,ackWarnings:true},code,'待复评')
 await policy('warn')
 assert.equal((await team()).publishPolicy,'warn')
 await blocked(pending,code,'待复评','确认')
 await blocked({...pending,ackWarnings:'true'},code,'待复评')
 const confirmed=await r(url,{...pending,ackWarnings:true})
 assert.ok(confirmed.digest&&confirmed.digest!==first.digest)
 assert.equal((await r(url,pending)).digest,confirmed.digest)
 await closeReview()
 await save(reasons)
 assert.ok((await r(url,request())).digest,'无提醒时无需确认')
}finally{
 try{
  await closeReview()
  for(const id of created)await setState(id,'已移出')
  if(revision)await r(base+'/archive',{revision,archived:true},'PUT')
 }finally{
  // A missing policy cannot clear an explicit value. Restore the original effective setting.
  if(version!==original.version){
   await policy(initial.publishPolicy)
   const restored=await team()
   assert.equal(restored.publishPolicy,initial.publishPolicy)
   assert.deepEqual(restored.rule,{...original,version,publishPolicy:initial.publishPolicy})
  }
 }
}
console.log('PASS V5.2 / strict and warn, pool status, saved reasons, pending review, confirmation and replay')
