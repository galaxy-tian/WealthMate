// Isolated 5186 test database only. v4-api fixes the origin at http://127.0.0.1:5186.
// Use an unused 95xxxx fund and a dedicated index. Never edit existing sample funds.
import {api,assert} from './v4-api.mjs'

const master='/api/fund-admin', research='/api/research-activity', ingest=research+'/import'
const admin=(path,body,expected=0)=>api('admin',path,body,body?'POST':'GET',expected)
const overview=()=>admin(master+'/overview')
const market=()=>api('research','/fund-api/market')
const history=()=>admin(ingest+'/batches')
const initial=await overview()
const dates=(await market()).dates
assert.equal(dates.length,252,'requires a populated 5186 test database')
const used=new Set(initial.funds.map(f=>f.code))
const code=Array.from({length:10000},(_,i)=>String(950000+i))
  .find(k=>!used.has(k)&&!initial.indices.some(index=>index.code==='QA'+k))
assert.match(code,/^95\d{4}$/)
const index='QA'+code, source='基金管理隔离验收 '+code, day=dates.at(-1)
const fund=async()=> (await overview()).funds.find(f=>f.code===code)
const profile=[code,'隔离验收基金'+code,'混合型-灵活','R3','验收公司'+code,
  '隔离验收基金全称'+code,'测试经理'+code,'2020-01-01','验收托管人','测试基准','2.51','2024-06-28']
const batch=(kind,rows,extra={})=>({kind,source,rows,...extra})
const previewPath=b=>b.kind==='FUND'?master+'/preview':ingest+'/preview'
const commitPath=b=>b.kind==='FUND'?master+'/import':ingest
const preview=b=>admin(previewPath(b),b)
const receipts=[]
async function save(b,expected='ADD',replaced=0) {
  const p=await preview(b)
  assert.equal(p.errors,0,JSON.stringify(p.rows.slice(0,5)))
  assert(p.token)
  assert.equal(p.added+p.updated,b.rows.length)
  assert.deepEqual(p.rows.map(r=>r.action),b.rows.map(()=>expected))
  assert.equal(p.replaced,replaced)
  const result=await admin(commitPath(b),{...b,token:p.token})
  assert.equal(result.rowCount,b.rows.length)
  assert(result.batchNo)
  receipts.push({kind:b.kind,...result})
  return result
}

const create=batch('FUND',[profile],{mode:'create'})
const single=batch('NAV',[[code,dates[0],'1.0000','0']])
for(const [path,body] of [[master+'/overview'],[master+'/preview',create],[master+'/import',create],
    [master+'/status',{code,status:0}],[ingest+'/preview',single],[ingest,single],[ingest+'/batches'],[ingest+'/rejections']]){
  await api('research',path,body,body?'POST':'GET',403)
}
console.log('PASS non-admin rejected for all fund admin and ingestion endpoints')

