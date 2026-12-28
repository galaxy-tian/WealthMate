<template>
  <div class="monitor-detail-page" v-loading="loading" data-testid="strategy-monitor-detail-page">
    <el-card class="operation-card header-card" shadow="never">
      <div class="strategy-heading">
        <div class="page-back-heading">
          <PageBack @click="$router.push('/operation/strategy-monitor')" />
          <h2>{{ cleanText(detail?.strategyName) || '单策略监控' }}</h2>
        </div>
        <p>{{ detail?.strategyCode }} / {{ strategyStatusText(detail?.status) }} · 策略表现截至 {{ detail?.returnMetrics?.asOf || '暂无数据' }}，按目标权重日终估值。风险指标取最近 252 期，满 21 期计算年化指标。</p>
      </div>
      <div class="header-actions">
        <el-button type="primary" @click="runCheck">执行检查</el-button>
        <el-button @click="$router.push(`/operation/strategies/${strategyId}/rebalance`)">再平衡</el-button>
      </div>
    </el-card>

    <div class="metric-grid">
      <OperationMetricCard v-for="item in metricCards" :key="item.title" v-bind="item" />
    </div>

    <p v-if="detail?.backtest" class="history-note">
      最近成功回测 #{{ detail.backtest.id }}　年化收益 {{ ratioText(detail.backtest.annualReturn) }}　
      最大回撤 {{ ratioText(detail.backtest.maxDrawdown) }}　年化波动率 {{ ratioText(detail.backtest.annualVolatility) }}
    </p>
    <div class="chart-grid">
      <el-card class="operation-card" shadow="never">
        <template #header><div class="operation-card-title">策略累计收益</div></template>
        <BaseChart title="策略累计收益" :option="trendOption" height="300" />
      </el-card>
      <el-card class="operation-card" shadow="never">
        <template #header><div class="operation-card-title">资产偏离</div></template>
        <BaseChart title="资产偏离" :option="deviationOption" height="300" />
      </el-card>
    </div>

    <el-card class="operation-card" shadow="never" data-testid="monitor-rules">
      <template #header><div class="operation-card-title">监控规则</div></template>
      <el-table :data="detail?.monitorRules || []" stripe>
        <el-table-column label="规则名称" prop="ruleName" min-width="180" />
        <el-table-column label="监控类型"><template #default="{ row }">{{ warningTypeText(row.monitorType) }}</template></el-table-column>
        <el-table-column label="等级"><template #default="{ row }">{{ warningLevelText(row.warningLevel) }}</template></el-table-column>
        <el-table-column label="比较方式"><template #default="{ row }">{{ monitorOperatorText(row.comparisonOperator) }}</template></el-table-column>
        <el-table-column label="阈值"><template #default="{ row }">{{ ratioText(row.thresholdValue) }}</template></el-table-column>
        <el-table-column label="启用"><template #default="{ row }">{{ row.enabled ? '启用' : '停用' }}</template></el-table-column>
      </el-table>
    </el-card>

    <el-card class="operation-card" shadow="never" data-testid="monitor-warnings">
      <template #header><div class="operation-card-title">当前预警</div></template>
      <el-table :data="detail?.currentWarnings || []" stripe>
        <el-table-column label="预警编号" prop="warningNo" min-width="150" />
        <el-table-column label="标题" prop="warningTitle" min-width="200" />
        <el-table-column label="类型"><template #default="{ row }">{{ warningTypeText(row.warningType) }}</template></el-table-column>
        <el-table-column label="等级"><template #default="{ row }"><el-tag :type="warningLevelType(row.warningLevel)">{{ warningLevelText(row.warningLevel) }}</el-tag></template></el-table-column>
        <el-table-column label="状态"><template #default="{ row }">{{ warningStatusText(row.warningStatus) }}</template></el-table-column>
        <el-table-column label="操作" width="100"><template #default="{ row }"><el-button link type="primary" @click="$router.push(`/operation/strategy-warnings/${row.warningId}`)">处理</el-button></template></el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import type { EChartsOption } from 'echarts'
