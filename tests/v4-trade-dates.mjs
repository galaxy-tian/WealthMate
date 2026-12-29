// Isolated test instance only. Run after v4-valuation.mjs and v4-billing.mjs.
import {api,assert} from './v4-api.mjs'
import {createHash} from 'node:crypto'
import {readFileSync} from 'node:fs'
import {execFileSync} from 'node:child_process'
import {tmpdir} from 'node:os'
import {join} from 'node:path'
const key='WealthMate-V5-'+createHash('sha256').update(process.cwd()).digest('hex').slice(0,12)+'-test'+(process.env.WM_TEST_RUN?'-'+process.env.WM_TEST_RUN:'')
const config=JSON.parse(readFileSync(join(tmpdir(),key,'local.json'),'utf8'))
function query(sql){
  assert.match(sql,/^SELECT /)
  return execFileSync(process.env.MYSQL_BIN?join(process.env.MYSQL_BIN,process.platform==='win32'?'mysql.exe':'mysql'):'mysql',['-u','root','-h','127.0.0.1','-P','33732','-N','-B','-D','advisor_unified_v3','--default-character-set=utf8mb4','-e',sql],
    {encoding:'utf8',windowsHide:true,env:{...process.env,MYSQL_PWD:config.root}}).trim()
}
const tr=(p,b)=>api('trader','/api/'+p,b)
assert.equal(query('SELECT @@port'), '33732')
const money=x=>Math.round(Number(x)*100)
const status=await api('admin','/api/operation/valuation')
const day=status.businessDay
assert.ok(day>'2026-12-16' && day===status.latest,JSON.stringify(status))
assert.equal(query('SELECT business_day FROM wm_business_day WHERE id=1'),day)
assert.equal((await tr('operation/funding')).clock.date,day)

// Fund 5 is held at different weights by the isolated product 6 accounts. Choose an approved
// weight between their actual ratios so one must buy and another must sell the very same fund.
const productId=6
const standard=(await tr('portfolio-products/6/funds')).map(h=>({fundId:h.fundId,weight:Number(h.targetWeight)}))
const prices=query("SELECT a.id, p.market_value, a.total_asset, a.available_cash FROM account_position p JOIN wealth_account a ON a.id=p.wealth_account_id WHERE a.product_id=6 AND p.fund_id=5 ORDER BY a.id")
const positions=prices.split('\n').map(r=>r.split('\t').map(Number))
const ratios=positions.map(([,value,total])=>value/total)
const average=Number(((Math.min(...ratios)+Math.max(...ratios))/2).toFixed(6))
const delta=average-standard.find(h=>h.fundId===5).weight
const targets=standard.map(h=>({...h,weight:Number((h.weight+(h.fundId===5?delta:h.fundId===31?-delta:0)).toFixed(6))}))
async function batch(weights) {
  const {taskId}=await tr('rebalance-tasks',{productId,taskName:'逐户调仓校验'+Date.now(),triggerReason:'实际持仓与标准持仓方向不一致',targets:weights})
  const path='rebalance-tasks/'+taskId
  await tr(path+'/submit',{opinion:'提交核对'})
  const detail=await tr(path)
  assert.equal(detail.accountScreening.businessDay,day)
  await api('admin','/api/'+path+'/approve',{revision:detail.revision,opinion:'逐户核对资产与费用'})
  const orders=await tr(path+'/generate-orders',{})
  const count=query("SELECT COUNT(*) FROM trade_order_item i JOIN trade_order o ON o.id=i.order_id WHERE o.task_id="+taskId+" AND (i.amount<=0 OR i.amount<>ROUND(i.amount,2))")
  assert.equal(count,'0')
  return {taskId,orders,detail}
}
const mixed=await batch(targets)
const directions=new Set()
let sumBuy=0,sumSell=0,sumFees=0
for (const account of mixed.detail.accountScreening.matched) {
  const [id,held,total,cash]=positions.find(([id])=>id===account.wealthAccountId)
  const plan=account.plannedTrades
  const amount=plan.find(x=>x.fund.startsWith(query('SELECT fund_code FROM ua_fund WHERE id=5')+' '))
  assert.ok(amount)
  assert.equal(money(amount.current),money(held))
  const expected=money(amount.target)-money(held)
  assert.equal(amount.side,expected>0?'BUY':'SELL')
  assert.ok(Math.abs(money(amount.amount)-Math.abs(expected))<=1)
  assert.ok(Math.abs(money(amount.target)-money((account.allocatable-account.estimatedFee)*average))<=2)
  assert.ok(account.allocatable<=total+1e-5)
  directions.add(amount.side)
  const order=mixed.orders.find(o=>o.wealthAccountId===id)
  const actual=query("SELECT direction,amount FROM trade_order_item WHERE fund_id=5 AND order_id="+order.orderId).split('\t')
  assert.equal(actual[0],amount.side)
  assert.equal(money(actual[1]),money(amount.amount))
  const totalBy=dir=>plan.filter(x=>x.side===dir).reduce((n,x)=>n+money(x.amount),0)
  assert.ok(totalBy('BUY')+money(account.estimatedFee)<=totalBy('SELL')+Math.floor(cash*100+1e-5))
  sumBuy+=totalBy('BUY')
  sumSell+=totalBy('SELL')
  sumFees+=money(account.estimatedFee)
}
assert.equal(directions.size,2)
assert.equal(mixed.detail.details.find(x=>x.fundId===5).tradeDirection,'MIXED')
assert.equal(money(mixed.detail.estimatedBuyAmount),sumBuy)
assert.equal(money(mixed.detail.estimatedSellAmount),sumSell)
assert.equal(money(mixed.detail.estimatedFee),sumFees)

