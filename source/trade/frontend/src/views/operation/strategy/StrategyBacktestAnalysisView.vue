<template>
  <div class="operation-page" v-loading="loading">
    <el-card class="operation-card backtest-hero" shadow="never">
      <div class="backtest-hero__main">
        <div>
          <h2>{{ strategyName }}</h2>
          <div class="backtest-hero__meta">
            <span>策略编码：{{ strategy?.strategyCode || '-' }}</span>
            <span>策略类型：{{ strategy?.strategyType || '-' }}</span>
            <span>基准：{{ form.benchmarkCode }}</span>
          </div>
          <p>{{ cleanText(strategy?.description) || '回测基于策略历史数据和配置参数，不构成投资建议。' }}</p>
          <SourceTag source="回测规则分析，不构成投资建议" mock />
        </div>
      </div>
      <div class="operation-actions">
        <el-button @click="showComingSoon('保存方案')">保存方案</el-button>
        <el-button @click="showComingSoon('导出报告')">导出报告</el-button>
        <el-button type="primary" :loading="running" @click="runBacktest">开始回测</el-button>
      </div>
    </el-card>

    <div class="backtest-layout">
      <el-card class="operation-card" shadow="never">
        <template #header>
          <div class="operation-card-header">
            <div>
              <div class="operation-card-title">回测设置</div>
            </div>
            <SourceTag source="/api/strategies/{id}/backtests/run" />
          </div>
        </template>
        <el-form :model="form" label-width="92px">
          <el-form-item label="回测区间">
            <el-date-picker v-model="dateRange" type="daterange" start-placeholder="开始日期" end-placeholder="结束日期" value-format="YYYY-MM-DD" />
          </el-form-item>
          <el-form-item label="初始资金">
            <el-input-number v-model="form.initialCapital" :min="10000" :step="100000" controls-position="right" />
          </el-form-item>
          <el-form-item label="调仓频率">
            <el-select v-model="form.rebalanceFrequency">
              <el-option label="月度调仓" value="MONTHLY" />
              <el-option label="季度调仓" value="QUARTERLY" />
              <el-option label="年度调仓" value="YEARLY" />
            </el-select>
          </el-form-item>
          <el-form-item label="交易费率">
            <el-input-number v-model="form.feeRate" :min="0" :max="1" :step="0.001" controls-position="right" />
          </el-form-item>
          <el-form-item label="滑点假设">
            <el-input-number v-model="form.slippageRate" :min="0" :max="1" :step="0.001" controls-position="right" />
          </el-form-item>
          <el-form-item label="基准指数">
            <el-select v-model="form.benchmarkCode">
              <el-option label="沪深300" value="CSI300" />
              <el-option label="中证500" value="CSI500" />
              <el-option label="中证全指" value="CSIALL" />
            </el-select>
          </el-form-item>
          <el-form-item label="复权方式">
            <el-radio-group v-model="form.adjustType">
              <el-radio label="FORWARD">前复权</el-radio>
              <el-radio label="BACKWARD">后复权</el-radio>
            </el-radio-group>
          </el-form-item>
        </el-form>
        <div class="operation-actions">
          <el-button @click="resetForm">重置条件</el-button>
          <el-button type="primary" :loading="running" @click="runBacktest">运行回测</el-button>
        </div>
      </el-card>

      <el-card class="operation-card backtest-result-card" shadow="never">
        <template #header>
          <div class="operation-card-header">
            <div>
              <div class="operation-card-title">回测结果概览</div>
              <div class="operation-card-subtitle">{{ selectedBacktest ? `${selectedBacktest.startDate || '-'} ~ ${selectedBacktest.endDate || '-'}` : '暂无回测结果' }}</div>
            </div>
            <SourceTag source="/api/strategy-backtests/{id}/metrics" />
          </div>
        </template>
        <div class="backtest-metrics">
          <OperationMetricCard v-for="item in metricsCards" :key="item.title" v-bind="item" compact />
        </div>
      </el-card>
    </div>

    <div class="backtest-chart-grid">
      <ChartCard
        title="收益曲线"
        source="/api/strategy-backtests/{id}/nav"
        :option="returnOption"
        :empty="navRows.length === 0"
        height="340"
      />
      <ChartCard
        title="净值曲线"
        source="/api/strategy-backtests/{id}/nav"
        :option="navOption"
        :empty="navRows.length === 0"
        height="340"
      />
      <ChartCard
        title="回撤曲线"
        source="/api/strategy-backtests/{id}/nav.drawdown"
        :option="drawdownOption"
        :empty="navRows.length === 0"
        height="340"
      />
    </div>

    <div class="backtest-bottom-grid">
      <ChartCard
        title="收益分布"
        source="回测净值 dailyReturn 聚合"
        :option="metricBarOption('收益分布', returnDistribution, false)"
        :empty="returnDistribution.length === 0"
        height="280"
      />
      <DataTable :rows="annualRows" :total="annualRows.length" row-key="year" :pagination="false" :loading="loading">
        <template #header>
          <div class="operation-card-header">
            <div>
              <div class="operation-card-title">年度收益统计</div>
            </div>
            <SourceTag source="回测净值曲线聚合" mock />
          </div>
        </template>
        <el-table-column label="年份" prop="year" width="100" />
        <el-table-column label="收益率" width="120">
          <template #default="{ row }"><strong :class="row.returnValue >= 0 ? 'operation-danger' : 'operation-success'">{{ formatPercent(row.returnValue) }}</strong></template>
        </el-table-column>
        <el-table-column label="最大回撤" width="120">
          <template #default="{ row }">{{ formatPercent(row.maxDrawdown) }}</template>
        </el-table-column>
        <el-table-column label="交易日" prop="days" width="100" />
      </DataTable>
      <ChartCard
        title="持仓统计"
        source="/api/strategies/{id}/charts.holdingWeightPie"
        :option="metricPieOption('持仓统计', holdingPie)"
        :empty="holdingPie.length === 0"
        height="280"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import ChartCard from '@/components/chart/ChartCard.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import DataTable from '@/components/table/DataTable.vue'
