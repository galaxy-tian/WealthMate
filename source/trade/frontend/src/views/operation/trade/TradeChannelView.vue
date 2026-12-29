<template>
  <div class="channel">
    <el-card shadow="never" class="operation-card">
      <el-form class="operation-query-bar" label-position="top" @submit.prevent="search">
        <el-form-item label="交易单、财富账户、组合或回报编号">
          <el-input v-model.trim="keyword" maxlength="100" clearable placeholder="输入编号或名称片段" style="width: 290px" />
        </el-form-item>
        <el-form-item label="通道状态"><el-select v-model="state" clearable placeholder="全部状态" style="width: 160px">
          <el-option v-for="(label, key) in states" :key="key" :label="label" :value="key" />
        </el-select></el-form-item>
        <el-form-item class="query-actions"><el-button type="primary" native-type="submit">查询</el-button><el-button @click="reset">重置</el-button></el-form-item>
      </el-form>
      <div ref="listHeader" class="row top"><strong>渠道指令 <span class="small">共 {{ total }} 条</span></strong><el-button @click="load()" :loading="busy">刷新列表</el-button></div>
      <el-alert v-if="listError" :title="listError" type="error" :closable="false" />
      <el-table :data="rows" v-loading="busy" row-key="orderId" class="channel-list" :class="{ compact }" empty-text="未找到符合条件的渠道指令">
        <el-table-column label="交易单 / 账户" :min-width="compact ? 142 : 154"><template #default="{row}">
          <el-button link type="primary" @click="router.push(`/operation/trades/${row.orderId}`)">{{ row.orderNo }}</el-button>
          <div class="small">{{ row.accountNo }}</div></template></el-table-column>
        <el-table-column label="组合 / 受理时间" :min-width="compact ? 140 : 158"><template #default="{row}">{{ row.productName }}<div class="small">{{ row.submittedAt }}</div></template></el-table-column>
        <el-table-column label="通道 / 交易状态" min-width="216"><template #default="{row}">
          <div class="status-pair">
            <el-tag :type="row.state==='REVIEW'?'danger':row.state==='POSTED'?'success':row.state.startsWith('WAIT')?'warning':'info'">{{ stateText(row.state) }}</el-tag>
            <span>/</span>{{ orderText(row.orderStatus) }}
          </div>
          <div v-if="compact" class="small receipt-number">回报：{{ row.receiptNo || '—' }}</div>
        </template></el-table-column>
        <el-table-column label="实扣费用（元）" class-name="actual-fee" align="right" :min-width="compact ? 112 : 124"><template #default="{row}">{{ row.actualFee == null ? '—' : formatMoney(row.actualFee) }}</template></el-table-column>
        <el-table-column label="可用资金（元）" class-name="current-cash" align="right" :min-width="compact ? 112 : 124"><template #default="{row}">{{ formatMoney(row.availableCash) }}</template></el-table-column>
        <el-table-column v-if="compact" key="dates" label="交易日 / 预计确认日" min-width="148"><template #default="{row}">
          {{ row.tradeDate }} <span class="small">{{ row.cutoff }}</span>
          <div class="small">{{ row.confirmDate || '待补充日历' }} · {{ row.confirmDays }} 个交易日</div>
        </template></el-table-column>
        <template v-else>
          <el-table-column label="交易日 / 截点" min-width="118"><template #default="{row}">{{ row.tradeDate }}<div class="small">{{ row.cutoff }}</div></template></el-table-column>
          <el-table-column label="预计确认日" min-width="108"><template #default="{row}">{{ row.confirmDate || '待补充日历' }}<div class="small">{{ row.confirmDays }} 个交易日</div></template></el-table-column>
          <el-table-column label="回报编号" min-width="118" show-overflow-tooltip><template #default="{row}">{{ row.receiptNo || '—' }}</template></el-table-column>
        </template>
        <el-table-column label="操作" :width="compact ? 98 : 176" fixed="right"><template #default="{row}">
          <div class="list-actions">
            <el-button link type="primary" @click="open(row.orderId)">查看详情</el-button>
            <el-button link type="primary" @click="trial(row)">交易日试算</el-button>
          </div>
        </template></el-table-column>
      </el-table>
      <div class="row bottom"><span class="small">时间为北京时间。实扣费用为本单扣费减退款，— 表示暂无扣费记录。可用资金为账户当前余额。</span>
        <el-pagination :current-page="page" :page-size="15" :total="total" layout="prev, pager, next" @current-change="go" /></div>
    </el-card>
    <el-dialog v-model="trialVisible" title="交易日试算" width="min(480px, 94vw)" destroy-on-close>
      <template v-if="chosen">
        <div class="row"><strong>{{ chosen.productName }}</strong><span class="small">试算不修改原交易单</span></div>
        <el-form label-position="top" style="margin-top:16px" @submit.prevent="estimate">
          <el-form-item label="交易方向"><el-select v-model="side" @change="plan = undefined">
            <el-option label="买入" value="BUY"/><el-option label="卖出" value="SELL"/><el-option label="混合调仓" value="MIXED"/>
          </el-select></el-form-item>
          <el-form-item label="受理时间（北京时间）"><el-date-picker v-model="time" type="datetime" :clearable="false" value-format="YYYY-MM-DD HH:mm:ss" style="width:100%" @change="plan = undefined" /></el-form-item>
          <el-button type="primary" native-type="submit" :loading="trialBusy">计算日期</el-button>
        </el-form>
        <el-alert v-if="trialError" type="warning" :title="trialError" :closable="false"/>
        <div v-if="plan" class="plan"><strong>交易日 {{ plan.tradeDate }}</strong><p>预计确认日 {{ plan.confirmDate || '待补充日历' }}（{{ plan.confirmDays }} 个交易日）</p><span>截点 {{ plan.cutoff }}</span></div>
      </template>
    </el-dialog>
    <el-drawer :close-on-click-modal="!processing" :close-on-press-escape="!processing" :show-close="!processing" v-model="opened" title="指令与回报" size="min(780px, 96vw)" destroy-on-close @close="closeDetail">
      <el-alert v-if="problem" type="error" :title="problem" :closable="false"/>
      <main v-if="detail" class="stack">
        <div class="row"><strong>{{ detail.orderNo }} · {{ detail.accountNo }}</strong>
          <div class="row status">通道状态 <el-tag :type="detail.state==='REVIEW'?'danger':detail.state==='POSTED'?'success':detail.state.startsWith('WAIT')?'warning':'info'">{{ stateText(detail.state) }}</el-tag>
            交易状态 <b>{{ orderText(detail.orderStatus) }}</b></div></div>
        <div class="row"><span>{{ detail.productName }}</span>
          <div><el-button link type="primary" @click="download">下载指令</el-button>
          <el-button link type="primary" @click="router.push({path:'/operation/settlements',query:{orderNo:detail.orderNo}})">查看交割</el-button></div></div>
        <ChannelAccountingPanel :detail="detail" />
        <el-descriptions class="operation-record" :column="2" :label-width="116" border>
          <el-descriptions-item label="受理时间">{{ detail.submittedAt }}</el-descriptions-item>
          <el-descriptions-item label="受理截点">{{ detail.cutoff }}</el-descriptions-item>
          <el-descriptions-item label="交易日">{{ detail.tradeDate }}</el-descriptions-item>
          <el-descriptions-item label="确认周期">{{ detail.confirmDays === 0 ? '当日' : `${detail.confirmDays} 个交易日` }}</el-descriptions-item>
          <el-descriptions-item label="预计确认日">{{ detail.confirmDate || '待补充日历' }}</el-descriptions-item>
          <el-descriptions-item label="实际份额确认日">{{ detail.actualConfirmDate || '—' }}</el-descriptions-item>
        </el-descriptions>
        <el-table :data="detail.items" size="small"><el-table-column prop="deliveryNo" label="交割单号" min-width="115" />
          <el-table-column prop="fundCode" label="基金代码" width="90"/><el-table-column label="方向" width="72"><template #default="{row}">{{ direction(row.direction) }}</template></el-table-column>
          <el-table-column label="申请金额（元）" align="right" min-width="110"><template #default="{row}">{{ formatMoney(row.amount) }}</template></el-table-column>
          <el-table-column label="申请份额" align="right" min-width="100"><template #default="{row}">{{ formatMoney(row.shares) }}</template></el-table-column>
          <template v-if="detail.state === 'MANUAL'">
            <el-table-column label="成交金额（元）" align="right" min-width="112"><template #default="{row}">{{ formatMoney(postedLine(row.deliveryNo)?.amount) }}</template></el-table-column>
            <el-table-column label="费用（元）" align="right" min-width="96"><template #default="{row}">{{ formatMoney(postedLine(row.deliveryNo)?.fee) }}</template></el-table-column>
          </template>
        </el-table>
        <div class="row"><strong>渠道回报</strong><el-button :loading="pending" :disabled="processing" @click="refreshDetail()">刷新状态</el-button></div>
        <el-alert v-if="detail.message && !['POSTED','WAIT_NAV'].includes(detail.state)" :title="detail.message" :closable="false" :type="tag(detail.state)"/>
        <div v-if="detail.receiptNo" class="small">{{ detail.receiptNo }} · 接收于 {{ detail.receivedAt }} · 核对 {{ detail.attempts }} 次 <span v-if="detail.postedAt"> · 处理于 {{ detail.postedAt }}</span></div>
        <template v-for="report in detail.reports" :key="report.receiptNo">
          <div class="row"><strong>{{ report.receiptNo === detail.receiptNo ? '当前回报' : '历史回报' }} · {{ report.receiptNo }}</strong>
            <span v-if="report.actualConfirmDate" class="small">回报份额确认日 {{ report.actualConfirmDate }}</span></div>
          <ReportItems :items="report.items" :fees="receiptFees(detail, report.receiptNo)" />
          <div v-if="report.receiptNo !== detail.receiptNo" class="small">原回报已被更正，未据此入账。</div>
          <div v-else-if="detail.state !== 'POSTED'" class="small">表内为渠道报送数据，交割尚未入账。</div>
          <div v-else-if="detail.settlement?.lines.some(line => line.fee == null)" class="small">费用按申请单收取，未按交割单分摊。请查看上方本单实扣费用。</div>
        </template>
        <div v-if="['PENDING','REVIEW','POSTED'].includes(detail.state)" class="upload">
          <input ref="file" type="file" hidden accept=".json,application/json" @change="selectFile" />
          <el-button type="primary" plain :loading="processing" @click="file?.click()">{{ detail.state === 'REVIEW' ? '选择更正回报' : detail.state === 'POSTED' ? '核对重复回报' : '选择回报文件' }}</el-button>
          <p class="small">{{ detail.state === 'REVIEW' ? '更正请使用新的回报编号，原回报将保留。' : detail.state === 'POSTED' ? '仅接受内容一致的原始回报，不会再次记账。' : '请选择本笔交易的回报文件。' }}</p>
        </div>
        <el-button v-if="['WAIT_NAV','WAIT_DATE','REVIEW'].includes(detail.state)" :loading="processing" @click="retry">重新核对原回报</el-button>
        <el-alert v-if="notice" :title="notice" :closable="false" type="info"/>
        <template v-if="candidate">
          <div class="row"><strong>待接收 · {{ candidate.report.receiptNo }}</strong><span v-if="candidate.report.actualConfirmDate" class="small">回报份额确认日 {{ candidate.report.actualConfirmDate }}</span></div>
          <ReportItems :items="candidate.report.items" :fees="candidate.estimatedFees" estimated />
          <div class="small">预计费用按回报试算，不代表实际扣费。— 表示不适用或暂无法逐笔估算。</div>
          <div class="row"><el-button @click="candidate = undefined" :disabled="processing">放弃导入</el-button>
            <el-button type="primary" :loading="processing" @click="receive">{{detail.state==='REVIEW'?'确认更正':'确认接收'}}</el-button></div>
        </template>
        <div v-if="detail.state === 'MANUAL'" class="small">本单由人工登记交割，无渠道回报文件。</div>
        <strong v-if="detail.events.length">处理记录</strong>
        <el-empty v-if="!detail.events.length && detail.state === 'PENDING'" description="等待渠道返回交易结果" :image-size="46" />
        <el-timeline v-if="detail.events.length"><el-timeline-item v-for="(ev,index) in detail.events" :key="index" :timestamp="`${ev.eventTime} · ${ev.actor} · ${ev.receiptNo}`">{{ ev.detail }}</el-timeline-item></el-timeline>
      </main>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, onBeforeUnmount, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http from '@/api/http'
