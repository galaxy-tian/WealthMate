// Run after v4-valuation.mjs. Confirm daily billing writes a single uncharged accrual per account/day.
import {assert,api} from './v4-api.mjs'
const path='/api/operation/advice-billing'
const close='/api/operation/valuation'
const a=(url,body)=>api('admin',url,body)
const {latest:day}=await a(close)
const accountId=1
const preview=()=>a(path+'/preview',{accountId,day})
const account=()=>api('client','/api/client/assets/summary')
const initial=await account()
assert.equal(initial.assetDate,day)
const prior=await preview()
const close1=await a(close,{date:day})
const bill=await preview()
const row=bill.days.find(x=>x.day===day)
assert.equal(row?.saved,true,JSON.stringify(close1.issues))
assert.equal(row.sourceMode,'CLOSE')
assert.ok(Number.isInteger(row.ruleRevision))
assert.ok(row.runId>0)
const year=Number(day.slice(0,4))
const days=(Date.UTC(year+1,0,1)-Date.UTC(year,0,1))/86400000
assert.ok(Math.abs(Number(row.base)*Number(bill.rate)/days-Number(row.accrued))<1e-11)
assert.equal(Number(prior.cash),Number(bill.cash))
await a(close,{date:day})
const repeated=await preview()
assert.equal(repeated.days.filter(x=>x.day===day).length,1)
assert.deepEqual(repeated.days.at(-1),row)
assert.equal((await account()).totalAsset,initial.totalAsset)
await api('client',path+'/accrue',{accountId,day,expectedFee:0},'POST',403)
if(repeated.state==='MISSING'){
  await api('admin',path+'/collect',{accountId,day,expectedFee:0},'POST',409)
  assert.equal((await account()).totalAsset,initial.totalAsset)
}
console.log('W45 OK: accrual retained on repeated close; no debit',JSON.stringify({day,run:row.runId,revision:row.ruleRevision,state:repeated.state}))