// An unchanged product model still needs orders if actual holdings have drifted.
const same=await batch(standard)
const account=same.detail.accountScreening.matched.find(a=>a.plannedTrades.every(x=>x.side==='BUY'))
assert.ok(account)
const id=account.wealthAccountId
const orderId=same.orders.find(o=>o.wealthAccountId===id).orderId
const oldId=mixed.orders.find(o=>o.wealthAccountId===id).orderId
const snapshots=()=>query("SELECT asset_date,total_asset,available_amount,frozen_amount,market_value,daily_income,accumulated_income FROM wealth_account_asset WHERE account_id="+id+" AND asset_date<'"+day+"' ORDER BY asset_date")
const prior=snapshots()
assert.ok(prior.length)
await tr('trade-orders/'+orderId+'/submit',{})
assert.equal(snapshots(),prior)
const pending=await api('trader','/api/trade-orders/'+oldId+'/submit',{},'POST',409)
assert.match(JSON.stringify(pending),/在途委托/)
const order=await tr('trade-orders/'+orderId)
assert.equal(order.schedule.tradeDate,day)
const actualConfirmDate=order.schedule.confirmDate
assert.ok(actualConfirmDate>day)
const confirm={orderId,result:'SUCCESS',actualConfirmDate}
const sentState=query("SELECT total_asset,available_amount,frozen_amount FROM wealth_account_asset WHERE account_id="+id+" AND asset_date='"+day+"'")
await tr('trades/settlements/confirm',confirm)
await tr('trades/settlements/confirm',confirm)
assert.equal(snapshots(),prior)
assert.equal(query("SELECT total_asset,available_amount,frozen_amount FROM wealth_account_asset WHERE account_id="+id+" AND asset_date='"+day+"'"),sentState)
assert.equal(query('SELECT MAX(asset_date) FROM wealth_account_asset WHERE account_id='+id),actualConfirmDate)
assert.equal(query("SELECT DISTINCT DATE(flow_time) FROM transaction_flow WHERE trade_order_id="+orderId+" AND flow_type<>'STAGE_HOLD'"),actualConfirmDate)
assert.equal(query('SELECT DISTINCT fee_date FROM fee_detail WHERE trade_order_id='+orderId),actualConfirmDate)
await api('trader','/api/trade-orders/'+oldId+'/submit',{},'POST',409)

// A late settlement with a date older than the account snapshot must roll back completely.
const c=(path,body)=>api('client','/api/client/'+path,body)
const owner=(await c('profile/summary')).customerId
const list=await api('client','/api/wealth-accounts?customerId='+owner+'&pageSize=100&pageNo=1')
const sample=list.records.filter(a=>a.productName?.startsWith('富伴 · 均衡优选')).sort((a,b)=>b.productId-a.productId)[0]
assert.ok(sample)
const data={productId:sample.productId,accountId:sample.wealthAccountId,amount:500}
const preview=await c('purchases/preview',data)
assert.equal(preview.schedule.tradeDate,day)
const purchase=key=>c('purchases',{...data,ruleRevision:preview.ruleRevision,clientRequestId:'date-'+key+'-'+Date.now()})
const early=await purchase('early')
const later=await purchase('later')
const saved={orderId:later.orderId,actualConfirmDate:preview.schedule.confirmDate,result:'SUCCESS'}
assert.ok(saved.actualConfirmDate>day)
await tr('trades/settlements/confirm',saved)
const state=()=>query('SELECT asset_date,total_asset,frozen_amount,available_amount FROM wealth_account_asset WHERE account_id='+data.accountId+' ORDER BY asset_date')
const before=state()
const late=await api('trader','/api/trades/settlements/confirm',{orderId:early.orderId,result:'SUCCESS',actualConfirmDate:day},'POST',409)
assert.match(JSON.stringify(late),/不能覆盖历史/)
assert.equal(state(),before)
assert.equal(query('SELECT COUNT(*) FROM trade_channel_confirmation WHERE order_id='+early.orderId),'0')
assert.equal((await tr('trade-orders/'+early.orderId)).status,'SUBMITTED')
await c('orders/'+early.orderId+'/cancel',{})
assert.equal(query("SELECT DISTINCT DATE(flow_time) FROM transaction_flow WHERE trade_order_id="+early.orderId+" AND flow_type='BUY_RELEASE'"),saved.actualConfirmDate)
assert.equal(state().split('\n').slice(0,-1).join('\n'),before.split('\n').slice(0,-1).join('\n'))
console.log('V4 trade dates OK',JSON.stringify({day,actualConfirmDate,mixed:mixed.taskId,matched:mixed.orders.length,orderId,late:early.orderId}))