import type { ApiResponse } from '@/types/common'
import type { TradeSchedule } from '@/types/trade'
import { formatMoney, statusText } from '@/utils/format'
import { states, readReport, instruction, receiptFees, splitPreview, type ChannelDetail, type ChannelOrder, type ChannelPreview, type ChannelState } from '@/utils/tradeChannel'
import ReportItems from './ChannelReportItems.vue'
import ChannelAccountingPanel from './ChannelAccountingPanel.vue'
const router = useRouter(), route = useRoute(), endpoint = '/api/operation/trade-channel'
const keyword = ref(String(route.query.keyword || '')), state = ref(''), rows = ref<ChannelOrder[]>([]), total = ref(0), page = ref(1)
const busy = ref(false), listError = ref(''), opened = ref(false), processing = ref(false), pending = ref(false)
const detail = ref<ChannelDetail>(), candidate = ref<ReturnType<typeof splitPreview>>(), file = ref<HTMLInputElement>(), notice = ref(''), problem = ref('')
const trialVisible = ref(false), trialBusy = ref(false), chosen = ref<ChannelOrder>(), side = ref('SELL'), time = ref(''), plan = ref<TradeSchedule>(), trialError = ref('')
const postedLine=(number:string)=>detail.value?.settlement?.lines.find(line=>line.deliveryNo===number)
const orderNames:Record<string,string> = {SUBMITTED:'已提交',CONFIRMED:'已确认',PARTIAL_CONFIRMED:'部分确认',FAILED:'失败',CANCELLED:'已撤销'}
const orderText=(status:string)=>orderNames[status] || statusText(status)
const stateText=(s:ChannelState)=>states[s] || statusText(s)
const tag=(s:ChannelState)=>s==='REVIEW'?'error' as const:s==='POSTED'?'success' as const:s.startsWith('WAIT')?'warning' as const:'info' as const
const direction=(side:string)=>['SELL','REDEEM'].includes(side)?'卖出':'买入'
let applied={keyword: keyword.value, state: ''}, seq=0, version=0, timer:number | undefined
async function load() {
  const current=++seq
  busy.value=true;listError.value=''
  try {
    const {data}=await http.get<unknown,ApiResponse<{records:ChannelOrder[];total:number}>>(endpoint,{params:{...applied,page:page.value}})
    if (current!==seq) return
    rows.value=data.records;total.value=data.total
    if (!data.records.length && page.value>1) {page.value--;void load()}
  } catch(e) {if(current===seq) listError.value=(e as Error).message}
  finally {if(current===seq)busy.value=false}
}
function search(){applied={keyword:keyword.value,state:state.value};go(1)}
function go(n:number){page.value=n;void load()}
function reset(){keyword.value='';state.value='';search()}
function trial(row:ChannelOrder){chosen.value=row;time.value=row.submittedAt;side.value='SELL';trialError.value='';plan.value=undefined;trialVisible.value=true}
async function estimate(){
  if(!chosen.value || !time.value || trialBusy.value) return
  trialBusy.value=true;trialError.value='';plan.value=undefined
  const input={productId:chosen.value.productId, direction:side.value, submittedAt:time.value.replace(' ','T')}
  try {const {data}=await http.post<unknown,ApiResponse<TradeSchedule>>(endpoint+'/calendar',input)
    if(input.direction===side.value && input.submittedAt===time.value.replace(' ','T') && input.productId===chosen.value.productId)plan.value=data
  } catch(e){trialError.value=(e as Error).message} finally {trialBusy.value=false}
}
function closeDetail(){version++;window.clearTimeout(timer);detail.value=undefined;candidate.value=undefined;pending.value=false;processing.value=false;void load()}
function open(id:number){opened.value=true;notice.value='';problem.value='';void refreshDetail(id)}
async function refreshDetail(id=detail.value?.orderId){
  if(!id || pending.value)return
  const v=version;pending.value=true;window.clearTimeout(timer)
  try {
    const {data}=await http.get<unknown,ApiResponse<ChannelDetail>>(`${endpoint}/${id}`)
    if(v!==version)return
    if(detail.value?.state!==data.state || detail.value?.receiptNo!==data.receiptNo)candidate.value=undefined
    detail.value=data;problem.value=''
    if(data.state==='RECEIVED') timer=window.setTimeout(()=>refreshDetail(id),1500)
  } catch(e){if(v===version)problem.value=(e as Error).message} finally {if(v===version)pending.value=false}
}
function download(){
  if(!detail.value)return
  const link=document.createElement('a');link.download=detail.value.orderNo+'-instruction.json'
  link.href=URL.createObjectURL(new Blob([JSON.stringify(instruction(detail.value),null,2)],{type:'application/json'}))
  link.click();window.setTimeout(()=>URL.revokeObjectURL(link.href),1000)
}
async function selectFile(event:Event){
  const input=event.target as HTMLInputElement, chosenFile=input.files?.[0], row=detail.value,v=version
  input.value='';if(!chosenFile || !row)return
  candidate.value=undefined;problem.value='';notice.value='';processing.value=true
  try {
    if(chosenFile.size>512*1024) throw new Error('回报文件不能超过 512 KB。')
    const report=readReport(await chosenFile.text(),row)
    const {data}=await http.post<unknown,ApiResponse<ChannelPreview>>(`${endpoint}/${row.orderId}/preview`,report)
    if(v===version)candidate.value=splitPreview(data)
  } catch(e){if(v===version)problem.value=(e as Error).message} finally {if(v===version)processing.value=false}
}
async function receive(){
  const row=detail.value,v=version
  if(!row || !candidate.value || processing.value || pending.value)return
  processing.value=true;problem.value=''
  try {
    const params=row.state==='REVIEW'?{replaces:row.receiptNo}:{}
    const {data}=await http.post<unknown,ApiResponse<{duplicate:boolean}>>(`${endpoint}/${row.orderId}/receipts`,candidate.value.report,{params})
    if(v!==version)return
    candidate.value=undefined;notice.value=data.duplicate?'相同回报已接收，未重复入账。':'回报已接收，请核对处理记录。'
    await refreshDetail()
  } catch(e){if(v===version)problem.value=(e as Error).message} finally {if(v===version)processing.value=false}
}
async function retry(){
  const row=detail.value,v=version
  if(!row || processing.value)return
  processing.value=true;candidate.value=undefined;problem.value='';notice.value=''
  try {await http.post(`${endpoint}/${row.orderId}/retry`,null,{params:{receiptNo:row.receiptNo}});if(v===version)await refreshDetail()}
  catch(e){if(v===version)problem.value=(e as Error).message}finally{if(v===version)processing.value=false}
}
const listHeader = ref<HTMLElement>()
const compact = ref(false)
let sizeObserver: ResizeObserver | undefined
onMounted(() => {
  if (listHeader.value) {
    sizeObserver = new ResizeObserver(([entry]) => { compact.value = entry.contentRect.width < 1220 })
    sizeObserver.observe(listHeader.value)
  }
  void load()
})
onBeforeUnmount(() => { sizeObserver?.disconnect(); version++; window.clearTimeout(timer) })
</script>
<style scoped>
.channel,.stack{display:grid;gap:var(--zh-gap);min-width:0;grid-template-columns:minmax(0,1fr);font-variant-numeric:tabular-nums}
.row{display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap}
.channel-list .list-actions { display:flex; align-items:center; justify-content:space-between; }
.channel-list .list-actions .el-button { margin:0; }
.channel-list.compact :deep(.cell) { padding-inline:6px; }
.channel-list.compact .list-actions { flex-direction:column; align-items:flex-start; gap:4px; }
.receipt-number { overflow-wrap:anywhere; }
.status{font-size:13px;color:var(--zh-muted)}.status b{color:var(--zh-text)}
.top{border-top:1px solid var(--zh-line);padding:16px 0 12px}.bottom{margin-top:16px}
.small{font-size:12px;line-height:1.8;color:var(--zh-muted);font-weight:400}
.plan,.upload{padding:16px 16px;border-radius:var(--zh-radius);background:var(--zh-page);line-height:1.9;color:var(--zh-muted);font-size:14px}
.plan strong{color:var(--zh-text)}.plan p,.upload p{margin:4px 0}.channel :deep(.el-dialog .el-alert),.channel :deep(.el-dialog .plan){margin-top:16px}
.stack :deep(.el-timeline){padding-left:6px}.stack :deep(.el-table){width:100%}.stack :deep(.el-alert){line-height:1.6}
</style>
