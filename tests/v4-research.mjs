// V4 isolated test database only. Create an independent researcher, test cross-role review and disable this test user.
import assert from 'node:assert/strict'
const origin='http://127.0.0.1:5186', path='/api/research-activity'
const password='FundDemo@2026', stamp=String(Date.now()).slice(-10)
const tokens=[]
async function api(token,p='',b,m=b?'POST':'GET'){
 const r=await fetch(origin+p,{method:m,headers:{Authorization:'Bearer '+(token||''),'Content-Type':'application/json'},body:b?JSON.stringify(b):undefined})
 const res=await r.json()
 if(!res.success) throw Error(p+' '+res.code+' '+res.message)
 return res.data
}
async function login(username){
 const t=(await api('', '/api/auth/login',{username,password})).token
 tokens.push(t);return t
}
const admin=await login('admin'),peer=await login('research'),client=await login('client')
const roles=(await api(admin,'/api/system/roles?pageNo=1&pageSize=100')).records
const username='rs'+stamp
const uid=await api(admin,'/api/system/users',{username,displayName:'联调研究员'+stamp,password,status:1})
const user='/api/system/users/'+uid
try{
 await api(admin,user+'/roles',{roleIds:[roles.find(r=>r.roleCode==='RESEARCHER').id]})
 const a=await login(username)
 const b=await login(username)
 const prefs={target:'长期成长',range:'126',scope:'最新讨论',interest:'指数',focus:'混合型',tickers:'隐藏'}
 await api(a,'/api/me',prefs,'PATCH')
 const prefsAfter=await api(b,'/api/me')
 for(const [k,v] of Object.entries(prefs)) assert.equal(prefsAfter[k],v)
 const market=await api(a,'/fund-api/market')
 assert.equal(market.dates.length,252)
 assert.equal(market.funds.length+market.excluded.length,market.activeCount)
 const ids=market.funds.slice(0,2).map(x=>x.id)
 await assert.rejects(api(client,path),/403/)
 await assert.rejects(api(a,path+'/review'),/403/)
 await assert.rejects(api(a,path+'/import',{kind:'NAV',source:'test',rows:[]}),/403/)
 await assert.rejects(api(admin,path+'/import',{kind:'INDEX',source:'test',rows:[['V4QA','2026-12-15','测试回滚','1','20'],['V4QA','2026-12-15','测试回滚','1','20']]}),/400/)
 assert.ok(!(await api(a,path+'/data')).indices.some(r=>r.code==='V4QA'))
 assert.ok(Array.isArray((await api(a,path+'/disclosures/'+ids[0])).holdings))
 await api(a,path+'/history/filter',{name:'短债',period:252,count:0,filter:{q:'短债'}})
 await api(a,path+'/history/comparison',{name:'对比'+stamp,period:63,ids,snapshot:ids.map(id=>({id,dd:1,ret:1,score:0,vol:0}))})
 await api(a,path+'/history/recent',{id:ids[0]})
 const history=await api(b,path)
 assert.equal(history.filters[0].filter.q,'短债')
 assert.deepEqual(history.comparisons[0].ids,ids)
 assert.deepEqual(history.recent,[ids[0]])
 await assert.rejects(api(peer,path+'/history/filter/'+history.filters[0].key,null,'DELETE'),/400/)
 await api(a,path+'/history/filter/'+history.filters[0].key,null,'DELETE')
 assert.equal((await api(b,path)).filters.length,0)
 const post={title:'协作验收'+stamp,body:'研究讨论',cat:'研究问答',labels:'验证',draft:true}
 const k=await api(a,path+'/community/post',post)
 assert.ok(!(await api(peer,path)).notes.some(p=>p.key===k))
 const publish={...post,draft:false,key:k}
 await assert.rejects(api(peer,path+'/community/post',publish),/400/)
 await api(a,path+'/community/post',publish)
 await api(peer,path+'/community/comment',{key:k,text:'回复'})
 await api(peer,path+'/community/follow',{key:uid,enabled:true})
 await api(peer,path+'/community/like',{key:k,enabled:true})
 await api(peer,path+'/community/like',{key:k,enabled:true})
 const current=await api(b,path)
 assert.equal(current.notes.find(p=>p.key===k).likes,1)
 assert.ok(current.comments.some(c=>c.key===k && c.text==='回复'))
 assert.ok((await api(peer,path)).following.includes(uid))
 await api(peer,path+'/community/follow',{key:uid,enabled:false})
 await api(peer,path+'/community/like',{key:k,enabled:false})
 await api(a,path+'/community/post',{...post,key:k})
 const draft={title:'联调简报'+stamp,memo:'使用真实基金清单进行验收。',period:252,ids}
 const revision=await api(a,path+'/briefs/draft',draft)
 assert.equal((await api(b,path)).draft.memo,draft.memo)
 await assert.rejects(api(b,path+'/briefs/draft',draft),/409/)
 const record=await api(a,path+'/briefs/submit',{...draft,revision,asof:market.asOf,snapshot:'测试简报正文与基金来源　'+ids.join('、')+'　'+draft.memo})
 assert.ok((await api(admin,path+'/review')).some(x=>Number(x.id)===record))
 const verdict={note:'通过验收',result:'验收通过'}
 await assert.rejects(api(peer,path+'/review/'+record,verdict),/403/)
 await api(admin,path+'/review/'+record,verdict)
 await assert.rejects(api(admin,path+'/review/'+record,verdict),/409/)
 assert.equal((await api(b,path)).reports[0].review.note,'通过验收')
 console.log('S2/S7 OK: market, private workspace, cross-user discussion, batch rollback, brief review')
}finally{
 await api(admin,user+'/status',{status:0})
 await Promise.allSettled(tokens.map(t=>api(t,'/api/auth/logout',{})))
}
