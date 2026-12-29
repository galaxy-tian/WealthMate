<template>
  <section class="panel multi-factor-page">
    <!-- 全局筛选栏 -->
    <div class="global-filter-bar">
      <span>按当日因子值分组 · 次日收益完整时计入等权净值 · 未扣费</span>
      <el-button type="primary" link :loading="perfLoading" @click="refreshAll()">刷新</el-button>
    </div>

    <p v-if="loadError || linkMessage" role="status" class="kpi-sub">{{loadError || linkMessage}}</p>

    <!-- 核心绩效指标卡 -->
    <div class="kpi-row">
      <div class="kpi-card" v-for="kpi in kpis" :key="kpi.label">
        <div class="kpi-label">{{ kpi.label }}</div>
        <div class="kpi-value">{{ kpi.value }}</div>
        <div class="kpi-sub">{{ kpi.sub }}</div>
      </div>
    </div>

    <!-- 建模池 + 核心图表 -->
    <div class="content-layout">
      <aside class="model-pool">
        <div class="pool-head">
          <h4>建模因子池 <span class="pool-count">({{ modelFactors.length }}/7)</span></h4>
          <el-button size="small" text @click="resetModel" :disabled="!modelFactors.length">重置</el-button>
        </div>
        <div class="pool-hint" v-if="!modelFactors.length">点击表格中「加入建模」按钮添加因子</div>
        <el-table v-if="modelFactors.length" :data="modelFactors" size="small" max-height="360" style="width:100%">
          <el-table-column type="index" width="30" />
          <el-table-column prop="name" label="因子" min-width="100" show-overflow-tooltip />
          <el-table-column label="权重" width="80">
            <template #default="{ row }">
              <el-input-number v-model="row.weight" :min="0" :max="100" :step="5" size="small" controls-position="right" style="width:70px" />
            </template>
          </el-table-column>
          <el-table-column label="操作" width="40">
            <template #default="{ $index }">
              <el-button size="small" link type="danger" aria-label="移出建模池" @click="modelFactors.splice($index,1)">×</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="pool-summary" v-if="modelFactors.length">
          权重合计：<strong>{{ weightSum }}%</strong>
          <el-tag v-if="weightSum === 100" type="success" size="small" style="margin-left:6px">✓</el-tag>
          <el-tag v-else type="warning" size="small" style="margin-left:6px">需为 100%</el-tag>
        </div>
        <el-button type="primary" size="small" style="width:100%;margin-top:8px"
          :disabled="weightSum !== 100 || !modelFactors.length"
          @click="runBacktest" :loading="saving">运行回测</el-button>
        <el-button size="small" style="width:100%;margin-top:8px" @click="savePool(false)" :loading="saving">保存建模池</el-button>
        <div class="backtest-card" v-if="lastRun">
          <div class="backtest-card-header">最近一次组合回测</div>
          <div class="backtest-card-body">
            <div class="backtest-date">{{lastRun.series[0].dayKey}} 至 {{lastRun.series.at(-1).dayKey}}</div>
            <div class="backtest-metrics">
              <span class="metric-tag">{{lastRun.series.length}} 个有效日</span>
              <span class="metric-tag">组合收益 <strong :class="lastRun.returnPct >= 0 ? 'up' : 'down'">{{lastRun.returnPct}}%</strong></span>
              <span class="metric-tag">超额 <strong :class="lastRun.excessPct >= 0 ? 'up' : 'down'">{{lastRun.excessPct}}</strong> 个百分点</span>
            </div>
            <div class="backtest-items">{{ lastRun.items.map(m=> (perfData.find(x=>String(x.id)===String(m.id))?.name||m.id)+' '+m.weight+'%').join('、') }}</div>
            <div class="backtest-note">当日横截面百分位加权排序，前五分之一等权，取下一日收益。仅纳入次日数据完整的截面，不扣费用。</div>
          </div>
        </div>
      </aside>

      <section class="chart-main">
        <div class="chart-grid">
          <div class="chart-card">
            <div class="chart-title">每日横截面 IC · 前五项</div>
            <div ref="chartIcTimeline" style="height:260px"></div>
          </div>
          <div class="chart-card">
            <div class="chart-title">各因子前 20% 基金的等权净值</div>
            <div ref="chartLayerNav" style="height:260px"></div>
          </div>
          <div class="chart-card">
            <div class="chart-title">因子相关性热力图 · {{matrixLabel}}</div>
            <div ref="chartCorrelation" style="height:260px"></div>
          </div>
          <div class="chart-card">
            <div class="chart-title">各因子区间超额收益（百分点）</div>
            <div ref="chartSectorReturn" style="height:260px"></div>
          </div>
        </div>
      </section>
    </div>

    <!-- 因子效能榜单 -->
    <div class="panel-section">
      <div class="section-head">
        <h3>因子效能榜单</h3>
        <div class="section-actions">
          <el-select v-model="categoryFilter" size="small" placeholder="分类筛选" clearable style="width:140px" @change="page=1">
            <el-option label="全部" value="" />
            <el-option v-for="cat in categories" :key="cat" :label="cat" :value="cat" />
          </el-select>
        </div>
      </div>
      <el-table :data="pagedList" v-loading="perfLoading" @selection-change="onSelectionChange" @sort-change="changeSort" style="width:100%">
        <el-table-column type="selection" width="40" />
        <el-table-column prop="name" label="因子名称" min-width="120" />
        <el-table-column prop="category" label="分类" width="100">
          <template #default="{ row }"><el-tag size="small">{{ row.category }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="icMean" label="IC 均值" width="112" sortable="custom" align="right">
          <template #default="{ row }">{{ row.icMean?.toFixed(4) ?? "—" }}</template>
        </el-table-column>
        <el-table-column prop="ir" label="IR 比率" width="112" sortable="custom" align="right" />
        <el-table-column prop="excessReturn" label="多头超额%" width="128" sortable="custom" align="right" />
        <el-table-column prop="monthlyWinRate" label="月度胜率%" width="128" sortable="custom" align="right" />
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="viewDetail(row)">详情</el-button>
            <el-button type="primary" link :disabled="modelFactors.length >= 7 || modelFactors.some(f=>f.id===row.id)" @click="addToModel(row)">
              {{ modelFactors.find(f=>f.id===row.id) ? '已加入' : '加入建模' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination v-model:current-page="page" v-model:page-size="pageSize" :total="filteredList.length"
        :page-sizes="[10,20,50]" layout="sizes, prev, pager, next" style="margin-top:12px" />
    </div>

    <!-- 因子详情弹窗 -->
    <el-dialog :model-value="detailVisible" @update:model-value="changeDetailVisibility"
      :title="detailFactor?.name || '因子详情'" width="min(540px, 94vw)">
      <el-descriptions :column="2" border size="small" v-if="detailFactor">
        <el-descriptions-item label="因子编码">{{ detailFactor.code || '-' }}</el-descriptions-item>
        <el-descriptions-item label="分类">{{ detailFactor.category }}</el-descriptions-item>
        <el-descriptions-item label="观察区间" :span="2">
          <template v-if="latestPoint">{{detailFactor.series[0].observationDate}} 至 {{latestPoint.observationDate}}</template>
          <template v-else>暂无样本</template>
        </el-descriptions-item>
        <el-descriptions-item label="有效 IC 日">{{detailFactor.icDays}} 日</el-descriptions-item>
        <el-descriptions-item label="有效收益日">{{detailFactor.returnDays}} 日</el-descriptions-item>
        <el-descriptions-item v-if="latestPoint" label="最新收益覆盖" :span="2">
          {{latestPoint.date}} · 全样本 {{latestPoint.sampleCount}} / {{latestPoint.universe}}，首组 {{latestPoint.topObserved}} / {{latestPoint.topCount}}
        </el-descriptions-item>
        <el-descriptions-item label="IC 均值">{{ detailFactor.icMean?.toFixed(4) ?? "—" }}</el-descriptions-item>
        <el-descriptions-item label="IR 比率">{{ detailFactor.ir ?? "—" }}</el-descriptions-item>
        <el-descriptions-item label="多头超额">{{ detailFactor.excessReturn == null ? "—" : detailFactor.excessReturn + " 个百分点" }}</el-descriptions-item>
        <el-descriptions-item label="月度胜率">{{ detailFactor.monthlyWinRate == null ? "—" : detailFactor.monthlyWinRate + "%" }}</el-descriptions-item>
        <el-descriptions-item label="标准差">{{ detailFactor.std }}</el-descriptions-item>
        <el-descriptions-item label="均值">{{ detailFactor.avg }}</el-descriptions-item>
        <el-descriptions-item label="说明" :span="2">{{ detailFactor.description || '-' }}</el-descriptions-item>
      </el-descriptions>
      <p v-if="detailFactor" class="kpi-sub">首组取观察日因子值最高的五分之一，下一净值日缺数不递补。共 {{detailFactor.incompleteDays}} 日收益不全，跳过当日净值计算。IC 使用至少五对有效样本，截面无波动时留空。月度胜率按有效收益日归月，比较首组和全样本等权收益，包含不完整月份。</p>
    </el-dialog>
  </section>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import * as echarts from 'echarts'
import { ElMessage } from 'element-plus'
import { getFactorPerformance, getFactorCorrelation, getModelPool, saveModelPool } from '../api'

const route = useRoute()
const router = useRouter()
const pool = ref('all')
const rebalanceFreq = ref('monthly')
const dateRange = ref([])
const categoryFilter = ref('')
const categories = ref([])
const perfLoading = ref(false)
const perfData = ref([])
const page = ref(1)
const pageSize = ref(10)
const selectedRows = ref([])
const detailVisible = ref(false)
const detailFactor = ref(null)
const latestPoint = computed(() => detailFactor.value?.series?.at(-1))
const linkMessage = ref('')
const loadError = ref('')
const loaded = ref(false)

// Resolve by database ID on the complete response, independent of sorting and pagination.
function resolveDetailLink() {
  linkMessage.value = ''
  const id = route.query.factorId
  if (id === undefined || !loaded.value) return
  const row = typeof id === 'string' && perfData.value.find(item => String(item.id) === id)
  if (!row) {
    detailVisible.value = false
    detailFactor.value = null
    linkMessage.value = '该因子已停用或暂无有效分析样本，请刷新后重试。'
    return
  }
  categoryFilter.value = ''
  page.value = Math.floor(filteredList.value.indexOf(row) / pageSize.value) + 1
  viewDetail(row)
}

watch(() => route.query.factorId, () => {
  detailVisible.value = false
  detailFactor.value = null
  resolveDetailLink()
})

function changeDetailVisibility(visible) {
  detailVisible.value = visible
  if (!visible && route.query.factorId !== undefined) {
    const query = { ...route.query }
    delete query.factorId
    router.replace({ path:route.path, query, hash:route.hash })
  }
}

// ── 建模池（最多7个）──
const modelFactors = ref([])
const weightSum = computed(() => modelFactors.value.reduce((s, f) => s + Number(f.weight || 0), 0))
function addToModel(row) {
  if (modelFactors.value.length >= 7) return ElMessage.warning('最多加入 7 个因子')
  if (modelFactors.value.find(f => f.id === row.id)) return ElMessage.info('该因子已在建模池')
  modelFactors.value.push({ id: row.id, name: row.name, weight: 0 })
  ElMessage.success(`「${row.name}」已加入建模池`)
}
function resetModel() {
  modelFactors.value = []
  ElMessage.success('建模池已重置')
}

function onSelectionChange(rows) { selectedRows.value = rows }
function viewDetail(row) {
  detailFactor.value = row
  detailVisible.value = true
}
const saving=ref(false),lastRun=ref(null)
async function savePool(run) {
  if(saving.value)return
  saving.value=true
  try{
    const result=await saveModelPool(modelFactors.value.map(({id,weight})=>({id:Number(id),weight})),run)
    if(run)lastRun.value=result
    ElMessage.success(run?'回测已完成':'建模池已保存')
    await refreshAll()
  }catch(e){ElMessage.error(e.response?.data?.message||e.message||'操作失败')}finally{saving.value=false}
}
function runBacktest(){return savePool(true)}

// ── 筛选后数据 ──
const sort = ref({})
function changeSort({ prop, order }) {
  sort.value = { prop, order }
  page.value = 1
}
const filteredList = computed(() => {
  let list = perfData.value
  if (categoryFilter.value) {
    list = list.filter(f => f.category === categoryFilter.value)
  }
  const { prop, order } = sort.value
  if (!order) return list
  const direction = order === 'ascending' ? 1 : -1
  return [...list].sort((a, b) => {
    if (a[prop] == null || b[prop] == null) return Number(a[prop] == null) - Number(b[prop] == null)
    return (a[prop] - b[prop]) * direction
  })
})

const pagedList = computed(() => filteredList.value.slice((page.value - 1) * pageSize.value, page.value * pageSize.value))

// ── KPI ──
const kpis = reactive([
  { label: '有效因子总数', value: '--', sub: '' },
  { label: '平均 IC 均值', value: '--', sub: '' },
  { label: '平均区间超额', value: '--', sub: '' },
  { label: '最高 IC 均值', value: '--', sub: '' },
  { label: '覆盖收益日数（并集）', value: '--', sub: '' },
])

// ── 图表 refs ──
const chartIcTimeline = ref(null)
const chartLayerNav = ref(null)
const matrixLabel=ref('')
const chartCorrelation = ref(null)
const chartSectorReturn = ref(null)
let chartInstances = []
function disposeCharts() { chartInstances.forEach(c => { try { c?.dispose() } catch(e){} }); chartInstances = [] }
function initChart(el) {
  if (!el) return null
  const c = echarts.init(el)
  chartInstances.push(c)
  return c
}

async function refreshAll(initialPool) {
  loadError.value = ''
  disposeCharts()
  perfLoading.value = true

  try {
    // 先加载效能数据（速度快），保证表格立刻有数据
    const list = await getFactorPerformance({ pool: pool.value })
    if (!Array.isArray(list)) throw new Error('无效的因子效能响应')
    perfData.value = list
    loaded.value = true
    resolveDetailLink()

    // 分类
    const cs = new Set()
    list.forEach(f => { if (f.category) cs.add(f.category) })
    categories.value = [...cs]

    // KPI（根据真实数据计算）
    const valid = list.filter(f => f.icMean != null)
    const returns = list.filter(f => f.excessReturn != null)
    const eligible = list.filter(f => f.icMean != null || f.excessReturn != null)
    kpis[0].value = eligible.length
    kpis[0].sub = `基础 ${eligible.filter(f=>f.type==='base').length} / 衍生 ${eligible.filter(f=>f.type==='derived').length}`
    kpis[1].value = valid.length ? (valid.reduce((s, f) => s + f.icMean, 0) / valid.length).toFixed(4) : '--'
    kpis[1].sub = `IC>0.05 占比 ${(valid.filter(f => f.icMean > 0.05).length / Math.max(1, valid.length) * 100).toFixed(0)}%`
    kpis[2].value = returns.length ? `${(returns.reduce((s, f) => s + f.excessReturn, 0) / returns.length).toFixed(1)}%` : '--'
    kpis[2].sub = returns.length ? `月度胜率超过 50% 的因子占 ${(returns.filter(f => f.monthlyWinRate > 50).length / returns.length * 100).toFixed(0)}%` : '暂无完整收益' 
    kpis[3].value = valid.length ? Math.max(...valid.map(f => f.icMean)).toFixed(4) : '--'
    kpis[3].sub = '单因子截面相关'
    const dates = [...new Set(returns.flatMap(f => (f.series || []).filter(p => p.nav != null).map(point => point.date)))].sort()
    kpis[4].value = dates.length || '--'
    kpis[4].sub = dates.length ? dates[0] + ' 至 ' + dates.at(-1) : ''

    // A saved model can affect the chart selection but does not gate the linked detail.
    await initialPool
    matrixLabel.value=modelFactors.value.length?'上次刷新时的建模池':'默认前五项'
    const corrPromise = getFactorCorrelation(modelFactors.value.length?{selected:modelFactors.value.map(f=>f.id).join(',')}:{topN:5})
    const timeout = new Promise((_, reject) => setTimeout(() => reject(new Error('corr timeout')), 8000))
    Promise.race([corrPromise, timeout]).then(corr => {
      if (list.length) renderCharts(list, corr)
    }).catch(() => {
      if (list.length) renderCharts(list, { factors: [], matrix: [] })
    })

  } catch {
    loadError.value = loaded.value ? '刷新失败，当前显示上次查询的数据。' : '因子效能数据加载失败，请重试。'
  } finally { perfLoading.value = false }
}

function renderCharts(list, corr) {
  const hasCorr = corr && corr.factors?.length > 0

  const dates = [...new Set(list.flatMap(f => (f.series || []).map(point => point.date)))].sort()
  for (const [el, key, factors] of [[chartIcTimeline.value, 'ic', list.slice(0,5)], [chartLayerNav.value, 'nav', list]]) {
    initChart(el)?.setOption({
      tooltip: {trigger:'axis', confine: true, borderRadius: 0}, legend: {type:'scroll'}, grid:{left:4,right:12,top:40,bottom:12,containLabel:true},
      color: ['#5533b4', '#008168', '#c77b19', '#4885bc', '#ce3338', '#9268be', '#3a555a', '#b85b70'],
      xAxis:{type:'category',data:dates}, yAxis:{type:'value',scale:true},
      series:factors.map(f => {
        const data = new Map((f.series || []).map(p => [p.date,p[key]]))
        return {name:f.name,type:'line',showSymbol:false,data:dates.map(d => data.get(d) ?? null)}
      })
    })
  }

  const corrChart = initChart(chartCorrelation.value)
  if (corrChart && hasCorr) {
    const factors = hasCorr ? corr.factors : list.slice(0, 5).map(f => f.name)
    const n = factors.length
    const data = []
    for (let i = 0; i < n; i++)
      for (let j = 0; j < n; j++)
        if (corr.matrix?.[i]?.[j] != null) data.push([i,j,corr.matrix[i][j]])
    corrChart.setOption({
      tooltip: { position: 'top', formatter: p => `${factors[p.data[0]]} × ${factors[p.data[1]]}: ${p.data[2].toFixed(2)}` },
      grid: { left: 4, right: 10, top: 4, bottom: 8, containLabel: true },
      xAxis: { type: 'category', data: factors, axisLabel: { rotate: 45, fontSize: 10 }, splitArea: { show: true } },
      yAxis: { type: 'category', data: factors, axisLabel: { fontSize: 10 }, splitArea: { show: true } },
      visualMap: { min: -1, max: 1, show: false, inRange: { color: ['#a8dacc', '#f6f7fb', '#bcabea'] } },
      series: [{ type: 'heatmap', data, label: { show: true, fontSize: 10, formatter: p => p.data[2].toFixed(1) } }]
    })
  }

  const sectorChart = initChart(chartSectorReturn.value)
  if (sectorChart) {
    const sdata = list.filter(f => f.excessReturn != null).map(f => ({name:f.name, value:f.excessReturn}))
    const sectors = sdata.map(f => f.name)
    sectorChart.setOption({
      tooltip: { trigger: 'axis', formatter: p => `${p[0].name}: ${p[0].value}%` },
      grid: { left: 4, right: 10, top: 10, bottom: 8, containLabel: true },
      xAxis: { type: 'category', data: sectors, axisLabel: { rotate: 45, fontSize: 10 } },
      yAxis: { type: 'value', axisLabel: { fontSize: 10, formatter: '{value}%' } },
      series: [{ type: 'bar', barWidth: '55%', data: sdata.map(d => ({ value: d.value, itemStyle: { color: d.value >= 0 ? '#ce4448' : '#008168' } })) }]
    })
  }
}

function resizeCharts() {
  chartInstances.forEach(chart => chart.resize())
}
async function loadSavedModel() {
  try{
    const data=await getModelPool()
    modelFactors.value=(data.items||[]).map(m=>({...m,id:String(m.id),name:'因子 '+m.id}))
    lastRun.value=data.lastRun||null
  }catch(e){ElMessage.warning('未能读取已存建模池')}
}
onMounted(async () => {
  window.addEventListener('resize', resizeCharts)
  await refreshAll(loadSavedModel())
  modelFactors.value.forEach(m=>m.name=perfData.value.find(x=>x.id===m.id)?.name||m.name)
})
onBeforeUnmount(() => {
  window.removeEventListener('resize', resizeCharts)
  disposeCharts()
})
</script>

<style scoped>
.global-filter-bar, .pool-head, .section-head {
  display: flex; justify-content: space-between; gap: 12px; align-items: center; flex-wrap: wrap;
}
.global-filter-bar { font-size: 13px; color: var(--muted); }
.kpi-row {
  display: grid; grid-template-columns: repeat(4, 1fr) 1.25fr;
  gap: 16px; padding-block: 20px 24px; border-bottom: 1px solid var(--rule);
}
.kpi-label, .kpi-sub, .pool-count, .pool-hint, .pool-summary { color: var(--muted); }
.kpi-value { font-size: 24px; line-height: 32px; font-weight: 600; margin: 5px 0; }
.kpi-sub, .pool-count, .pool-hint, .pool-summary { font-size: 13px; font-weight: 400; }
.content-layout { display: flex; align-items: flex-start; gap: 24px; padding-block: 20px; }
.model-pool { width: 272px; flex-shrink: 0; }
.pool-head, .section-head { margin-bottom: 12px; }
.pool-head h4, .section-head h3, .chart-title { font-size: 15px; font-weight: 600; margin: 0; }
.pool-hint, .pool-summary { padding-block: 8px; }
.chart-main { flex: 1; min-width: 0; }
.chart-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 24px; }
.chart-card { min-width: 0; }
.chart-title { margin-bottom: 12px; }
.panel-section { border-top: 1px solid var(--rule); padding-top: 20px; }

/* 回测结果卡片 */
.backtest-card {
  margin-top: 12px;
  border: 1px solid var(--rule);
  border-radius: 8px;
  overflow: hidden;
  background: #fafbfc;
}
.backtest-card-header {
  padding: 10px 14px;
  font-size: 13px;
  font-weight: 600;
  color: #fff;
  background: linear-gradient(135deg, #5533b4, #4885bc);
}
.backtest-card-body {
  padding: 12px 14px;
  font-size: 13px;
  line-height: 1.6;
  color: #444;
}
.backtest-date {
  font-weight: 500;
  margin-bottom: 8px;
  color: #333;
}
.backtest-metrics {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 8px;
}
.metric-tag {
  display: inline-block;
  padding: 2px 8px;
  border-radius: 4px;
  background: #eef1f6;
  font-size: 12px;
  color: #555;
}
.metric-tag strong.up { color: #ce4448; }
.metric-tag strong.down { color: #008168; }
.backtest-items {
  font-size: 12px;
  color: #666;
  margin-bottom: 6px;
  word-break: break-all;
}
.backtest-note {
  font-size: 11px;
  color: #999;
  line-height: 1.5;
  border-top: 1px solid #eee;
  padding-top: 8px;
  margin-top: 4px;
}
@media (max-width: 1050px) {
  .content-layout { flex-direction: column; }
  .model-pool, .chart-main { width: 100%; }
  .model-pool > .el-button { max-width: 200px; }
}
@media (max-width: 860px) {
  .kpi-row { grid-template-columns: repeat(3, minmax(0, 1fr)); }
  .kpi-card:last-child { grid-column: span 2; }
}
@media (max-width: 700px) {
  .kpi-row { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .chart-grid { grid-template-columns: minmax(0, 1fr); }
}
</style>
