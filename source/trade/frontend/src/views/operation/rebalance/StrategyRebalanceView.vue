<template>
  <div class="rebalance-page" v-loading="loading" data-testid="strategy-rebalance-page">
    <el-card class="operation-card header-card" shadow="never">
      <div class="header-actions">
        <PageBack v-if="route.params.id" @click="$router.push(`/operation/strategies/${route.params.id}/monitor`)" />
        <el-select v-model="selectedStrategyId" filterable placeholder="选择策略" class="strategy-selector" @change="handleStrategyChange">
          <el-option
            v-for="item in strategies"
            :key="item.strategyId"
            :label="cleanText(item.strategyName)"
            :value="item.strategyId"
          />
        </el-select>
        <el-button :disabled="!current" @click="scrollToHoldings">组合产品持仓</el-button>
        <el-button :disabled="!canCheck" @click="runCheck">规则检查</el-button>
        <el-button type="primary" :disabled="!canCheck || !hasTrades" @click="createTask">创建任务</el-button>
      </div>
    </el-card>

    <p v-if="current">{{current.sourceLabel}}<span v-if="current.snapshotDate"> · 更新于 {{current.snapshotDate}}</span><span v-if="!canCheck">，暂不能调仓</span><span v-else-if="!hasTrades"> · 当前无可执行调整</span></p>
    <div v-if="current && !canCheck" class="header-actions">
      <label>全现金建仓试算（元）</label>
      <el-input-number v-model="trial" :min="0" :precision="2" :controls="false" placeholder="输入金额"/>
      <el-button :disabled="!trial" @click="estimate">试算</el-button>
      <span v-if="trialResult">按 {{formatMoney(trialResult)}} 元试算，下方建议仅供预览。</span>
    </div>
    <div v-if="canCheck" class="metric-grid">
      <OperationMetricCard v-for="item in metricCards" :key="item.title" v-bind="item" />
    </div>

    <el-card class="operation-card" shadow="never" data-testid="rebalance-rule">
      <template #header><div class="operation-card-title">再平衡规则</div></template>
      <el-form :model="ruleForm" label-width="128px" class="rule-form">
        <el-form-item label="规则名称">
          <el-input v-model="ruleForm.ruleName" />
        </el-form-item>
        <el-form-item label="模式">
          <el-select v-model="ruleForm.rebalanceMode">
            <el-option label="主动再平衡" value="MANUAL" />
            <el-option label="周期再平衡" value="PERIODIC" />
            <el-option label="偏离阈值再平衡" value="THRESHOLD" />
            <el-option label="综合再平衡" value="HYBRID" />
          </el-select>
        </el-form-item>
        <el-form-item label="周期">
          <el-select v-model="ruleForm.cycle">
            <el-option label="每周" value="WEEKLY" />
            <el-option label="每月" value="MONTHLY" />
            <el-option label="每季度" value="QUARTERLY" />
            <el-option label="每半年" value="SEMI_ANNUAL" />
            <el-option label="每年" value="ANNUAL" />
          </el-select>
        </el-form-item>
        <el-form-item label="基金偏离阈值">
          <el-input-number v-model="ruleForm.deviationThreshold" :min="0" :max="1" :step="0.005" :precision="3" />
        </el-form-item>
        <el-form-item label="资产偏离阈值">
          <el-input-number v-model="ruleForm.assetClassThreshold" :min="0" :max="1" :step="0.005" :precision="3" />
        </el-form-item>
        <el-form-item label="最小交易金额">
          <el-input-number v-model="ruleForm.minTradeAmount" :min="0" :step="1000" :precision="0" />
        </el-form-item>
        <el-form-item label="单基金上限">
          <el-input-number v-model="ruleForm.maxSingleFundWeight" :min="0" :max="1" :step="0.01" :precision="2" />
        </el-form-item>
        <el-form-item label="现金保留比例">
          <el-input-number v-model="ruleForm.cashReserveRatio" :min="0" :max="1" :step="0.005" :precision="3" />
        </el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="ruleForm.enabled" />
        </el-form-item>
        <el-form-item class="rule-actions">
          <el-button type="primary" @click="saveRule">保存规则</el-button>
          <span class="muted">{{ rebalanceModeText(ruleForm.rebalanceMode) }} / {{ rebalanceCycleText(ruleForm.cycle) }}</span>
        </el-form-item>
      </el-form>
    </el-card>

    <div class="chart-grid">
      <el-card class="operation-card" shadow="never">
        <template #header><div class="operation-card-title">目标权重与当前权重</div></template>
        <BaseChart title="当前与目标权重" :option="weightChartOption" height="272" />
      </el-card>
      <el-card class="operation-card" shadow="never">
        <template #header><div class="operation-card-title">调仓前后对比</div></template>
        <BaseChart title="调仓前后对比" :option="comparisonChartOption" height="272" />
      </el-card>
    </div>

    <el-card class="operation-card" shadow="never" data-testid="current-holdings">
      <template #header><div class="operation-card-title">当前基金持仓</div></template>
      <el-table :data="current?.holdings || []" stripe>
        <el-table-column label="基金" min-width="220">
          <template #default="{ row }">
            <strong>{{ cleanText(row.fundName) }}</strong>
            <p class="muted">{{ row.fundCode }} / {{ assetTypeText(row.assetClass) }}</p>
          </template>
        </el-table-column>
        <el-table-column label="当前市值" width="140"><template #default="{ row }">¥{{ formatMoney(row.marketValue) }}</template></el-table-column>
        <el-table-column label="当前权重" width="120"><template #default="{ row }">{{ ratioText(row.currentWeight) }}</template></el-table-column>
        <el-table-column label="目标权重" width="120"><template #default="{ row }">{{ ratioText(row.targetWeight) }}</template></el-table-column>
        <el-table-column label="偏离" width="120"><template #default="{ row }">{{ ratioText(row.deviation) }}</template></el-table-column>
        <el-table-column label="基金公司" prop="companyName" min-width="150" />
      </el-table>
    </el-card>

    <el-card class="operation-card" shadow="never" data-testid="weight-deviation">
      <template #header><div class="operation-card-title">权重偏离分析</div></template>
      <div class="reason-list">
        <el-tag v-for="item in (checkResult?.triggerReasons?.length ? checkResult.triggerReasons : deviation?.triggerReasons || [])" :key="item" type="warning">
          {{ item }}
        </el-tag>
        <el-tag v-if="!(checkResult?.triggerReasons?.length || deviation?.triggerReasons?.length)" type="success">暂无触发原因</el-tag>
      </div>
      <el-table :data="deviation?.assetDeviations || []" stripe>
        <el-table-column label="资产类别" prop="assetName" />
        <el-table-column label="当前权重"><template #default="{ row }">{{ ratioText(row.currentWeight) }}</template></el-table-column>
        <el-table-column label="目标权重"><template #default="{ row }">{{ ratioText(row.targetWeight) }}</template></el-table-column>
        <el-table-column label="偏离"><template #default="{ row }">{{ ratioText(row.deviation) }}</template></el-table-column>
        <el-table-column label="市值"><template #default="{ row }">¥{{ formatMoney(row.marketValue) }}</template></el-table-column>
      </el-table>
    </el-card>

    <el-card class="operation-card" shadow="never" data-testid="rebalance-suggestion">
      <template #header><div class="operation-card-title">调仓建议</div></template>
      <div v-if="canCheck" class="summary-line">
        <span>预计买入：¥{{ formatMoney(suggestion?.estimatedBuyAmount) }}</span>
        <span>预计卖出：¥{{ formatMoney(suggestion?.estimatedSellAmount) }}</span>
        <span>预计费用：¥{{ formatMoney(suggestion?.estimatedFee) }}</span>
      </div>
      <el-table :data="suggestion?.trades || []" stripe>
        <el-table-column label="基金" min-width="220">
          <template #default="{ row }">
            <strong>{{ cleanText(row.fundName) }}</strong>
            <p class="muted">{{ row.fundCode }}</p>
          </template>
        </el-table-column>
        <el-table-column label="方向" width="90"><template #default="{ row }">{{ rebalanceDirectionText(row.direction) }}</template></el-table-column>
        <el-table-column label="调整金额" width="130"><template #default="{ row }">¥{{ formatMoney(row.adjustmentAmount) }}</template></el-table-column>
        <el-table-column label="当前权重" width="110"><template #default="{ row }">{{ ratioText(row.currentWeight) }}</template></el-table-column>
        <el-table-column label="目标权重" width="110"><template #default="{ row }">{{ ratioText(row.targetWeight) }}</template></el-table-column>
        <el-table-column label="原因" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ toChineseBusinessText(row.reason) }}</template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card class="operation-card" shadow="never" data-testid="rebalance-comparison">
      <template #header><div class="operation-card-title">调仓前后对比</div></template>
      <div class="reason-list">
        <el-tag v-for="item in suggestion?.validations || []" :key="item" type="success">{{ item }}</el-tag>
      </div>
      <el-table :data="suggestion?.comparisons || []" stripe>
        <el-table-column label="基金" min-width="220"><template #default="{ row }">{{ cleanText(row.fundName) }}</template></el-table-column>
        <el-table-column label="调仓前"><template #default="{ row }">{{ ratioText(row.beforeWeight) }}</template></el-table-column>
        <el-table-column label="调仓后"><template #default="{ row }">{{ ratioText(row.afterWeight) }}</template></el-table-column>
        <el-table-column label="目标"><template #default="{ row }">{{ ratioText(row.targetWeight) }}</template></el-table-column>
        <el-table-column label="前市值"><template #default="{ row }">¥{{ formatMoney(row.beforeMarketValue) }}</template></el-table-column>
        <el-table-column label="后市值"><template #default="{ row }">¥{{ formatMoney(row.afterMarketValue) }}</template></el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import type { EChartsOption } from 'echarts'
