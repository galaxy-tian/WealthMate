<template>
  <div class="monitor-page" v-loading="loading" data-testid="strategy-monitor-page">
    <div class="metric-grid">
      <OperationMetricCard v-for="item in metrics" :key="item.title" v-bind="item" />
    </div>

    <div class="chart-grid">
      <el-card class="operation-card" shadow="never">
        <template #header><div class="operation-card-title">预警等级分布</div></template>
        <BaseChart title="预警等级" :option="levelOption" height="300" />
      </el-card>
      <el-card class="operation-card" shadow="never">
        <template #header><div class="operation-card-title">预警类型分布</div></template>
        <BaseChart title="预警类型" :option="typeOption" height="300" />
      </el-card>
      <el-card class="operation-card" shadow="never">
        <template #header><div class="operation-card-title">最近十日预警趋势</div></template>
        <BaseChart title="预警趋势" :option="trendOption" height="300" />
      </el-card>
      <el-card class="operation-card" shadow="never">
        <template #header><div class="operation-card-title">风险状态分布</div></template>
        <BaseChart title="风险状态" :option="riskOption" height="300" />
      </el-card>
    </div>

    <el-card class="operation-card" shadow="never">
      <template #header>
        <div class="table-head">
          <div class="operation-card-title">策略运行监控</div>
          <el-button type="primary" @click="checkAll">执行全量检查</el-button>
        </div>
      </template>
      <el-table :data="summary?.strategies || []" stripe>
        <el-table-column label="策略" min-width="220">
          <template #default="{ row }">
            <strong>{{ cleanText(row.strategyName) }}</strong>
            <p class="muted">{{ row.strategyCode }}</p>
          </template>
        </el-table-column>
        <el-table-column label="年化收益"><template #default="{ row }">{{ ratioText(row.annualReturn) }}</template></el-table-column>
        <el-table-column label="最大回撤"><template #default="{ row }">{{ ratioText(row.maxDrawdown) }}</template></el-table-column>
        <el-table-column label="波动率"><template #default="{ row }">{{ ratioText(row.volatility) }}</template></el-table-column>
        <el-table-column label="最大偏离"><template #default="{ row }">{{ ratioText(row.maxDeviation) }}</template></el-table-column>
        <el-table-column label="待处理预警"><template #default="{ row }">{{ row.openWarningCount || 0 }}</template></el-table-column>
        <el-table-column label="状态"><template #default="{ row }">{{ monitorRiskStatusText(row.riskStatus) }}</template></el-table-column>
        <el-table-column label="操作" width="110">
          <template #default="{ row }">
            <el-button link type="primary" @click="$router.push(`/operation/strategies/${row.strategyId}/monitor`)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import type { EChartsOption } from 'echarts'
import BaseChart from '@/components/chart/BaseChart.vue'
import { getStrategyMonitorSummary, runAllStrategyMonitorCheck } from '@/api/strategyRebalanceMonitor'
import { createPieOption } from '@/utils/chartOptions'
import type { DistributionItem, StrategyMonitorSummary } from '@/types/rebalanceMonitor'
import { cleanText, formatPercent, monitorRiskStatusText, normalizeRatio, toNumber, warningLevelText, warningTypeText } from '@/utils/format'

const loading = ref(false)
const summary = ref<StrategyMonitorSummary | null>(null)

const metrics = computed(() => [
  { title: '监控策略数', icon: 'chart', value: summary.value?.monitoredStrategyCount || 0 },
  { title: '正常策略数', icon: 'shield', value: summary.value?.normalStrategyCount || 0 },
  { title: '预警策略数', icon: 'bell', value: summary.value?.warningStrategyCount || 0 },
  { title: '高风险预警', icon: 'warning', value: summary.value?.criticalWarningCount || 0 },
  { title: '今日新增预警', icon: 'calendar', value: summary.value?.todayNewWarningCount || 0 },
  { title: '待处理预警', icon: 'clock', value: summary.value?.pendingWarningCount || 0 },
])

const levelOption = computed<EChartsOption>(() => pieOption(summary.value?.levelDistribution || [], warningLevelText))
const typeOption = computed<EChartsOption>(() => pieOption(summary.value?.typeDistribution || [], warningTypeText))
const riskOption = computed<EChartsOption>(() => pieOption(summary.value?.riskStatusDistribution || [], monitorRiskStatusText))
const trendOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 42, right: 16, top: 24, bottom: 32 },
  xAxis: { type: 'category', data: (summary.value?.warningTrend || []).map((item) => item.date || '') },
  yAxis: { type: 'value' },
  series: [{ type: 'line', smooth: true, areaStyle: { opacity: 0.12 }, data: (summary.value?.warningTrend || []).map((item) => toNumber(item.value)) }],
}))

onMounted(loadSummary)

async function loadSummary() {
  loading.value = true
  try {
    const res = await getStrategyMonitorSummary()
    summary.value = res.data
  } finally {
    loading.value = false
  }
}

async function checkAll() {
  await runAllStrategyMonitorCheck()
  ElMessage.success('全量监控检查已完成')
  await loadSummary()
}

function pieOption(items: DistributionItem[], formatter: (value?: string | null) => string): EChartsOption {
  return createPieOption('数量', items.map((item) => ({ name: formatter(item.code || item.name), value: item.value })))
}

function ratioText(value?: number | string | null) {
  return formatPercent(normalizeRatio(value))
}
</script>

<style scoped>
.monitor-page {
  display: grid;
  gap: 16px;
}

.metric-grid {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 12px;
}

.chart-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.muted {
  color: #64748b;
  font-size: 12px;
}

.table-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
}
@media (max-width: 1280px) {
  .metric-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); }
}
@media (max-width: 920px) {
  .metric-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
</style>