import {
  getStrategies,
  getStrategyBacktestMetrics,
  getStrategyBacktestNav,
  getStrategyBacktests,
  getStrategyCharts,
  getStrategyDetail,
  runStrategyBacktest,
} from '@/api/strategy'
import { cleanText, formatPercent, toNumber } from '@/utils/format'
import { metricBarOption, metricPieOption, multiLineOption, operationColors, trendLineOption } from '@/utils/operationChart'
import type { ChartMetricItem, ChartTrendItem } from '@/types/common'
import type { BacktestRunPayload, StrategyBacktest, StrategyBacktestMetrics, StrategyBacktestNavPoint, StrategyCharts, StrategyDetail } from '@/types/operation'
import type { EChartsOption } from 'echarts'

const route = useRoute()
const loading = ref(false)
const running = ref(false)
const resolvedStrategyId = ref<number | null>(null)
const strategy = ref<StrategyDetail | null>(null)
const charts = ref<StrategyCharts | null>(null)
const backtests = ref<StrategyBacktest[]>([])
const selectedBacktest = ref<StrategyBacktest | null>(null)
const metrics = ref<StrategyBacktestMetrics | null>(null)
const navRows = ref<StrategyBacktestNavPoint[]>([])
const dateRange = ref<[string, string]>(['2018-01-01', new Date().toISOString().slice(0, 10)])

const form = reactive<BacktestRunPayload>({
  startDate: dateRange.value[0],
  endDate: dateRange.value[1],
  initialCapital: 100000000,
  rebalanceFrequency: 'MONTHLY',
  feeRate: 0.003,
  slippageRate: 0.001,
  benchmarkCode: 'CSI300',
  adjustType: 'FORWARD',
  description: '运营端回测',
})

