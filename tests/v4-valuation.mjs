// Only uses the isolated 5186 service. Run AFTER the fixed-date transaction scenarios.
// Adds an explicitly labelled course NAV batch and exercises a corrected, no-trade close.
import {assert,api} from './v4-api.mjs'
const a=(path,body)=>api('admin',path,body)
const c=(path,body)=>api('client',path,body)
const path='/api/operation/valuation'
const profile=await c('/api/client/profile/summary')
const owner=profile.customerId
const summary=()=>c('/api/client/assets/summary')
const accounts=(await c('/api/wealth-accounts?customerId='+owner+'&pageSize=100&pageNo=1')).records
const candidates=accounts.filter(row=>['ACTIVE','OPEN'].includes(row.status))
const first=candidates.find(x=>x.wealthAccountId===1) || candidates.at(-1)
assert.ok(first)
const accountId=first.wealthAccountId
const holdings=()=>c('/api/wealth-accounts/'+accountId+'/positions')
const before=(await holdings()).filter(x=>Number(x.shareAmount)>0)
assert.ok(before.length)
const market=await api('research','/fund-api/market')
const funds=market.funds
const status=await a(path)
const last=[status.latest,status.latestProduct].filter(Boolean).sort().at(-1)
const d=new Date(last+'T00:00:00Z')
do { d.setUTCDate(d.getUTCDate()+1) } while([0,6].includes(d.getUTCDay()))
const previousClose=status.history.find(x=>x.date===status.latest)
const date=previousClose?status.latest:[status.latestAccount,d.toISOString().slice(0,10)].filter(Boolean).sort().at(-1)
assert.ok(date<=new Intl.DateTimeFormat('sv-SE',{timeZone:'Asia/Shanghai'}).format(new Date()),'测试库已无可用的后续历史净值日')
const dateStart=date.slice(0,7)+'-01'
const importQuotes=rows=>a('/api/research-activity/import',{kind:'NAV',source:'隔离验收 · '+date,rows})
// New handoffs have a 1.0 opening NAV. Supply the isolated test book with comparable base-date prices.
if(status.latestProduct && status.latestProduct>status.latest){
  await importQuotes(funds.map(x=>[x.code,status.latestProduct,Number(x.latestNav).toFixed(8),'0']))
}
const quotes=funds.map(x=>[x.code,date,(Number(x.latestNav)*1.001).toFixed(8),'0.100000'])
const ticker=before[0].fundCode
const missing=quotes.find(q=>q[0]===ticker)
assert.ok(missing,'缺失基金代码 '+ticker)
const initial=await summary()
await api('client',path,{date},'POST',403)
await api('research',path,{date},'POST',403)
let skipped
if(!previousClose){
  await importQuotes(quotes.filter(x=>x[0]!==ticker))
  const partial=await a(path,{date})
  assert.ok(partial.issues.some(x=>x.includes('账户 '+accountId+' ·')&&x.includes(ticker)),JSON.stringify(partial.issues))
  const unchanged=(await holdings()).find(x=>x.fundCode===ticker)
  assert.equal(unchanged.marketValue,before[0].marketValue)
  const afterPartial=await summary()
  assert.ok(afterPartial.assetDate!==date)
  skipped=partial.issues.length
  await importQuotes([missing])
} else {
  await importQuotes(quotes)
}
const complete=await a(path,{date})
const op=p=>api('trader','/api/strategies/1/'+p)
const series=await op('performance')
const monitor=await op('monitor')
assert.equal(monitor.returnMetrics.asOf,date)
assert.equal(series.at(-1).performanceDate,date)
assert.equal(monitor.returnMetrics.dailyReturn,series.at(-1).dailyReturn)
assert(monitor.backtest?.id)
const window=series.slice(-253)
let peak=0,maxDD=0
for(const row of window){peak=Math.max(peak,row.navValue);maxDD=Math.max(maxDD,1-row.navValue/peak)}
assert(Math.abs(maxDD-monitor.riskMetrics.maxDrawdown)<1e-6)
assert.equal((await api('trader','/api/strategies/13/monitor')).returnMetrics.asOf,date)
const repeat=await a(path,{date})
assert.deepEqual(await op('performance'),series)
assert.equal(repeat.accounts,0)
assert.equal(repeat.products,0)
assert.equal(Number(repeat.marketChange),0)
const after=await summary()
assert.equal(after.assetDate,date,JSON.stringify(complete.issues))
assert.equal(after.coveredAccounts,after.accountCount)
assert.equal(after.balances.length,after.accountCount)
assert.ok(after.balances.every(a=>a.date===date))
assert.ok(Math.abs(after.balances.reduce((sum,a)=>sum+Number(a.total),0)-Number(after.totalAsset))<0.00001)
const accrual=async()=> (await a('/api/operation/advice-billing/preview',{accountId,day:date})).days.find(x=>x.day===date)
const beforeCharge=await accrual()
assert.equal(beforeCharge.sourceMode,'CLOSE')
assert.ok(beforeCharge.saved)
const afterLots=await holdings()
for(const old of before) {
  const found=afterLots.find(l=>l.fundCode===old.fundCode)
  const nav=Number(quotes.find(q=>q[0]===old.fundCode)?.[2])
  assert.equal(Number(found.shareAmount),Number(old.shareAmount))
  assert.ok(Math.abs(Number(found.marketValue) - Number(old.shareAmount)*nav)<0.00001)
}
const source=await a(path+'/products/'+first.productId+'/source')
assert.ok(source.firstNav>0 && source.runId && source.lastDate===date)
const parts=await a(path+'/products/'+first.productId+'/contributions')
assert.ok(parts.length>0 && parts.every(row=>row.navDate===date && Number.isFinite(row.contribution)))
const recommendations=await c('/api/client/recommendations')
assert.ok(recommendations.listedCount>=recommendations.records.length)
assert.ok(recommendations.records.every(x=>x.status==='LISTED'))
const inputs={customerId:owner,accountId,reportType:'MONTHLY',periodStart:dateStart,periodEnd:date,publishAfterGenerate:true}
const generate=body=>c('/api/client-reports/generate',body)
await api('client','/api/client-reports/generate',{...inputs,customerId:owner+1},'POST',403)
const items=(await c('/api/client/reports?reportType=MONTHLY&pageNo=1&pageSize=100')).records
for(const item of items) {
  if(item.reportPeriod!==date.slice(0,7).replace('-',''))continue
  const old=await c('/api/client/reports/'+item.reportId)
  if(old.accountId===accountId){inputs.reviseReportId=old.reportId;break}
}
const {reportId}=await generate(inputs)
delete inputs.reviseReportId
assert.equal((await generate(inputs)).reportId,reportId)
const report=await c('/api/client/reports/'+reportId)
assert.equal(report.accountId,accountId)
assert.equal(report.generatedBy,'本人申请')
assert.equal(report.viewCount,1)
assert.equal(report.curves.at(-1).date,date)
assert.equal(report.curves.at(-1).assetValue,report.assetSummary.closingAsset)
assert.ok(report.positions.every(row=>row.productId===first.productId))
assert.ok(report.curves.every(row=>row.benchmarkReturn==null))
const reportMessages=async id=>(await c('/api/client/messages')).filter(m=>m.relatedType==='REPORT' && m.relatedId===id)
assert.equal((await reportMessages(reportId)).length,1)
const corrected=[ticker,date,(Number(missing[2])+0.001).toFixed(8),'0.2']
await importQuotes([corrected])
const changed=await a(path,{date})
assert.ok(changed.accounts>0)
const day2=await summary()
assert.ok(Number(day2.totalAsset)>Number(after.totalAsset))
assert.equal((await a(path,{date})).accounts,0)
const revisedCharge=await accrual()
assert.equal(revisedCharge.runId,changed.runId)
assert.ok(revisedCharge.base>beforeCharge.base)
assert.ok(revisedCharge.runId!==beforeCharge.runId)
const revision=await generate({...inputs,reviseReportId:reportId})
assert.notEqual(revision.reportId,reportId)
const second=await c('/api/client/reports/'+revision.reportId)
assert.equal(second.dataVersion,report.dataVersion+1)
const increase=Number(second.assetSummary.closingAsset)-Number(report.assetSummary.closingAsset)
assert.ok(Math.abs(increase - Number(before[0].shareAmount)*0.001)<0.00001)
assert.equal((await c('/api/client/reports/'+reportId)).assetSummary.closingAsset,report.assetSummary.closingAsset)
assert.equal((await reportMessages(revision.reportId)).length,1)
const dayIncome=await c('/api/client/income-details?startDate='+date+'&endDate='+date+'&incomeType=NAV_REVALUE&pageSize=100')
assert.ok(dayIncome.total>0)
const quarterly={...inputs,reportType:'QUARTERLY',periodStart:date}
const qReports=(await c('/api/client/reports?reportType=QUARTERLY&pageNo=1&pageSize=100')).records
for(const item of qReports){
  const previous=await c('/api/client/reports/'+item.reportId)
  if(previous.accountId===accountId && previous.periodStart.slice(0,4)===date.slice(0,4)
      && Math.ceil(Number(previous.periodStart.slice(5,7))/3)===Math.ceil(Number(date.slice(5,7))/3)){
    quarterly.reviseReportId=previous.reportId;break
  }
}
const noActivity=await generate(quarterly)
const dailyStatement=await c('/api/client/reports/'+noActivity.reportId)
assert.equal(dailyStatement.trades.length,0)
assert.equal(dailyStatement.fees.length,0)
assert.match(dailyStatement.summary,/已计提未扣收投顾费/)
console.log('V4 close OK',JSON.stringify({date,accounts:after.accountCount,from:initial.assetDate,missing:skipped,
  corrected:changed.accounts,reportId,version:revision.reportId,noActivity:noActivity.reportId,
  matches:recommendations.records.length,navIncome:dayIncome.total}))

