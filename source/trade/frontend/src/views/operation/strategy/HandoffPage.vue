<script setup lang="ts">
import { formatDecimal } from '@/utils/format'
import {computed, onMounted, onUnmounted, ref} from 'vue'
import {ElMessage, ElMessageBox} from 'element-plus'
import { useRoute } from 'vue-router'
import http from '@/api/http'
import type {ApiResponse} from '@/types/common'
import type {Inbox, Entry, Packet} from './handoff'
import {label,readFile} from './handoff'
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import HandoffReview from './HandoffReview.vue'
const route = useRoute()
const api = '/api/operation/handoff'
const rows = ref<Inbox>({signals:[],funds:{}})
const link = ref()
const chosen = ref(''), busy = ref(false), file = ref<HTMLInputElement>()
const entry = computed(() => rows.value.signals.find(e => e.packet.digest === chosen.value))
const signal = computed(() => entry.value?.packet.body.signal)
const multiAsset = computed(() => new Set(signal.value?.grades.map(g => rows.value.funds[g.code]?.asset)).size >= 2)
const titles: Record<string,string> = {DRAFT:'产品草稿',SUBMITTED:'待复核',APPROVED:'待上架',LISTED:'已上架',REJECTED:'已驳回',TERMINATED:'已终止',OFFLINE:'已下架',SUSPENDED:'暂停中'}
function status(row: Entry) {
  if (row.productId) return titles[row.productStatus || ''] || '产品审核中'
  return row.backtestId ? '回测完成' : row.strategyId ? '策略已接收' : '待接收'
}
const pct = (n?:number) => n == null ? '—' : `${formatDecimal(n*100)}%`
async function run(action: () => Promise<void>) {
  if (busy.value) return
  busy.value = true
  try { await action() } catch (e) {
    if (e instanceof Error && !('response' in e)) ElMessage.error({message:e.message, grouping:true})
  } finally {busy.value = false}
}
async function load(prefer='') {
  const previous = new Set(rows.value.signals.map(r => r.packet.digest))
  const sync = await http.post<unknown,ApiResponse<unknown>>(`${api}/sync`)
  link.value = sync.data
  const res = await http.get<unknown,ApiResponse<Inbox>>(api)
  if (!res.data) return
  rows.value = res.data
  const incoming = rows.value.signals.find(row => !previous.has(row.packet.digest))
  const linked = rows.value.signals.find(row => row.productId === Number(route.query.productId))
  chosen.value = prefer || linked?.packet.digest || incoming?.packet.digest || entry.value?.packet.digest || rows.value.signals[0]?.packet.digest || ''
}
function receive(event:Event) {
  run(async () => {
    const upload = await readFile(event)
    if (!upload) return
    const res = await http.post<unknown,ApiResponse<Packet>>(`${api}/import`,upload)
    if (res.data) await load(res.data.digest)
    ElMessage.success('复算一致，已接收方案。相同内容只保留一份。')
  })
}
function advance(step:'draft'|'backtest'|'product') {
  run(async () => {
    const id = chosen.value
    const body: {name?:string} = {}
    if (step === 'product') {
      const result = await ElMessageBox.prompt('启用策略，并按下方交易规则创建产品、提交审核。提交人不能自审，审核并上架后客户才可查看。', '确认产品名称', {
        inputValue:entry.value?.packet.body.basket.name.replace(/(观察池|观察组合|研究组合)$/, '') + ' · 优选组合',
        inputValidator: (v:string) => !!v?.trim() && v.trim().length<=100 || '请输入 1 至 100 字产品名称', confirmButtonText:'确认提交', cancelButtonText:'取消',
      })
      body.name = result.value.trim()
    }
    await http.post(`${api}/${id}/${step}`,body,{timeout:60000})
    await load(id)
    ElMessage.success({draft:'已创建策略草稿',backtest:'回测完成，请核对区间及指标',product:'已进入产品审核队列'}[step])
  })
}
onMounted(() => run(() => load()))
let checking=false
const timer=setInterval(async()=>{
 if(busy.value||checking||document.hidden)return
 checking=true
 try{const res=await http.get<unknown,ApiResponse<Inbox>>(api)
 if(!busy.value && res.data){rows.value=res.data;if(!chosen.value)chosen.value=res.data.signals[0]?.packet.digest||''}}catch{}finally{checking=false}
},5000)
onUnmounted(()=>clearInterval(timer))
</script>
<template>
  <div class="flow" v-loading="busy">
    <section class="block">
      <div class="line">
        <div>因子方案</div>
        <div class="actions">
          <input ref="file" type="file" hidden accept=".json" @change="receive" />
          <el-button plain @click="file?.click()">导入因子方案</el-button><el-button type="primary" @click="run(()=>load())">刷新</el-button>
        </div>
      </div>
      <el-alert v-if="link" :closable="false" show-icon title="共享投研库 · 方案提交后同步至运营端" :type="link.mode === 'LAN' ? 'success' : link.mode === 'LOCAL' ? 'info' : 'warning'" />
      <template v-if="entry">
        <div class="line">
          <el-select v-model="chosen" filterable style="width:min(620px,100%)" placeholder="按组合或因子搜索">
            <el-option v-for="row in rows.signals" :key="row.packet.digest" :value="row.packet.digest" :label="`${status(row)} · ${label(row)}`" />
          </el-select>
          <small>{{ entry.received }} · {{ entry.operator }} · {{ entry.origin === 'LAN' ? '局域网接收' : entry.origin === 'FILE' ? '研究交接' : '平台提交' }}</small>
        </div>
        <el-steps :active="entry.productStatus === 'LISTED' ? 4 : entry.productId ? 3 : entry.backtestId ? 2 : entry.strategyId ? 1 : 0" simple finish-status="success">
          <el-step title="接收策略"/><el-step title="区间回测"/><el-step title="产品送审"/><el-step title="审核上架"/>
        </el-steps>
      </template>
      <el-empty v-else description="暂无因子方案。请在因子管理的「研究组合分析」中提交运营，或从本机导入因子方案文件。" />
    </section>
    <section v-if="entry && signal" class="block">
      <HandoffReview :packet="entry.packet" :funds="rows.funds" />
      <div class="stats" v-if="entry.backtestId">
        <OperationMetricCard compact icon="chart" title="区间收益" :value="pct(entry.profit)" />
        <OperationMetricCard compact icon="down" title="最大回撤" :value="pct(Math.abs(entry.drawdown || 0))" />
        <OperationMetricCard compact icon="calendar" title="净值区间" :value="`${signal.start} 至 ${signal.end}`" />
        <OperationMetricCard v-if="entry.productId" compact icon="pie" :title="`组合产品 · ${status(entry)}`" :value="entry.productName || '-'" />
      </div>
      <p v-if="!entry.productId">按观测日之后的共同单位净值回测，初始 100 万元，买入持有、不计费、不复权。当前研究选样为历史复盘，不代表实际账户收益。</p>
      <p v-if="entry.backtestId && !entry.productId">拟用规则：100 元起购，追加 50 元起，赎回 10 元起，不锁定。申购 0.10%，赎回 0.15%，年投顾服务费 0.30%。风险取最高成分等级。</p>
      <el-alert v-if="!multiAsset" type="warning" :closable="false" title="当前组合只有一类资产，可生成策略和回测。产品送审需至少两类资产，请返回研究池调整后重新提交。" />
      <p v-if="entry.productStatus === 'SUBMITTED'">风险说明已保存为草稿。请由另一位有审批权限的人员复核，产品通过并上架后才对客户可见。</p>
      <div class="actions">
        <el-button v-if="!entry.strategyId" type="primary" @click="advance('draft')">生成策略草稿</el-button>
        <el-button v-else-if="!entry.backtestId" type="primary" @click="advance('backtest')">运行区间回测</el-button>
        <el-button v-else-if="!entry.productId" type="primary" :disabled="!multiAsset" @click="advance('product')">启用策略并提交产品审核</el-button>
        <el-button v-else type="primary" @click="$router.push({path:'/operation/products/approvals',query:{productCode:'PF-'+chosen.slice(0,20)}})">查看审核任务</el-button>
        <el-button v-if="entry.productId" @click="$router.push({path:'/operation/products/disclosures',query:{productId:entry.productId}})">披露材料</el-button>
        <el-button v-if="entry.strategyId" @click="$router.push(`/operation/strategies/${entry.strategyId}`)">策略详情</el-button>
        <el-button v-if="entry.backtestId" @click="$router.push(`/operation/backtests/${entry.backtestId}`)">回测详情</el-button>
        <el-button v-if="entry.productId" @click="$router.push(`/operation/products/${entry.productId}`)">产品详情</el-button>
      </div>
    </section>
  </div>
</template>
<style scoped src="./handoff.css"></style>
