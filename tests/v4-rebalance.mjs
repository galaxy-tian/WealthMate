// Runs only against node start.mjs --test. No order or message is created for the client demo user.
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
const owner=Number((await api('client','/api/client/profile/summary')).customerId)
assert.ok(Number.isSafeInteger(owner)&&owner>0)
assert.equal(query('SELECT @@port'), '33732')
const singleId=12,batchProduct=6,singleProduct=7
assert.equal(query('SELECT COUNT(*) FROM wealth_account WHERE product_id IN (6,7) AND (customer_id IS NULL OR customer_id='+owner+')'),'0')
assert.equal(query('SELECT product_id FROM wealth_account WHERE id=12'),'7')
async function run(single){
  let taskId,planId
  if(single){
    const dev=await tr('wealth-accounts/'+singleId+'/deviation-analysis',{})
    const buyer=dev.deviations.find(row=>row.adjustmentDirection==='BUY' && row.adjustmentAmount>=200)
    assert.ok(buyer)
    const limits=dev.deviations.filter(d=>['BUY','SELL'].includes(d.adjustmentDirection)).map(d=>({
      fundId:d.fundId,direction:d.adjustmentDirection,quantity:d.fundId===buyer.fundId?200:0
    }))
    planId=(await tr('account-rebalances',{accountId:singleId,productId:singleProduct,rebalanceReason:'单户调仓联调',limits})).accountRebalanceId
    taskId=(await tr('account-rebalances/'+planId)).approvalTaskId
  }else{
    const holdings=await tr('portfolio-products/'+batchProduct+'/funds')
    const targets=holdings.map((h,i)=>({fundId:h.fundId,weight:Number((Number(h.targetWeight)+(i===0?0.001:i===1?-0.001:0)).toFixed(6))}))
    taskId=(await tr('rebalance-tasks',{productId:batchProduct,taskName:'分组调仓联调'+Date.now(),triggerReason:'小额偏离验收',targets})).taskId
    await tr('rebalance-tasks/'+taskId+'/submit',{opinion:'提交调仓审批'})
  }
  assert.ok(Number.isSafeInteger(taskId)&&taskId>0)
  const task='rebalance-tasks/'+taskId
  const source=single?'account-rebalances/'+planId:task
  const review={revision:(await tr(task)).revision,opinion:'验收复核'}
  const orders=()=>tr(task+'/trade-orders')
  const generate=()=>tr(source+'/generate-orders',{})
  await assert.rejects(generate)
  await assert.rejects(tr(task+'/approve',review))
  await api('admin','/api/'+task+'/approve',review)
  assert.equal((await orders()).length,0,'approval alone must not trade')
  if(single){
    await assert.rejects(generate)
    await tr(source+'/confirm',{opinion:'核对通过'})
  }
  const [a,b]=await Promise.all([generate(),generate()])
  const ids=list=>list.map(r=>r.orderId).sort((x,y)=>x-y)
  assert.deepEqual(ids(a),ids(b))
  assert.deepEqual(ids(a),ids(await orders()))
  assert.ok(single?a.length===1:a.length>1)
  assert(a.every(o=>o.orderType===(single?'ACCOUNT_REBALANCE':'REBALANCE')))
  const orderId=a.at(-1).orderId
  assert.ok(Number.isSafeInteger(orderId)&&orderId>0)
  const msg="SELECT COUNT(*) FROM client_message m JOIN trade_order o ON o.id=m.related_id JOIN wealth_account a ON o.wealth_account_id=a.id AND a.customer_id=m.customer_id WHERE m.category='REBALANCE' AND m.related_type='ORDER' AND o.task_id="+taskId
  assert.equal(Number(query(msg)),a.length)
  const amountCheck="SELECT COUNT(*) FROM trade_order_item i JOIN trade_order o ON i.order_id=o.id WHERE i.amount<>ROUND(i.amount,2) AND o.task_id="+taskId
  assert.equal(query(amountCheck),'0','制单金额单位应为分')
  const order='trade-orders/'+orderId
  await tr(order+'/submit',{})
  await tr(order+'/submit',{})
  const submitted=await tr(order)
  assert.equal(submitted.status,'SUBMITTED')
  assert.equal(submitted.schedule.tradeDate, '2026-12-16', '调仓应沿用联合验收的交易日')
  const confirm={orderId,result:'SUCCESS',actualConfirmDate:submitted.schedule.confirmDate}
  await tr('trades/settlements/confirm',confirm)
  await tr('trades/settlements/confirm',confirm)
  assert.equal((await tr(order)).status,'CONFIRMED')
  assert.deepEqual(ids(a),ids(await generate()))
  if(single) assert.equal((await tr(task)).status,'COMPLETED')
  assert.equal(Number(query(msg)),a.length+1)
  const title=single?'账户调仓委托已确认':'组合调仓委托已确认'
  assert.equal(query(msg+" AND o.id="+orderId+" AND m.title='"+title+"'"),'1')
  console.log('S5 W64 OK',single?'account':'batch',taskId,ids(a),'orders, settlement replay, notification category and dedup')
}
await run(true)
await run(false)