const strategyName = computed(() => cleanText(strategy.value?.strategyName) || `策略 ${resolvedStrategyId.value || ''}`)
const navTrend = computed<ChartTrendItem[]>(() => navRows.value.map((item) => ({ date: item.navDate || item.date || '', value: toNumber(item.navValue ?? item.value) })))
const returnTrend = computed<ChartTrendItem[]>(() => navRows.value.map((item) => ({ date: item.navDate || item.date || '', value: toNumber(item.dailyReturn) })))
const drawdownTrend = computed<ChartTrendItem[]>(() => navRows.value.map((item) => ({ date: item.navDate || item.date || '', value: toNumber(item.drawdown) })))
const navOption = computed(() => trendLineOption('净值', navTrend.value))
const drawdownOption = computed(() => trendLineOption('回撤', drawdownTrend.value))
const returnOption = computed(() => multiLineOption([{ name: '收益曲线', data: returnTrend.value }]))
const holdingPie = computed<ChartMetricItem[]>(() => charts.value?.holdingWeightPie || [])
const metricsCards = computed(() => [
  { title: '累计收益率', icon: 'bars', value: formatPercent(metrics.value?.annualReturn ?? selectedBacktest.value?.annualReturn), valueClass: 'operation-danger' },
  { title: '年化收益率', icon: 'chart', value: formatPercent(metrics.value?.annualReturn ?? selectedBacktest.value?.annualReturn), valueClass: 'operation-danger' },
  { title: '年化波动率', icon: 'wave', value: formatPercent(metrics.value?.volatility ?? selectedBacktest.value?.volatility), valueClass: '' },
  { title: '夏普比率', icon: 'target', value: metrics.value?.sharpeRatio ?? selectedBacktest.value?.sharpeRatio ?? '-', valueClass: '' },
  { title: '最大回撤', icon: 'down', value: formatPercent(metrics.value?.maxDrawdown ?? selectedBacktest.value?.maxDrawdown), valueClass: 'operation-success' },
  { title: '盈亏比', icon: 'pie', value: navRows.value.length ? '规则估算' : '-', valueClass: '' },
])
const returnDistribution = computed<ChartMetricItem[]>(() => {
  const buckets = new Map<string, number>([
    ['<-3%', 0],
    ['-3~-1%', 0],
    ['-1~0%', 0],
    ['0~1%', 0],
    ['1~3%', 0],
    ['>3%', 0],
  ])
  navRows.value.forEach((item) => {
    const value = toNumber(item.dailyReturn)
    if (value < -3) buckets.set('<-3%', (buckets.get('<-3%') || 0) + 1)
    else if (value < -1) buckets.set('-3~-1%', (buckets.get('-3~-1%') || 0) + 1)
    else if (value < 0) buckets.set('-1~0%', (buckets.get('-1~0%') || 0) + 1)
    else if (value < 1) buckets.set('0~1%', (buckets.get('0~1%') || 0) + 1)
    else if (value < 3) buckets.set('1~3%', (buckets.get('1~3%') || 0) + 1)
    else buckets.set('>3%', (buckets.get('>3%') || 0) + 1)
  })
  return Array.from(buckets.entries()).map(([name, value]) => ({ name, value }))
})
const annualRows = computed(() => {
  const grouped = new Map<string, StrategyBacktestNavPoint[]>()
  navRows.value.forEach((item) => {
    const year = String(item.navDate || item.date || '').slice(0, 4)
    if (!year) return
    grouped.set(year, [...(grouped.get(year) || []), item])
  })
  return Array.from(grouped.entries()).map(([year, rows]) => {
    const first = toNumber(rows[0]?.navValue ?? rows[0]?.value)
    const last = toNumber(rows[rows.length - 1]?.navValue ?? rows[rows.length - 1]?.value)
    return {
      year,
      returnValue: first ? ((last - first) / first) * 100 : 0,
      maxDrawdown: Math.min(...rows.map((item) => toNumber(item.drawdown))),
      days: rows.length,
    }
  })
})