let created=false
try {
  const mixed=batch('FUND',[profile,['bad','invalid','混合型','R0','公司']])
  assert.deepEqual((await preview(mixed)).rows.map(r=>r.action),['ADD','ERROR'])
  await admin(master+'/import',mixed,400)
  assert.equal(await fund(),undefined,'failed batch must not create any profiles')
  await save(create)
  created=true
  const before=await fund()
  assert.equal(before.days,0)
  assert.equal(before.eligible,false)
  assert.equal(before.status,1)
  assert.equal((await preview(create)).errors,1)
  const changed=[...profile]
  changed[1]+='修订'
  changed[6]='新任经理'+code
  const edit=batch('FUND',[changed],{mode:'edit',version:before.version})
  const draft=await preview(edit)
  await admin(master+'/import',{...edit,source:source+'变更',token:draft.token},409)
  assert.equal((await fund()).name,before.name)
  await save(edit,'UPDATE')
  const revised=await fund()
  assert.equal(revised.name,changed[1])
  assert.equal(revised.managers,changed[6])
  assert.notEqual(revised.version,before.version)
  await admin(master+'/status',{code,status:0,version:before.version},409)
  await admin(master+'/status',{code,status:0,version:revised.version})
  const off=await fund()
  assert.equal(off.status,0)
  assert.equal((await preview(single)).errors,1)
  await admin(master+'/status',{code,status:1,version:off.version})
  assert.equal((await fund()).status,1)
  console.log('PASS profile create, edit, version guard, disable and enable',code)

  const invalid=batch('NAV',[single.rows[0],single.rows[0],[code,'2026-02-30','1','0'],
    [code,dates[1],'-1','0'],[code,dates[2],'1','-100'],[code,dates[3],'NaN','0']])
  const bad=await preview(invalid)
  assert.equal(bad.errors,5)
  assert.equal(bad.rows[0].action,'ADD')
  assert(bad.rows.slice(1).every((r,i)=>r.line===i+2&&r.action==='ERROR'&&r.message))
  await admin(ingest,invalid,400)
  assert.equal((await fund()).days,0)
  assert(!(await history()).some(b=>b.kind==='NAV'&&b.source===source))
  const first=await save(single)
  assert.equal(first.factorBatch,'SYNC-'+first.batchNo)
  const partial=await fund()
  assert.equal(partial.days,1)
  assert.equal(partial.eligible,false)
  assert((await market()).excluded.some(f=>f.code===code&&f.days===1))
  await save(batch('NAV',dates.slice(1).map((d,i)=>[code,d,i%2?'1.00':'1.01',i%2?'-0.990099':'1'])))
  assert.equal((await fund()).days,252)
  assert.equal((await fund()).eligible,true)
  assert.equal((await market()).funds.find(f=>f.code===code).r.length,252)
  console.log('PASS mixed validation, no partial writes, 1 to 252 days and research visibility')

  const indexRow=[index,day,'隔离验收指数','1200','100']
  const quotes=batch('INDEX',[indexRow])
  const stale=await preview(quotes)
  await save(quotes)
  await admin(ingest,{...quotes,token:stale.token},409)
  const old=await preview(quotes)
  await save(batch('INDEX',[[...indexRow.slice(0,3),'1290','100']]),'UPDATE')
  await admin(ingest,{...quotes,token:old.token},409)
  const series=await api('research',research+'/data')
  assert.equal(Number(series.indices.find(r=>r.code===index).pointValue),1290)

  const disclosures=()=>api('research',research+'/disclosures/'+before.id)
  const holding=(d,k,p)=>[code,d,k,'验收证券'+k,'股票',p,'2000']
  const holdings=batch('HOLDING',[holding(day,'000011','60'),holding(day,'000022','30'),holding(dates[0],'000033','20')])
  assert.equal((await preview(batch('HOLDING',[holding(day,'000011','70'),holding(day,'000022','40')]))).errors,1)
  await save(holdings)
  await save(batch('HOLDING',[holding(day,'000044','50')]),'REPLACE',2)
  assert.deepEqual((await disclosures()).holdings.map(h=>h.code).sort(),['000033','000044'])
  await save(batch('INDUSTRY',[[code,day,'制造业','35'],[code,day,'金融业','40']]))
  await save(batch('INDUSTRY',[[code,day,'信息技术','90']]),'REPLACE',2)
  await save(batch('ANNOUNCEMENT',[[code,day,'验收公告','旧正文']]))
  await save(batch('ANNOUNCEMENT',[[code,day,'验收公告','新正文']]),'UPDATE')
  const details=await disclosures()
  assert.deepEqual(details.industries.map(r=>r.name),['信息技术'])
  assert.deepEqual(details.announcements.map(r=>r.content),['新正文'])
  const updated=await fund()
  assert.deepEqual([updated.holdings,updated.industries,updated.announcements],[2,1,1])
  const log=(await history()).filter(b=>b.source===source)
  assert.equal(log.length,receipts.length,'preview and failed imports must not create batch receipts')
  for(const receipt of receipts){
    const item=log.find(b=>b.batchNo===receipt.batchNo)
    assert(item&&item.createdAt&&item.fromDay&&item.toDay)
    assert.equal(item.operator,'admin')
    assert.equal(item.kind,receipt.kind)
    assert.equal(Number(item.rowCount),receipt.rowCount)
    if(item.kind==='NAV'){
      assert.equal(item.factorBatch,receipt.factorBatch)
      assert.equal(item.factorState,'SUCCESS')
    }
  }
  console.log('PASS stale snapshot guard, report replacement, all five data types and successful batch journal')
}finally{
  if(created){
    const own=await fund()
    if(own?.status===1)await admin(master+'/status',{code,status:0,version:own.version})
  }
}
