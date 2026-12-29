<template>
  <div class="warning-page" v-loading="loading" data-testid="strategy-warning-list-page">
    <div class="chart-grid">
      <el-card class="operation-card" shadow="never">
        <template #header><div class="operation-card-title">预警趋势</div></template>
        <BaseChart title="预警趋势" :option="trendOption" height="300" />
      </el-card>
      <el-card class="operation-card" shadow="never">
        <template #header><div class="operation-card-title">预警分布</div></template>
        <BaseChart title="预警类型" :option="distributionOption" height="300" />
      </el-card>
    </div>

    <el-card class="operation-card" shadow="never">
      <template #header><div class="operation-card-title">风险预警</div></template>
      <div class="filter-row">
        <el-input v-model="query.keyword" clearable placeholder="预警编号 / 标题" style="width: 240px" @keyup.enter="searchWarnings" />
        <el-select v-model="query.warningLevel" clearable placeholder="等级" style="width: 140px">
          <el-option label="提示" value="INFO" />
          <el-option label="低" value="LOW" />
          <el-option label="中" value="MEDIUM" />
          <el-option label="高" value="HIGH" />
          <el-option label="严重" value="CRITICAL" />
        </el-select>
        <el-select v-model="query.warningStatus" clearable placeholder="状态" style="width: 150px">
          <el-option label="待处理" value="OPEN" />
          <el-option label="已确认" value="ACKNOWLEDGED" />
          <el-option label="处理中" value="PROCESSING" />
          <el-option label="已解决" value="RESOLVED" />
          <el-option label="已忽略" value="IGNORED" />
          <el-option label="已关闭" value="CLOSED" />
        </el-select>
        <el-button type="primary" @click="searchWarnings">查询</el-button>
      </div>

      <el-table :data="warnings" stripe>
        <el-table-column label="预警编号" prop="warningNo" class-name="warning-number" min-width="268" />
        <el-table-column label="策略名称" min-width="156"><template #default="{ row }">{{ cleanText(row.strategyName) }}</template></el-table-column>
        <el-table-column label="标题" prop="warningTitle" min-width="174" />
        <el-table-column label="类型" min-width="112"><template #default="{ row }">{{ warningTypeText(row.warningType) }}</template></el-table-column>
        <el-table-column label="等级" width="76"><template #default="{ row }"><el-tag :type="warningLevelType(row.warningLevel)">{{ warningLevelText(row.warningLevel) }}</el-tag></template></el-table-column>
        <el-table-column label="指标值" width="118" align="right"><template #default="{ row }">{{ ratioText(row.metricValue) }}</template></el-table-column>
        <el-table-column label="阈值" width="118" align="right"><template #default="{ row }">{{ ratioText(row.thresholdValue) }}</template></el-table-column>
        <el-table-column label="状态" width="94"><template #default="{ row }"><el-tag :type="warningStatusType(row.warningStatus)">{{ warningStatusText(row.warningStatus) }}</el-tag></template></el-table-column>
        <el-table-column label="触发时间" width="160"><template #default="{ row }">{{ formatDateTimeMinute(row.triggerTime) }}</template></el-table-column>
        <el-table-column label="处理人" width="88"><template #default="{ row }">{{ row.handlerName || '-' }}</template></el-table-column>
        <el-table-column label="操作" width="72" fixed="right"><template #default="{ row }"><el-button link type="primary" @click="$router.push(`/operation/strategy-warnings/${row.warningId}`)">详情</el-button></template></el-table-column>
      </el-table>
      <el-pagination v-if="total > pageSize" class="warning-pages" background
        :current-page="pageNo" :page-size="pageSize" :total="total" layout="total, prev, pager, next, jumper"
        @update:current-page="loadWarnings" />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import type { EChartsOption } from 'echarts'
import BaseChart from '@/components/chart/BaseChart.vue'
import { getStrategyWarningDistribution, getStrategyWarnings, getStrategyWarningTrend } from '@/api/strategyRebalanceMonitor'
import { createPieOption } from '@/utils/chartOptions'
import type { StrategyWarning, WarningDistribution, WarningTrend } from '@/types/rebalanceMonitor'
import {
  cleanText,
  formatDateTimeMinute,
  formatPercent,
  normalizeRatio,
  warningLevelText,
  warningLevelType,
  warningStatusText,
  warningStatusType,
  warningTypeText,
} from '@/utils/format'

const loading = ref(false)
const warnings = ref<StrategyWarning[]>([])
const trends = ref<WarningTrend[]>([])
const distributions = ref<WarningDistribution[]>([])
const total = ref(0)
const pageSize = 10
const pageNo = ref(1)
const query = reactive({ keyword: '', warningLevel: '', warningStatus: '' })
let applied = { ...query }
let warningRequest = 0

const trendOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  legend: { top: 0 },
  grid: { left: 42, right: 16, top: 44, bottom: 32 },
  xAxis: { type: 'category', data: [...new Set(trends.value.map((item) => item.date || ''))] },
  yAxis: { type: 'value' },
  series: ['INFO', 'LOW', 'MEDIUM', 'HIGH', 'CRITICAL'].map((level) => ({
    name: warningLevelText(level),
    type: 'line',
    smooth: true,
    data: [...new Set(trends.value.map((item) => item.date || ''))].map((date) => trends.value.find((item) => item.date === date && item.warningLevel === level)?.count || 0),
  })),
}))

const distributionOption = computed<EChartsOption>(() =>
  createPieOption(
    '预警数量',
    distributions.value
      .filter((item) => item.dimension === 'type')
      .map((item) => ({ name: warningTypeText(item.code), value: item.count })),
  ),
)

onMounted(loadAll)

async function loadAll() {
  await Promise.all([loadWarnings(), loadCharts()])
}

function searchWarnings() {
  applied = { ...query }
  return loadWarnings(1)
}

async function loadWarnings(page = 1) {
  const request = ++warningRequest
  loading.value = true
  try {
    const res = await getStrategyWarnings({ ...applied, pageNo: page, pageSize })
    if (request !== warningRequest) return
    pageNo.value = page
    warnings.value = res.data.records || []
    total.value = res.data.total
  } finally {
    if (request === warningRequest) loading.value = false
  }
}

async function loadCharts() {
  const [trendRes, distributionRes] = await Promise.all([getStrategyWarningTrend(), getStrategyWarningDistribution()])
  trends.value = trendRes.data || []
  distributions.value = distributionRes.data || []
}

function ratioText(value?: number | string | null) {
  return value == null || value === '' ? '—' : formatPercent(normalizeRatio(value))
}
</script>

<style scoped>
.warning-page {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 16px;
}

.warning-page :deep(.warning-number .cell) {
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}

.warning-pages {
  margin-top: 16px;
  justify-content: flex-end;
  flex-wrap: wrap;
  row-gap: 12px;
}

.chart-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.filter-row {
  display: flex;
  gap: 12px;
  margin-bottom: 12px;
  flex-wrap: wrap;
}
</style>