import { chartTheme } from '@/utils/chartTheme'
import BaseChart from '@/components/chart/BaseChart.vue'
import { getStrategies } from '@/api/strategy'
import {
  createStrategyRebalanceTask,
  generateRebalanceSuggestion,
  getCurrentHoldings,
  getRebalanceRule,
  getWeightDeviation,
  runRebalanceCheck,
  saveRebalanceRule,
  simulateRebalance,
} from '@/api/strategyRebalanceMonitor'
import type { CurrentHoldings, RebalanceCheckResult, RebalanceSuggestion, WeightDeviation } from '@/types/rebalanceMonitor'
import type { Strategy } from '@/types/operation'
import {
  assetTypeText,
  cleanText,
  formatMoney,
  formatPercent,
  normalizeRatio,
  rebalanceCycleText,
  rebalanceDirectionText,
  rebalanceModeText,
  toChineseBusinessText,
  toNumber,
} from '@/utils/format'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const strategies = ref<Strategy[]>([])
const selectedStrategyId = ref<number>()
const current = ref<CurrentHoldings | null>(null)
const deviation = ref<WeightDeviation | null>(null)
const checkResult = ref<RebalanceCheckResult | null>(null)
const suggestion = ref<RebalanceSuggestion | null>(null)

interface RuleFormState {
  ruleName: string
  rebalanceMode: string
  cycle: string
  deviationThreshold: number
  singleFundThreshold: number
  assetClassThreshold: number
  minTradeAmount: number
  minTradeRatio: number
  maxSingleFundWeight: number
  maxCompanyConcentration: number
  maxIndustryConcentration: number
  cashReserveRatio: number
  enabled: boolean
}