import BaseChart from '@/components/chart/BaseChart.vue'
import { getStrategyMonitor, runStrategyMonitorCheck } from '@/api/strategyRebalanceMonitor'
import type { StrategyMonitorDetail } from '@/types/rebalanceMonitor'
import {
  formatDecimal,
  cleanText,
  formatPercent,
  monitorOperatorText,
  normalizeRatio,
  strategyStatusText,
  toNumber,
  warningLevelText,
  warningLevelType,
  warningStatusText,
  warningTypeText,
} from '@/utils/format'

const route = useRoute()
const loading = ref(false)
const detail = ref<StrategyMonitorDetail | null>(null)
const strategyId = computed(() => Number(route.params.id))

const metricCards = computed(() => [
  { title: '累计收益', icon: 'bars', value: ratioText(detail.value?.returnMetrics?.cumulativeReturn) },
  { title: '最近日收益', icon: 'coins', value: ratioText(detail.value?.returnMetrics?.dailyReturn) },
  { title: '近21期收益', icon: 'calendar', value: ratioText(detail.value?.returnMetrics?.return1m) },
  { title: '年化收益', icon: 'chart', value: ratioText(detail.value?.returnMetrics?.annualReturn) },
  { title: '最大回撤', icon: 'down', value: ratioText(detail.value?.riskMetrics?.maxDrawdown as string) },
  { title: '波动率', icon: 'wave', value: ratioText(detail.value?.riskMetrics?.annualVolatility as string) },
  { title: '夏普比率', icon: 'target', value: numberText(detail.value?.returnMetrics?.sharpeRatio) },
  { title: '现金比例', icon: 'pie', value: ratioText(detail.value?.riskMetrics?.cashRatio as string) },
])

const trendOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 46, right: 16, top: 24, bottom: 32 },
  xAxis: { type: 'category', data: (detail.value?.metricTrend || []).map((item) => item.date || '') },
  yAxis: { type: 'value', axisLabel: { formatter: (value: number) => `${value}%` } },
  series: [{ type: 'line', smooth: true, data: (detail.value?.metricTrend || []).map((item) => item.value == null ? null : Number(item.value) * 100) }],
}))

const deviationOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 46, right: 16, top: 24, bottom: 42 },
  xAxis: { type: 'category', data: (detail.value?.weightDeviation?.assetDeviations || []).map((item) => item.assetName || '') },
  yAxis: { type: 'value', axisLabel: { formatter: (value: number) => `${value}%` } },
  series: [{ type: 'bar', data: (detail.value?.weightDeviation?.assetDeviations || []).map((item) => normalizeRatio(item.deviation)) }],
}))

onMounted(loadDetail)

async function loadDetail() {
  loading.value = true
  try {
    const res = await getStrategyMonitor(strategyId.value)
    detail.value = res.data
  } finally {
    loading.value = false
  }
}

async function runCheck() {
  await runStrategyMonitorCheck(strategyId.value)
  ElMessage.success('监控检查已完成')
  await loadDetail()
}

function ratioText(value?: number | string | null) {
  return value==null ? "—" : (Number(value)*100).toFixed(2)+'%'
}

function numberText(value?: number | string | null) {
  if (value === null || value === undefined || value === '') return '-'
  return formatDecimal(value)
}
</script>

<style scoped>
.monitor-detail-page {
  display: grid;
  gap: 16px;
}

.header-actions {
  display: flex;
  justify-content: flex-end;
  margin-left: auto;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.header-card :deep(.el-card__body) {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  flex-wrap: wrap;
}

.strategy-heading { min-width: 0; }
.strategy-heading h2 { font-size: 21px; line-height: 32px; color: var(--zh-text); }
.strategy-heading p { margin: 4px 0 0 84px; font-size: 14px; line-height: 22px; color: var(--zh-muted); }
.header-actions .el-button + .el-button { margin-left: 0; }

.metric-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.chart-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

@media (max-width: 920px) {
  .metric-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
</style>
