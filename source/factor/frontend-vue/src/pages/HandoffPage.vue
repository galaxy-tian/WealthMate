<script setup>
function handoffStatus(item) {
 const labels = { DRAFT:'产品草稿', SUBMITTED:'待复核', APPROVED:'待上架', LISTED:'已上架', REJECTED:'已驳回', TERMINATED:'已终止', OFFLINE:'已下架', SUSPENDED:'暂停中' }
 return labels[item.productStatus] || (item.productId ? '产品审核中' : item.backtestId ? '回测完成' : item.strategyId ? '策略已接收' : '待接收')
}
import {computed, onMounted, reactive, ref, watch, onUnmounted} from 'vue'
import {ElMessage} from 'element-plus'
import {handoff} from '../api'
import {label,readFile,savePacket} from './handoff'
import HandoffReview from './HandoffReview.vue'
const rows = ref({research:[], signals:[], funds:{}, factors:[]})
const link = ref()
const form = reactive({source:'', factor:'BALANCED', direction:'HIGH', date:''})
const busy = ref(false), file = ref(), preview = ref(), sent = ref(false)
const source = computed(() => rows.value.research.find(r => r.packet.digest === form.source))
const basket = computed(() => source.value?.packet)
function feedbackMetrics(item) {
  return [item.profit == null ? '' : `区间收益 ${(item.profit * 100).toFixed(2)}%`,
    item.drawdown == null ? '' : `最大回撤 ${(Math.abs(item.drawdown) * 100).toFixed(2)}%`, item.updated].filter(Boolean).join(' · ')
}
const kind = {BASE:'基础', DERIVED:'衍生', STYLE:'风格'}
watch(form, () => {preview.value = undefined; sent.value = false})
watch(() => form.factor, code => {
  form.direction = ['VOL_252','MDD_252','RISK_PRESS','RISK_TAIL','STYLE_LOSS'].includes(code) ? 'LOW' : 'HIGH'
})
async function run(action) {
  if (busy.value) return
  busy.value = true
  try {await action()} catch (e) { ElMessage.error(e.response?.data?.message || e.message || '请求失败') }
  finally {busy.value = false}
}
async function load(id) {
  const previous = new Set(rows.value.research.map(r => r.packet.digest))
  link.value = await handoff('/sync', {})
  rows.value = await handoff()
  const incoming = rows.value.research.find(r => !previous.has(r.packet.digest))
  form.source = id || incoming?.packet.digest || link.value?.latest || basket.value?.digest || rows.value.research[0]?.packet.digest || ''
  if (!rows.value.factors.some(f => f.code === form.factor)) form.factor = rows.value.factors[0]?.code || ''
}
function receive(event) {
  run(async () => {
    const upload = await readFile(event)
    if (!upload) return
    const packet = await handoff('/import', upload)
    preview.value = undefined; sent.value = false
    await load(packet.digest)
    ElMessage.success('研究组合已接收，相同内容只保留一份')
  })
}
function analyze() {
  run(async () => {
    preview.value = undefined; sent.value = false
    preview.value = await handoff('/preview', {...form})
  })
}
function submit() {
  run(async () => {
    preview.value = await handoff('/submit', {...form, preview:preview.value.digest})
    sent.value = true
    await load(form.source)
    if (link.value.mode === 'LAN') ElMessage.success('方案已提交，运营端可刷新接收。')
    else ElMessage.info('配置已提交，可在运营端的投研交接查看。')
  })
}
onMounted(() => run(() => load(new URLSearchParams(location.search).get('source'))))
let checking=false
const timer=setInterval(async()=>{
 if(busy.value||checking||document.hidden)return
 checking=true
 try{const res=await handoff();if(!busy.value){rows.value=res;if(!form.source)form.source=res.research[0]?.packet.digest||''}}catch{}finally{checking=false}
},5000)
onUnmounted(()=>clearInterval(timer))
</script>
<template>
  <div class="flow" v-loading="busy">
    <section class="block">
      <div class="line">
        <p>从研究池接收固定成分，选择一个基础、衍生或风格因子，预览配权结果后提交运营。</p>
        <div class="actions">
          <input ref="file" type="file" hidden accept=".json" @change="receive" />
          <el-button type="primary" @click="run(() => load())">刷新</el-button>
          <el-button plain @click="file.click()">导入研究组合</el-button>
        </div>
      </div>
      <el-alert v-if="link" :closable="false" show-icon title="共享投研库 · 方案提交后同步至运营端" :type="link.mode === 'LAN' ? 'success' : link.mode === 'LOCAL' ? 'info' : 'warning'" />
      <template v-if="rows.research.length">
        <div class="controls">
          <label>研究组合<el-select v-model="form.source" filterable><el-option v-for="item in rows.research" :key="item.packet.digest" :value="item.packet.digest" :label="label(item)" /></el-select></label>
          <label>分析因子<el-select v-model="form.factor" filterable>
            <el-option v-for="f in rows.factors" :key="f.code" :value="f.code" :label="`${kind[f.kind]} · ${f.name}`" />
          </el-select></label>
          <label>评分方向<el-select v-model="form.direction"><el-option label="高值优先" value="HIGH"/><el-option label="低值优先" value="LOW"/></el-select></label>
          <label>观测日（可选）<el-date-picker v-model="form.date" type="date" value-format="YYYY-MM-DD" placeholder="自动选取" /></label>
          <el-button type="primary" :disabled="!form.factor || !form.source" @click="analyze">预览配权</el-button>
        </div>
        <p>默认取末次共同净值日往前约三个月的共同因子值。最早从下一共同净值日回测，至少保留 30 个净值日。仅列出有观测值的在用因子。</p>
      </template>
      <el-empty v-else description="还没有研究组合。请在基金研究的「我的研究」提交后刷新，或导入研究组合 JSON。" />
    </section>
    <section v-if="basket" class="block">
      <small>组合来源：{{ source.origin === 'LAN' ? '局域网接收' : source.origin === 'FILE' ? '研究交接' : '平台提交' }} · 交接编号 {{ basket.digest.slice(0, 12) }}</small>
      <HandoffReview :packet="preview || basket" :funds="rows.funds" />
      <el-alert v-if="preview && rows.feedback?.[preview.digest]" type="success" :closable="false"
        :title="`运营处理状态 · ${rows.feedback[preview.digest].label}`"
        :description="feedbackMetrics(rows.feedback[preview.digest])" />
      <div v-if="preview" class="line">
        <p v-if="!sent">这里只预览结果，不会改写原组合。请核对方向、日期与权重。</p>
        <p v-else-if="link?.mode === 'LAN'">方案已提交。请在运营端「投研交接」刷新接收。</p>
        <p v-else>已提交至运营端，可在<a href="/research.html#progress">研究成果跟踪</a>查看后续结果。</p>
        <el-button v-if="sent" type="primary" @click="savePacket(preview)">下载因子方案</el-button>
        <el-button v-else type="primary" @click="submit">提交运营</el-button>
      </div>
    </section>
    <section v-if="rows.signals.length" class="block">
      <h3>已提交方案 · {{ rows.signals.length }}</h3>
      <small>刷新后可查看运营端回传的策略、回测及产品状态。</small>
      <div class="history" v-for="entry in rows.signals" :key="entry.packet.digest">
        <div><strong>{{ label(entry) }}</strong><p>{{ entry.received }} · {{ entry.operator }} · {{ entry.packet.body.signal.direction === 'HIGH' ? '高值优先' : '低值优先' }}</p>
          <small v-if="rows.feedback?.[entry.packet.digest]">{{ feedbackMetrics(rows.feedback[entry.packet.digest]) }}</small>
        </div>
        <div class="actions">
          <el-tag v-if="rows.feedback?.[entry.packet.digest]" type="success">{{ rows.feedback[entry.packet.digest].label }}</el-tag>
          <el-tag v-else type="info">{{ handoffStatus(entry) }}</el-tag>
          <el-button plain @click="savePacket(entry.packet)">重新下载</el-button>
        </div>
      </div>
    </section>
  </div>
</template>
<style scoped src="./handoff.css"></style>