const ruleForm = reactive<RuleFormState>({
  ruleName: '策略再平衡规则',
  rebalanceMode: 'HYBRID',
  cycle: 'MONTHLY',
  deviationThreshold: 0.05,
  singleFundThreshold: 0.05,
  assetClassThreshold: 0.08,
  minTradeAmount: 5000,
  minTradeRatio: 0.003,
  maxSingleFundWeight: 0.35,
  maxCompanyConcentration: 0.45,
  maxIndustryConcentration: 0.6,
  cashReserveRatio: 0.03,
  enabled: true,
})

const canCheck = computed(()=>current.value?.sourceType==='REAL_PRODUCT')
const hasTrades = computed(()=>Number(suggestion.value?.estimatedBuyAmount)>0||Number(suggestion.value?.estimatedSellAmount)>0)
const metricCards = computed(() => [
  { title: '总资产', icon: 'coins', value: `¥${formatMoney(current.value?.totalAsset)}` },
  { title: '现金比例', icon: 'pie', value: ratioText(current.value?.cashRatio) },
  { title: '最大基金偏离', icon: 'target', value: ratioText(deviation.value?.maxDeviation) },
  { title: '最大资产偏离', icon: 'bars', value: ratioText(deviation.value?.maxAssetDeviation) },
  { title: '触发状态', icon: 'bell', value: checkResult.value ? (checkResult.value.triggered ? '已触发' : '未触发') : '待检查' },
  { title: '预计费用', icon: 'list', value: `¥${formatMoney(suggestion.value?.estimatedFee)}` },
])