function showComingSoon(name: string) {
  ElMessage.info(`${name}后续开放，当前不导出假报告`)
}

function resetForm() {
  dateRange.value = ['2018-01-01', new Date().toISOString().slice(0, 10)]
  form.initialCapital = 100000000
  form.rebalanceFrequency = 'MONTHLY'
  form.feeRate = 0.003
  form.slippageRate = 0.001
  form.benchmarkCode = 'CSI300'
  form.adjustType = 'FORWARD'
}

async function resolveStrategyId() {
  const raw = String(route.params.id || '')
  const id = Number(raw)
  if (Number.isFinite(id) && id > 0) {
    resolvedStrategyId.value = id
    return
  }
  const res = await getStrategies({ pageNo: 1, pageSize: 1 }).catch(() => null)
  resolvedStrategyId.value = res?.data?.records?.[0]?.strategyId || null
}

async function loadBacktestData() {
  if (!resolvedStrategyId.value) return
  const [detailRes, chartsRes, listRes] = await Promise.all([
    getStrategyDetail(resolvedStrategyId.value).catch(() => null),
    getStrategyCharts(resolvedStrategyId.value).catch(() => null),
    getStrategyBacktests(resolvedStrategyId.value).catch(() => null),
  ])
  strategy.value = detailRes?.data || null
  charts.value = chartsRes?.data || null
  backtests.value = listRes?.data || strategy.value?.backtests || []
  selectedBacktest.value = backtests.value[0] || null
  await loadSelectedBacktest()
}

async function loadSelectedBacktest() {
  if (!selectedBacktest.value?.backtestId) {
    metrics.value = null
    navRows.value = []
    return
  }
  const [metricRes, navRes] = await Promise.all([
    getStrategyBacktestMetrics(selectedBacktest.value.backtestId).catch(() => null),
    getStrategyBacktestNav(selectedBacktest.value.backtestId).catch(() => null),
  ])
  metrics.value = metricRes?.data || selectedBacktest.value
  navRows.value = navRes?.data || []
}

async function runBacktest() {
  if (!resolvedStrategyId.value) {
    ElMessage.warning('暂无可回测策略')
    return
  }
  running.value = true
  try {
    form.startDate = dateRange.value?.[0]
    form.endDate = dateRange.value?.[1]
    form.initialAmount = form.initialCapital
    const res = await runStrategyBacktest(resolvedStrategyId.value, form)
    selectedBacktest.value = res.data
    ElMessage.success('回测已完成，正在刷新图表')
    await loadBacktestData()
  } finally {
    running.value = false
  }
}

async function loadPage() {
  loading.value = true
  try {
    await resolveStrategyId()
    await loadBacktestData()
  } finally {
    loading.value = false
  }
}

watch(() => route.params.id, loadPage)
onMounted(loadPage)
</script>

<style scoped>
.backtest-hero :deep(.el-card__body) {
  display: flex;
  justify-content: space-between;
  gap: 20px;
  align-items: flex-start;
}

.backtest-hero__main {
  display: flex;
  gap: 16px;
}

.backtest-hero h2 {
  margin: 0;
  font-size: 24px;
  color: #0f1f3a;
}

.backtest-hero__meta {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  margin: 8px 0;
  color: #718096;
}

.backtest-hero p {
  margin: 0 0 12px;
  color: #52627a;
}

.backtest-layout {
  display: grid;
  grid-template-columns: 360px minmax(0, 1fr);
  gap: 16px;
}

.backtest-metrics {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 12px;
}

.backtest-chart-grid,
.backtest-bottom-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

@media (max-width: 1420px) {
  .backtest-layout,
  .backtest-chart-grid,
  .backtest-bottom-grid {
    grid-template-columns: 1fr;
  }

  .backtest-metrics {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
