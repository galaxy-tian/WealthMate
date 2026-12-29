<template>
  <div class="funding-desk">
    <el-card class="operation-card" shadow="never">
      <div class="heading">
        <el-radio-group v-model="monitor" @change="reset">
          <el-radio-button :value="false">资金与执行</el-radio-button><el-radio-button :value="true">偏离监控</el-radio-button>
        </el-radio-group>
        <div v-if="clock" class="bar"><span>{{ clock.replay ? '历史回放 · 业务日' : '业务日' }} <strong>{{ clock.date }}</strong></span>
          <el-button v-if="clock.replay && clock.next" type="primary" plain :disabled="working" @click="advance">推进至 {{ clock.next }}</el-button>
        </div>
      </div>
      <el-form class="operation-query-bar funding-search" label-position="top" @submit.prevent="query">
        <el-form-item :label="monitor?'账户、组合或基金':'交易单、账户、组合、任务、交割单或凭证号'">
          <el-input v-model.trim="keyword" maxlength="100" clearable placeholder="输入编号或名称片段" style="width:300px" />
        </el-form-item>
        <el-form-item :label="monitor?'偏离状态':'执行进度'"><el-select v-model="state" placeholder="全部" clearable style="width:150px">
          <el-option v-for="(label,key) in filters" :key="key" :label="label" :value="key"/>
        </el-select></el-form-item>
        <el-form-item class="query-actions"><el-button type="primary" native-type="submit">查询</el-button><el-button @click="reset">重置</el-button></el-form-item>
      </el-form>
      <div class="heading"><div><strong>{{ monitor?'账户权重偏离':'交易执行与到账' }}</strong> <span class="minor">共 {{ total }} 条</span></div></div>
      <el-alert v-if="problem" type="error" :closable="false" :title="problem" />
      <el-table v-if="monitor" v-loading="busy" :data="rows" row-key="accountId" empty-text="没有符合条件的账户">
        <el-table-column label="账户 / 组合" min-width="152"><template #default="{row}">{{ row.accountNo }}<div class="minor">{{ row.productName }}</div></template></el-table-column>
        <el-table-column label="最大偏离基金" min-width="160"><template #default="{row}">{{ row.fundName }}<div class="minor">{{ row.fundCode }}</div></template></el-table-column>
        <el-table-column label="目标 / 实际" min-width="148" align="right"><template #default="{row}">{{ fmt(row.target) }}% / {{ fmt(row.actual) }}%</template></el-table-column>
        <el-table-column label="偏离 / 阈值（百分点）" min-width="162" align="right"><template #default="{row}">{{ row.deviation>0?'+':'' }}{{ fmt(row.deviation) }} / {{ fmt(row.threshold) }}</template></el-table-column>
        <el-table-column label="状态" width="110" align="center"><template #default="{row}"><el-tag :type="row.state==='ALERT'?'warning':'success'">{{ filters[row.state] }}</el-tag></template></el-table-column>
        <el-table-column label="操作" width="100" fixed="right"><template #default="{row}"><el-button type="primary" link @click="showDrift(row.accountId)">查看偏离</el-button></template></el-table-column>
      </el-table>
      <el-table v-else v-loading="busy" :data="rows" row-key="orderId" empty-text="没有符合条件的交易单">
        <el-table-column label="交易单 / 账户" min-width="168"><template #default="{row}"><el-button type="primary" link @click="open(row.orderId)">{{ row.orderNo }}</el-button><div class="minor">{{ row.accountNo }} · {{ type(row) }}</div></template></el-table-column>
        <el-table-column label="组合 / 交易日" min-width="140"><template #default="{row}">{{ row.productName }}<div class="minor">{{ row.tradeDate || '尚未下单' }}</div></template></el-table-column>
        <el-table-column label="执行进度 / 交易状态" min-width="212">
          <template #default="{row}">
            <div class="status-pair"><el-tag :type="color(row.state)">{{ progress[row.state] }}</el-tag><span>/</span>{{ statusText(row.orderStatus) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="应收 / 已到（元）" align="right" min-width="139"><template #default="{row}">{{ fmt(row.net) }}<div class="minor">{{ fmt(row.paid) }}</div></template></el-table-column>
        <el-table-column label="在途（元）/ 预计到账" min-width="169" align="right"><template #default="{row}"><b>{{ fmt(row.remaining) }}</b><div class="minor">{{ row.dueOn || (row.remaining>0?'待补充日历':'—') }}</div></template></el-table-column>
        <el-table-column label="可用（元）" align="right" min-width="117"><template #default="{row}">{{ fmt(row.availableCash) }}</template></el-table-column>
        <el-table-column label="操作" width="102" fixed="right" align="center"><template #default="{row}"><el-button type="primary" link @click="open(row.orderId)">{{ row.orderStatus==='CREATED'?'交易预检':'查看详情' }}</el-button></template></el-table-column>
      </el-table>
      <el-pagination class="pager" background layout="prev,pager,next" :pager-count="5" :current-page="page" :page-size="10" :total="total" @current-change="go" />
    </el-card>
    <el-drawer v-model="visible" size="min(780px, 96vw)" :title="monitor?'账户偏离明细':(detail?.orderNo || '交易单')+' · 资金与执行'" destroy-on-close @closed="clearDrawer">
      <div ref="content" v-loading="opening" class="content">
        <el-alert v-if="issue" type="error" :closable="false" :title="issue"/>
        <FundingDrift v-if="monitor && !opening" :rows="drift" link>
          <div v-if="drift.length" class="metrics drift-balances">
            <OperationMetricCard compact icon="pie" title="账户总资产（元）" :value="fmt(drift[0].totalAsset)" />
            <OperationMetricCard compact icon="bars" title="基金持仓市值（元）" :value="fmt(driftMarketValue)" />
            <OperationMetricCard compact icon="coins" title="可用资金（元）" :value="fmt(drift[0].availableCash)" />
          </div>
        </FundingDrift>
        <template v-else-if="detail">
          <el-descriptions class="operation-record funding-summary" :column="2" :label-width="108" border>
            <el-descriptions-item label="财富账户">{{ detail.accountNo }}</el-descriptions-item>
            <el-descriptions-item label="组合产品">{{ detail.productName }}</el-descriptions-item>
            <el-descriptions-item label="交易类型">{{ type(detail) }}</el-descriptions-item>
            <el-descriptions-item label="交易状态">{{ statusText(detail.orderStatus) }}</el-descriptions-item>
            <el-descriptions-item label="业务日">{{ detail.clock.date }}</el-descriptions-item>
            <el-descriptions-item label="交易日">{{ detail.tradeDate || detail.check?.tradeDate || '—' }}</el-descriptions-item>
            <el-descriptions-item v-if="detail.taskNo" label="调仓任务">{{ detail.taskNo }}</el-descriptions-item>
            <el-descriptions-item v-if="detail.taskNo" label="任务状态">{{ statusText(detail.taskStatus) }}</el-descriptions-item>
            <el-descriptions-item label="总资产（元）"><b>{{ fmt(detail.totalAsset) }}</b></el-descriptions-item>
            <el-descriptions-item label="执行进度"><el-tag :type="color(detail.state)">{{ progress[detail.state] }}</el-tag></el-descriptions-item>
            <el-descriptions-item label="可用（元）"><b>{{ fmt(detail.availableCash) }}</b></el-descriptions-item>
            <el-descriptions-item label="冻结（元）"><b>{{ fmt(detail.frozen) }}</b></el-descriptions-item>
          </el-descriptions>
          <section v-if="detail.group" class="stage">
            <strong>分日执行 · 最早买入 {{ detail.group.earliest || '待补充日历' }}</strong>
            <div class="bar">① 卖出 <el-button link type="primary" @click="open(detail.group.sellId)">{{ detail.group.sellNo }}</el-button>{{ statusText(detail.group.sellStatus) }} · 尚未到账 {{ fmt(detail.group.remaining) }} 元</div>
            <div class="bar">② 买入 <el-button link type="primary" @click="open(detail.group.buyId)">{{ detail.group.buyNo }}</el-button>{{ statusText(detail.group.buyStatus) }}</div>
          </section>
          <el-alert v-if="detail.blocked" type="error" :title="formatQuantityText(detail.blocked)" :closable="false" />
          <section v-if="detail.check" class="section">
            <div class="heading"><strong>下单前预检</strong><el-tag :type="detail.check.blocks.length?'warning':'success'">{{ detail.check.blocks.length?'不可直接下单':'预检通过' }}</el-tag></div>
            <dl class="check-totals">
              <div><dt>买入金额（元）</dt><dd>{{ fmt(detail.check.buy) }}</dd></div>
              <div><dt>预计买入费（元）</dt><dd>{{ fmt(detail.check.buyFee) }}</dd></div>
              <div><dt>需冻结（元）</dt><dd>{{ fmt(detail.check.required) }}</dd></div>
              <div><dt>预计卖出净额（元）</dt><dd>{{ fmt(detail.check.sale) }}</dd></div>
              <div><dt>账户在途（元）</dt><dd>{{ fmt(detail.check.transit) }}</dd></div>
              <div><dt>资金缺口（元）</dt><dd :class="{ shortfall: detail.check.gap > 0 }">{{ fmt(detail.check.gap) }}</dd></div>
            </dl>
            <article v-for="leg in detail.check.legs" :key="leg.fundCode+leg.direction" class="leg">
              <div class="leg-heading">
                <el-tag :type="leg.direction === 'BUY' ? 'primary' : 'success'" size="small">{{ side(leg.direction) }}</el-tag>
                <strong>{{ leg.fundName }}</strong><span>{{ leg.fundCode }}</span>
                <b>{{ fmt(leg.amount) }} 元</b>
              </div>
              <dl class="leg-details">
                <div><dt>预计费用</dt><dd>{{ fmt(leg.fee) }} 元</dd></div>
                <template v-if="leg.sellable != null">
                  <div><dt>本次卖出</dt><dd>{{ fmt(leg.units) }} 份</dd></div>
                  <div><dt>可卖份额</dt><dd>{{ fmt(leg.sellable) }} 份</dd></div>
                </template>
                <div><dt>单笔最低</dt><dd>{{ fmt(leg.minimum) }} 元</dd></div>
                <div><dt>当日已用</dt><dd>{{ fmt(leg.used) }} 元</dd></div>
                <div><dt>当日限额</dt><dd>{{ leg.dailyLimit == null ? '未设' : fmt(leg.dailyLimit) + ' 元' }}</dd></div>
              </dl>
            </article>
            <p v-for="text in detail.check.blocks" :key="text" class="warning">{{ formatQuantityText(text) }}</p>
            <div class="bar check-actions"><el-button type="primary" :disabled="!!detail.check.blocks.length || working" @click="submit(false)">复检并下单</el-button>
              <el-button v-if="detail.check.splittable" type="primary" plain :disabled="working" @click="submit(true)">分日执行：先卖后买</el-button>
            </div>
          </section>
          <section v-else class="section">
            <div class="heading"><strong>逐笔交割</strong><el-button v-if="detail.orderStatus==='SUBMITTED'" type="primary" :disabled="working" @click="settle">登记交割</el-button></div>
            <div v-for="leg in detail.legs" :key="leg.deliveryNo" class="leg">
              <strong>{{ leg.deliveryNo }} · {{ leg.fundCode }} · {{ side(leg.direction) }}</strong>
              <div>申请 {{ fmt(leg.amount) }} 元 <template v-if="leg.units">· {{ fmt(leg.units) }} 份</template></div>
              <div v-if="leg.gross!=null && leg.result!=='PENDING'">成交 {{ fmt(leg.gross) }} 元 · 确认 {{ fmt(leg.confirmed) }} 份 · 费用 {{ fmt(leg.fee||0) }} 元</div>
              <div v-if="leg.reason" class="warning">{{ formatQuantityText(leg.reason) }}</div>
            </div>
          </section>
          <section v-if="detail.funding" class="section">
            <div class="heading"><strong>卖出款到账进度</strong><el-tag :type="color(detail.state)">{{ filters[detail.state] }}</el-tag></div>
            <FundingBreakdown :summary="detail.funding" v-slot="{line}">
              <el-button v-if="line.remaining>0" class="deposit" type="primary" plain @click="begin(line)">登记到账</el-button>
            </FundingBreakdown>
            <div v-for="h in detail.history" :key="h.voucher" class="minor">{{ h.voucher }} · 经办 {{ h.operatorName }} · 登记时间 {{ h.createdAt }}</div>
          </section>
          <FundingDrift :rows="detail.drift" class="section" />
        </template>
      </div>
      <template v-if="detail" #footer><div class="bar check-actions"><el-button @click="router.push(`/operation/trades/${detail.orderId}`)">交易单详情</el-button><el-button type="primary" plain @click="visible=false">关闭</el-button></div></template>
    </el-drawer>
    <SettlementReportDialog ref="dialog" @saved="refresh"/>
    <el-dialog v-model="depositOpen" title="登记卖出款到账" width="min(460px,94vw)" append-to-body :close-on-click-modal="false">
      <template v-if="line"><p>{{ detail?.accountNo }} · {{ line.deliveryNo }} · 剩余 {{ fmt(line.remaining) }} 元</p>
        <el-form label-position="top" @submit.prevent="deposit">
          <el-form-item label="到账凭证号"><el-input v-model.trim="voucher" maxlength="48" placeholder="按实际到账凭证填写，同一凭证只入账一次" /></el-form-item>
          <el-form-item label="实际到账日"><el-date-picker v-model="paidOn" type="date" value-format="YYYY-MM-DD" style="width:100%" :clearable="false"/></el-form-item>
          <el-form-item label="本次到账金额（元）"><el-input v-model.trim="amount" inputmode="decimal" placeholder="大于 0，最多两位小数" /></el-form-item>
        </el-form>
        <el-alert v-if="depositError" :title="depositError" type="error" :closable="false" />
      </template>
      <template #footer><el-button :disabled="working" @click="depositOpen=false">取消</el-button><el-button type="primary" :loading="working" @click="deposit">复核到账</el-button></template>
    </el-dialog>
  </div>
</template>
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/http'
import { submitOperationTradeOrder, getOperationTradeOrderDetail } from '@/api/operationTrade'
import { formatMoney as fmt, formatQuantityText, statusText } from '@/utils/format'
import type { ApiResponse } from '@/types/common'
import type { OrderRow, Drift, FundingDetail, FundingLine, BusinessClock } from '@/types/funding'
import FundingBreakdown from '@/components/trade/FundingBreakdown.vue'
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import FundingDrift from './FundingDrift.vue'
import SettlementReportDialog from './SettlementReportDialog.vue'
const router=useRouter(), route=useRoute(), base='/api/operation/funding'
const monitor=ref(false), state=ref(''), keyword=ref(String(route.query.keyword || '')), page=ref(1), total=ref(0)
const busy=ref(false), working=ref(false), visible=ref(false), opening=ref(false), issue=ref(''), problem=ref('')
const clock=ref<BusinessClock>(), rows=ref<(OrderRow|Drift)[]>([]), detail=ref<FundingDetail>(), drift=ref<Drift[]>([])
const driftMarketValue = computed(() => drift.value.reduce((sum, row) => sum + Number(row.marketValue), 0))
const dialog=ref<InstanceType<typeof SettlementReportDialog>>()
const content=ref<HTMLElement>()
const depositOpen=ref(false), amount=ref(''), voucher=ref(''), paidOn=ref(''), depositError=ref(''), line=ref<FundingLine>()
const progress:Record<string,string>={READY:'待下单',SENT:'待交割',TRANSIT:'在途',PART:'部分到账',PAID:'已到账',OVERDUE:'逾期未足额',CLOSED:'已结束'}
const filters=computed<Record<string,string>>(()=>monitor.value?{ALERT:'偏离超限',NORMAL:'阈值内'}:progress)
const color=(s:string)=>s==='OVERDUE'?'danger':s==='PAID'?'success':s==='PART'||s==='TRANSIT'?'warning':'info'
const side=(s:string)=>s==='BUY'?'买入':'卖出'
function type(row:OrderRow) {
  return row.stage ? side(row.stage)+'阶段' : ({REDEEM:'客户赎回',REBALANCE:'组合调仓',ACCOUNT_REBALANCE:'账户调仓',ERROR_RETRY:'差错补单'} as Record<string,string>)[row.orderType] || '交易'
}
const get=async <T,>(path:string,params?:unknown)=>(await http.get<unknown,ApiResponse<T>>(base+path,{params})).data
const post=async <T,>(path:string,data:unknown)=>(await http.post<unknown,ApiResponse<T>>(base+path,data)).data
let applied={keyword:keyword.value,state:''}, seq=0, version=0
async function load(){
  const id=++seq
  busy.value=true;problem.value=''
  try {
    const data=await get<{records:(OrderRow|Drift)[];total:number;clock:BusinessClock}>('',{...applied,page:page.value,monitor:monitor.value})
    if(id!==seq)return
    rows.value=data.records;total.value=data.total;clock.value=data.clock
    if(!data.records.length && page.value>1)go(Math.max(1,Math.ceil(data.total/10)))
  } catch(e){if(id===seq)problem.value=(e as Error).message} finally{if(id===seq)busy.value=false}
}
function go(n:number){page.value=n;void load()}
function query(){applied={keyword:keyword.value,state:state.value};go(1)}
function reset(){keyword.value='';state.value='';rows.value=[];query()}
function clearDrawer(){if(!visible.value){version++;detail.value=undefined;drift.value=[];issue.value=''}}
async function view(id:number,asDrift:boolean){
  const token=++version
  opening.value=true;issue.value='';visible.value=true
  if(detail.value?.orderId!==id || asDrift){
    detail.value=undefined
    content.value?.parentElement?.scrollTo({top:0})
  }
  try {
    if(asDrift){const result=await get<Drift[]>('/drift/'+id);if(token===version)drift.value=result}
    else {const result=await get<FundingDetail>('/orders/'+id);if(token===version)detail.value=result}
  } catch(e){if(token===version)issue.value=(e as Error).message} finally {if(token===version)opening.value=false}
}
const open=(id:number)=>view(id,false), showDrift=(id:number)=>view(id,true)
async function refresh(){await Promise.all([load(),detail.value && visible.value?open(detail.value.orderId):Promise.resolve()])}
const confirm=(text:string,title:string,action:string)=>ElMessageBox.confirm(text,title,{confirmButtonText:action,cancelButtonText:'取消',autofocus:false,closeOnClickModal:false}).then(()=>true).catch(()=>false)
async function advance(){
  const c=clock.value
  if(!c?.next || working.value)return
  working.value=true
  try {
    if(!await confirm(`仅推进本批业务日 ${c.date} → ${c.next}，不可回退。不会自动到账或替您下单。`,'推进业务日','确认推进'))return
    clock.value=await post<BusinessClock>('/advance',{expected:c.date});await load()
  } catch(e){problem.value=(e as Error).message} finally{working.value=false}
}
async function submit(split:boolean){
  const d=detail.value
  if(!d?.check || working.value)return
  working.value=true
  try {
    const text=split?`先提交卖出，预计净额 ${fmt(d.check.sale)} 元。原买入明细保留为待下单，需等下一开放日且全部到账后再复检。`:`本次需冻结 ${fmt(d.check.required)} 元，提交后等待交割回报。`
    if(!await confirm(`${d.orderNo} · ${d.accountNo}。${text}`,split?'分日执行复核':'下单复核',split?'确认先卖出':'确认下单'))return
    if(split)await post<number>(`/orders/${d.orderId}/split`,{})
    else await submitOperationTradeOrder(d.orderId)
    ElMessage.success(split?'已提交卖出并生成待买入单':'已完成复检并下单');await refresh()
  } catch(e){await refresh();issue.value=(e as Error).message} finally {working.value=false}
}
async function settle(){
  if(!detail.value || working.value)return
  working.value=true
  try {
    const order=(await getOperationTradeOrderDetail(detail.value.orderId)).data
    const first=order.deliveries?.[0]
    if(!first || order.status!=='SUBMITTED')throw new Error('当前没有待交割明细，请刷新')
    await dialog.value?.open(first)
  } catch(e){issue.value=(e as Error).message} finally {working.value=false}
}
function begin(item:FundingLine){
  line.value=item;voucher.value='';amount.value='';paidOn.value=[item.confirmedOn,detail.value?.clock.date||''].sort()[1];depositError.value='';depositOpen.value=true
}
async function deposit(){
  if(!line.value || working.value)return
  const body={voucher:voucher.value,amount:Number(amount.value),paidOn:paidOn.value}
  depositError.value=''
  if(!/^[a-z0-9][a-z0-9_-]{3,47}$/i.test(body.voucher)) {depositError.value='请填写 4 至 48 位凭证号，以字母或数字开头';return}
  if(!/^\d{1,12}(\.\d{1,2})?$/.test(amount.value) || !(body.amount>0)) {depositError.value='金额须为正，最多两位小数';return}
  working.value=true
  try {
    if(!await confirm(`${detail.value?.accountNo} · ${line.value.deliveryNo} · ${body.voucher} · ${body.paidOn}，核实到账 ${fmt(body.amount)} 元？确认后才会增加可用资金。`,'复核到账凭证','确认到账'))return
    const result=await post<{duplicate:boolean;remaining:number}>(`/deliveries/${line.value.deliveryId}/receipts`,body)
    ElMessage.success(result.duplicate?'该凭证已入账，本次未重复记账':`到账成功，该笔剩余在途 ${fmt(result.remaining)} 元`)
    depositOpen.value=false;await refresh()
  } catch(e){depositError.value=(e as Error).message} finally {working.value=false}
}
onMounted(load)
</script>
<style scoped>
.funding-desk,.content{color:#213d5c;font-size:14px;font-variant-numeric:tabular-nums;min-width:0}
.funding-search{display:flex;align-items:flex-end;gap:12px 16px;flex-wrap:wrap}
.funding-search :deep(.el-form-item){margin:0}
.funding-search :deep(.el-input__wrapper),.funding-search :deep(.el-select__wrapper),.funding-search :deep(.query-actions .el-button){min-height:36px}
.heading,.bar{display:flex;flex-wrap:wrap;align-items:center;gap:12px 16px}
.heading{justify-content:space-between;margin-bottom:16px}
.bar{font-size:13px;color:#526a84;line-height:1.8}
.bar .el-button+.el-button{margin-left:0}
.minor{font-size:12px;color:#60748b;line-height:1.65;margin-top:3px}
.pager{justify-content:flex-end;overflow:auto;margin-top:20px}
.content{min-height:180px;line-height:1.7;overflow-wrap:anywhere}
.funding-summary { margin-bottom: 16px; }
.check-totals, .leg-details { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); margin: 0; }
.check-totals { gap: 1px; background: #e4edf7; border: 1px solid #e4edf7; border-radius: 10px; overflow: hidden; }
.check-totals > div { background: #f7faff; padding: 12px 16px; }
.check-totals dt, .leg-details dt, .leg-heading > span:not(.el-tag) { color: #617590; font-size: 13px; }
.check-totals dd { margin: 2px 0 0; color: #173456; font-size: 18px; font-weight: 600; }
.check-totals .shortfall { color: #c64232; }
.leg-heading { display: flex; align-items: center; flex-wrap: wrap; gap: 4px 12px; font-size: 14px; }
.leg-heading b { margin-left: auto; font-size: 16px; }
.leg-details { gap: 12px 16px; margin-top: 12px; padding-top: 12px; border-top: 1px solid #edf1f7; }
.leg-details dd { margin: 0; font-size: 14px; font-weight: 500; }
.check-actions { justify-content: flex-end; margin-top: 16px; }
@media (max-width: 560px) {
  .check-totals, .leg-details { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .check-totals > div { padding: 8px 12px; }
}
.stage{padding:16px 16px;border-radius:10px;margin:12px 0;background:#f2f7ff}
.metrics{margin:12px 0;display:grid;grid-template-columns:repeat(auto-fit,minmax(132px,1fr));gap:12px;color:#526a84;font-size:13px}
.stage .bar{margin-top:8px;gap:8px}
.section{border-top:1px solid #dce5ef;padding-top:16px;margin-top:20px}
.leg{padding:12px 16px;border:1px solid #e0e9f2;border-radius:8px;margin:12px 0;font-size:13px}
.warning{color:#995402;background:#fff7e8;padding:8px 12px;border-radius:6px}
p{margin:8px 0}
.deposit,.content .bar:last-child{margin-top:12px}
@media(max-width:640px){.funding-desk :deep(.operation-query-bar > .el-form-item){width:100%}.pager{justify-content:start}}
</style>