// 类目保留完整基金名，轴上按行宽折行，悬停可读原名。
function fundLabel(width: number) {
  return (name: string) => {
    const text = name.length > width * 2 ? name.slice(0, width * 2 - 1) + '…' : name
    return text.length <= width ? text : text.slice(0, width) + '\n' + text.slice(width)
  }
}

type WeightSeries = { name: string; data: number[] }

function weightChart(names: string[], before: WeightSeries, after: WeightSeries, target?: number[]): EChartsOption {
  const bars = [before, after].map(({ name, data }, index) => ({
    name, data, type: 'bar' as const,
    barMaxWidth: 24,
    barGap: '22%',
    barCategoryGap: '40%',
    itemStyle: { color: index === 0 ? '#89a5bd' : '#68b8ac' },
  }))
  return {
    tooltip: {
      ...chartTheme.tooltip, trigger: 'axis', confine: true,
      valueFormatter: (value) => Number(value).toFixed(2) + '%',
    },
    legend: {
      top: 0, itemWidth: 15, itemHeight: 9, itemGap: 18,
      textStyle: { color: '#465970', fontSize: 12 },
      data: [{ name: before.name, icon: 'rect' }, { name: after.name, icon: 'rect' }, ...(target ? ['目标'] : [])],
    },
    grid: { top: 42, bottom: 6, left: 6, right: 10, containLabel: true },
    xAxis: {
      type: 'category', data: names,
      axisTick: { show: false }, axisLine: chartTheme.axis.axisLine,
      axisLabel: {
        ...chartTheme.axis.axisLabel, interval: names.length <= 5 ? 0 : 'auto', hideOverlap: true,
        lineHeight: 17, margin: 10, formatter: fundLabel(6),
      },
    },
    yAxis: {
      type: 'value', splitNumber: 5,
      axisLabel: { ...chartTheme.axis.axisLabel, formatter: '{value}%' },
      splitLine: { lineStyle: { color: '#e7ecf2' } },
    },
    series: target ? [
      ...bars,
      {
        name: '目标', type: 'line', data: target,
        symbol: 'emptyCircle', symbolSize: 5,
        lineStyle: { color: '#ce8d36', width: 1.8 },
        itemStyle: { color: '#ce8d36' },
      },
    ] : bars,
    media: [{
      query: { maxWidth: 450 },
      option: {
        legend: { itemGap: 12 },
        xAxis: { axisLabel: { formatter: fundLabel(4) } },
      },
    }],
  }
}

const weightChartOption = computed(() => {
  const rows = current.value?.holdings || []
  return weightChart(
    rows.map((item) => cleanText(item.fundName)),
    { name: '当前权重', data: rows.map((item) => normalizeRatio(item.currentWeight)) },
    { name: '目标权重', data: rows.map((item) => normalizeRatio(item.targetWeight)) },
  )
})

const comparisonChartOption = computed(() => {
  const rows = suggestion.value?.comparisons || []
  return weightChart(
    rows.map((item) => cleanText(item.fundName)),
    { name: '调仓前', data: rows.map((item) => normalizeRatio(item.beforeWeight)) },
    { name: '调仓后', data: rows.map((item) => normalizeRatio(item.afterWeight)) },
    rows.map((item) => normalizeRatio(item.targetWeight)),
  )
})

onMounted(loadInitial)

watch(
  () => route.params.id,
  () => {
    const id = Number(route.params.id)
    if (id && id !== selectedStrategyId.value) {
      selectedStrategyId.value = id
      void loadStrategy(id)
    }
  },
)

async function loadInitial() {
  loading.value = true
  try {
    const res = await getStrategies({ pageNo: 1, pageSize: 50 })
    strategies.value = res.data.records || []
    const routeId = Number(route.params.id)
    selectedStrategyId.value = routeId || strategies.value.slice().sort((a,b) => a.strategyId - b.strategyId).find(row => row.status === 'ACTIVE')?.strategyId || strategies.value[0]?.strategyId
    if (selectedStrategyId.value) {
      await loadStrategy(selectedStrategyId.value)
    }
  } finally {
    loading.value = false
  }
}

