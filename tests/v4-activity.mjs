// Isolated V4 test port only. No external model calls: exercise factual and blocked branches.
import { api, assert } from './v4-api.mjs'
import { randomUUID } from 'node:crypto'
const host='http://127.0.0.1:5186'
const username='wa'+randomUUID().replaceAll('-','').slice(0,12)
const password='FundDemo@2026'
const profile='/api/client/activity/profile', history='/api/client/ai/conversations', stream='/api/client/ai/chat/stream'
const sample=await api('client',profile)
async function call(path,body,method=body?'POST':'GET',expected=0,token=''){
  const res=await fetch(host+path,{method,headers:{Authorization:'Bearer '+token,'Content-Type':'application/json'},body:body&&JSON.stringify(body)})
  if(path===stream&&!expected) {
    const text=await res.text()
    assert.ok(text.includes('event:completed'),text.slice(0,280))
    return text
  }
  const data=await res.json()
  if(expected){assert.equal(data.success,false);assert.equal(data.code,expected);return}
  assert.ok(res.ok && data.success,JSON.stringify(data).slice(0,200))
  return data.data
}
await call('/api/auth/register',{username,password,realName:'客户资料验收'})
const session=(await call('/api/auth/login',{username,password})).token
const fresh=(path,body,method,expected)=>call(path,body,method,expected,session)
const blank=await fresh(profile)
assert.deepEqual(blank.cards,[])
assert.equal(blank.revision,0)
assert.ok(!blank.objective)
const cards=[{bankName:'实训银行',cardNo:'0041',description:'模拟转入'}]
const edited={revision:0,objective:'长期储蓄',horizon:'五年',interests:'债券',cards}
await fresh(profile,{...edited,cards:[...cards,...cards]},'PUT',400)
await fresh(profile,{...edited,cards:[{...cards[0],cardNo:'12345678'}]},'PUT',400)
assert.deepEqual(await fresh(profile),blank,'invalid changes must roll back')
const saved=await fresh(profile,edited,'PUT')
assert.equal(saved.revision,1)
assert.deepEqual(saved.cards,cards)
assert.equal(saved.objective,edited.objective)
await fresh(profile,edited,'PUT',409)
assert.deepEqual(await fresh(profile),saved)
const removed=await fresh(profile,{...edited,revision:1,cards:[]},'PUT')
assert.deepEqual(removed.cards,[])
assert.deepEqual(await api('client',profile),sample,'another client cannot alter demo profile')
await api('research',profile,null,'GET',403)
assert.equal((await fresh(history)).total,0)
const query='我的风险等级是什么？'
const scene='KNOWLEDGE_QA'
await fresh(stream,{query,scene})
const first=await fresh(history)
assert.equal(first.total,1)
const conversationId=first.records[0].conversationId
const detail=()=>fresh(history+'/'+conversationId)
const messages=(await detail()).messages
assert.deepEqual(messages.map(m=>m.role),['USER','ASSISTANT'])
assert.equal(messages[0].content,query)
assert.equal(messages[1].modelStatus,'NO_RISK_CONTEXT')
await fresh(stream,{scene,query:'能不能替我买？',conversationId})
assert.equal((await detail()).messages[3].modelStatus,'BLOCKED')
const note=await fresh('/api/client/ai/local-turns',{scene,query:'持仓明细',answer:'本地规则记录'})
assert.equal((await fresh(history+'/'+note.conversationId)).messages[1].modelStatus,'LOCAL_ARCHIVE')
assert.equal((await fresh(history)).total,2)
for(const id of [conversationId,note.conversationId]) {
  await api('client',history+'/'+id,null,'GET',404)
  await api('client','/api/client/ai/chat',{scene,query,conversationId:id},'POST',404)
  await api('client',stream,{scene,query,conversationId:id},'POST',404)
}
assert.equal((await detail()).messages.length,4)
console.log('W60 OK: empty profile + stale edit + rollback + card add/remove + SSE + local record + client isolation')
