// Only use the separate node start.mjs --test instance. Creates temporary course users in its database.
import assert from 'node:assert/strict'
import { randomUUID } from 'node:crypto'
const base = 'http://127.0.0.1:5186'
let token
const sessions = []
async function call(path,method='GET',payload,session=token){
  const response = await fetch(base+path,{method,headers:{
    Authorization:'Bearer '+(session||''),'Content-Type':'application/json'
  },body:payload?JSON.stringify(payload):undefined})
  const result = await response.json()
  if (!result.success) throw Error([result.code||response.status,path,result.message].join(' '))
  return result.data
}
async function login(username,password='FundDemo@2026'){
  const data = await call('/api/auth/login','POST',{username,password})
  token=data.token
  sessions.push(token)
  return token
}
const stamp = randomUUID().replaceAll('-','').slice(0,12)
try {
  const username='wm'+stamp
  const newPassword='V3a-'+stamp
  const staff='qa'+stamp
  await assert.rejects(()=>call('/api/me'),/401/)
  await call('/api/auth/register','POST',{username,realName:'验收客户',password:'FundDemo@2026'})
  const first=await login(username)
  const second=await login(username)
  assert.deepEqual((await call('/api/me')).roles,['CLIENT'])
  await assert.rejects(()=>call('/api/me','PATCH',{risk:'稳健型'}),/403/)
  for (const path of ['/fund-api/market','/quant-api/handoff','/api/me/simulations','/api/system/users'])
    await assert.rejects(()=>call(path),/403/)
  await assert.rejects(()=>call('/api/me/password','POST',{oldPassword:'incorrect',newPassword}),/400/)
  await call('/api/me/password','POST',{oldPassword:'FundDemo@2026',newPassword})
  for (const s of [first,second]) await assert.rejects(()=>call('/api/me','GET',null,s),/401/)
  await assert.rejects(()=>login(username))
  await login(username,newPassword)
  await call('/api/me','PATCH',{displayName:'个人昵称',bio:'个人简介'})
  assert.equal((await call('/api/me')).displayName,'个人昵称')
  assert.equal((await call('/api/client/profile/summary')).customerName,'验收客户')
  console.log('注册、会话、权限、实名与昵称验证通过')
  const admin=await login('admin')
  const roles=(await call('/api/system/roles?pageNo=1&pageSize=100')).records
  const role=code=>roles.find(r=>r.roleCode===code).id
  const id=await call('/api/system/users','POST',{username:staff,displayName:'验收研究员',password:newPassword,status:1})
  const route='/api/system/users/'+id
  await call(route+'/roles','POST',{roleIds:[role('RESEARCHER')]})
  const research=await login(staff,newPassword)
  await assert.rejects(()=>call(route+'/roles','POST',{roleIds:[role('CLIENT')]},admin),/未绑定客户档案/)
  assert.deepEqual((await call('/api/me')).roles,['RESEARCHER'])
  const snapshot = await call('/fund-api/market')
  assert.equal(snapshot.funds.length,68)
  assert.equal(snapshot.dates.length,252)
  assert.equal(snapshot.funds.filter(f=>f.type.split('-')[0]==='债券型').length,13)
  const bonds=await call('/api/funds?fundType='+encodeURIComponent('债券型')+'&pageNo=1&pageSize=100')
  assert.equal(bonds.total,13)
  await call('/api/me/watchlist/FUND/5','PUT')
  assert((await call('/api/me/watchlist')).some(f=>f.type==='FUND'&&Number(f.id)===5))
  await call('/api/me/watchlist/FUND/5','DELETE')
  const key='/api/me/simulations/verify'+stamp
  const body={revision:0,name:'保存验收',ids:[1,5,2],weights:null}
  const s=await call(key,'PUT',body)
  assert.equal(s.revision,1)
  assert.deepEqual(s.ids,body.ids)
  await assert.rejects(()=>call(key,'PUT',body),/409/)
  const n=await call(key,'PUT',{...body,revision:1,weights:[30,30,40]})
  assert.deepEqual(n.weights,[30,30,40])
  await assert.rejects(()=>call(key+'?revision=1','DELETE'),/409/)
  await call(key+'?revision=2','DELETE')
  await call(route+'/status','POST',{status:0},admin)
  await assert.rejects(()=>call('/api/me','GET',null,research),/401/)
  console.log('角色绑定、基金分类、自选、组合保存和版本冲突验证通过')
} finally {
  await Promise.allSettled(sessions.map(token=>call('/api/auth/logout','POST',{},token)))
}