const trial=ref<number>(),trialResult=ref<number>()
async function estimate(){
  if(!trial.value || canCheck.value || !selectedStrategyId.value)return
  const ticket=++activeRequest, amount=trial.value
  loading.value=true
  try{
    const result=await simulateRebalance(selectedStrategyId.value,{totalAsset:amount})
    if(ticket!==activeRequest)return
    suggestion.value=result.data
    trialResult.value=result.data?.trades?.length?amount:undefined
    if(!trialResult.value)ElMessage.warning('暂无可试算的策略成分')
  }finally{if(ticket===activeRequest)loading.value=false}
}
let activeRequest=0
async function loadStrategy(strategyId: number) {
  const ticket=++activeRequest
  trial.value=undefined
  trialResult.value=undefined
  current.value=null
  deviation.value=null
  suggestion.value=null
  checkResult.value=null
  loading.value = true
  try {
    const [ruleRes, currentRes, deviationRes, suggestionRes] = await Promise.all([
      getRebalanceRule(strategyId),
      getCurrentHoldings(strategyId),
      getWeightDeviation(strategyId),
      simulateRebalance(strategyId),
    ])
    if(ticket!==activeRequest)return
    Object.assign(ruleForm, ruleRes.data || ruleForm)
    current.value = currentRes.data
    deviation.value = deviationRes.data
    suggestion.value = suggestionRes.data
    checkResult.value = null
  } finally {
    if(ticket===activeRequest)loading.value = false
  }
}

async function handleStrategyChange(value: number) {
  await router.push(`/operation/strategies/${value}/rebalance`)
}

async function saveRule() {
  if (!selectedStrategyId.value) return
  await saveRebalanceRule(selectedStrategyId.value, ruleForm)
  ElMessage.success('再平衡规则已保存')
  await loadStrategy(selectedStrategyId.value)
}

async function runCheck() {
  if (!selectedStrategyId.value) return
  const res = await runRebalanceCheck(selectedStrategyId.value, false)
  checkResult.value = res.data
  const suggestionRes = await generateRebalanceSuggestion(selectedStrategyId.value)
  suggestion.value = suggestionRes.data
  ElMessage.success('规则检查已完成')
}

async function createTask() {
  if (!selectedStrategyId.value) return
  const res = await createStrategyRebalanceTask(selectedStrategyId.value, {
    sourceType: ruleForm.rebalanceMode,
    triggerReason: (checkResult.value?.triggerReasons || deviation.value?.triggerReasons || []).join('；'),
  })
  ElMessage.success('再平衡任务已创建')
  await router.push(`/operation/rebalance-tasks/${res.data.taskId}`)
}

function scrollToHoldings() {
  document.querySelector('[data-testid="current-holdings"]')?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

function ratioText(value?: number | string | null) {
  return formatPercent(normalizeRatio(value))
}
</script>

<style scoped>
.rebalance-page {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 16px;
}

.header-actions,
.summary-line,
.reason-list {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.header-card :deep(.el-card__body) {
  display: flex;
  justify-content: flex-start;
}

.header-actions {
  width: 100%;
}

.header-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

.strategy-selector {
  width: min(360px, 34vw);
  min-width: min(260px, 100%);
}

.metric-grid {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 12px;
}

.muted {
  color: #64748b;
  font-size: 12px;
}

.rule-form {
  display: grid;
  grid-template-columns: repeat(3, minmax(260px, 1fr));
  column-gap: 16px;
}

.rule-form :deep(.el-form-item) {
  margin-right: 0;
}

.rule-form :deep(.el-form-item__content) {
  min-width: 0;
}

.rule-form :deep(.el-input),
.rule-form :deep(.el-select),
.rule-form :deep(.el-input-number) {
  width: 100%;
}

.rule-actions {
  grid-column: 1 / -1;
}

.rule-actions :deep(.el-form-item__content) {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.chart-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.chart-grid :deep(.el-card__body) {
  min-width: 0;
  overflow: clip;
}

.summary-line {
  justify-content: flex-start;
  margin-bottom: 12px;
  color: #334155;
  font-weight: 700;
}

.reason-list {
  justify-content: flex-start;
  margin-bottom: 12px;
}

@media (max-width: 1050px) {
  .rule-form { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .chart-grid { grid-template-columns: minmax(0, 1fr); }
}
@media (max-width: 720px) {
  .rule-form { grid-template-columns: minmax(0, 1fr); }
  .strategy-selector { width: 100%; }
}
@media (max-width: 1280px) {
  .metric-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); }
}
@media (max-width: 920px) {
  .metric-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
</style>
