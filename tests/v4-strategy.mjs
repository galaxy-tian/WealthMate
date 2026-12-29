
// Only against the isolated local gateway. One tagged backtest and no changes to source holdings.
import {assert,api} from './v4-api.mjs'
const read=(path,body)=>api('research','/api/'+path,body)
const trade=(path,body)=>api('trader','/api/'+path,body)
const profiles=await read('style-profiles?pageNo=1&pageSize=200')
assert(profiles.records.length>10)
assert.equal(profiles.records.length,profiles.total)
const market=await api('research','/fund-api/market')
const group=new Map(market.funds.map(f=>[f.id,f.type]))
for (const p of profiles.records) {
  assert.equal(p.comprehensiveScore,p.balancedScore)
  assert(p.peerRanking>=1)
  if (market.excluded.length===0) {
    const higher=profiles.records.filter(x=>group.get(p.fundId)===group.get(x.fundId)&&x.balancedScore>p.balancedScore)
    assert.equal(p.peerRanking,1+higher.length)
  }
}
const profile=profiles.records[0]
assert.deepEqual(await read('funds/'+profile.fundId+'/style-profile'),profile)
console.log('S2 PASS | fund detail, style overview and same-type ranking',profiles.total)
const id=1
const strategy='strategies/'+id+'/'
const pos=await trade(strategy+'current-holdings')
assert.equal(pos.sourceType,'REAL_PRODUCT')
assert(pos.holdings.length>0&&pos.totalAsset>0&&pos.snapshotDate)
const empty='strategies/17/'
const missing=await trade(empty+'current-holdings')
assert.equal(missing.sourceType,'UNAVAILABLE')
assert.equal(missing.totalAsset,null)
assert.equal(missing.holdings.length,0)
assert.equal((await trade(empty+'weight-deviation')).riskStatus,'UNAVAILABLE')
assert.equal((await trade(empty+'rebalance-suggestion',{})).trades.length,0)
await api('trader','/api/'+empty+'rebalance-tasks',{},'POST',409)
await api('trader','/api/'+strategy+'rebalance-tasks',{totalAsset:100},'POST',409)
console.log('S3 W37 PASS | sourced positions, absent positions and blocked live orders')
const perf=await trade(strategy+'performance')
const latest=perf.at(-1)
const metrics=(await trade(strategy+'monitor')).returnMetrics
assert.equal(metrics.asOf,latest.performanceDate)
assert.equal(metrics.dailyReturn,latest.dailyReturn)
assert.equal(metrics.cumulativeReturn,latest.cumulativeReturn)
assert.ok(Math.abs(metrics.return1m-(latest.navValue/perf.at(-22).navValue-1))<1e-7)
const missingPerf=(await trade(empty+'monitor')).returnMetrics
if(!(await trade(empty+'performance')).length) {
  assert.equal(missingPerf.asOf,null)
  assert.equal(missingPerf.dailyReturn,null)
}
console.log('S3 W38 PASS | daily, cumulative and 21-observation returns',metrics.asOf)
const params={startDate:'2026-11-02',endDate:'2026-12-14',backtestName:'V4验收_'+Date.now(),executeNow:true}
await api('trader','/api/'+strategy+'backtests',{...params,benchmarkType:'CSI300'},'POST',400)
const result=await trade(strategy+'backtests',{...params,benchmarkType:'BALANCED_BENCHMARK'})
assert.equal(result.status,'SUCCESS',result.errorMessage)
const nav=await trade('backtests/'+result.backtestId+'/nav')
assert.equal(nav.length,result.navCount)
assert(nav.length>20)
assert.equal(nav[0].benchmarkNav,1)
assert(nav[0].navValue<1&&nav[0].cumulativeReturn<0,'first day accounts for execution costs')
assert.equal(market.excluded.length,0,'run against full market snapshot, before partial NAV imports')
let expected=1
for (let day of nav.slice(1)) {
  const i=market.dates.indexOf(day.navDate)
  assert(i>0,day.navDate)
  const mean=market.funds.reduce((sum,f)=>sum+f.r[i],0)/market.funds.length
  expected*=1+mean/100
  assert.ok(Math.abs(expected-day.benchmarkNav)<1e-6,day.navDate+' '+day.benchmarkNav+' '+expected)
}
console.log('S3 W36 PASS | benchmark reconciled against research market',nav.length,'NAV samples')
