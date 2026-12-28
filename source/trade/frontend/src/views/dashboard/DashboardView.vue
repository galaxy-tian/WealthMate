<template>
  <div class="dashboard-page">
    <dl class="summary">
      <div v-for="card in metricCards" :key="card.key">
        <dt>{{ card.label }}</dt>
        <dd>{{ card.value }}</dd>
        <small>{{ card.hint }}</small>
      </div>
    </dl>

    <el-row :gutter="16">
      <el-col :xl="8" :lg="8" :md="12" :sm="24" :xs="24">
        <ChartCard
          title="基金类型分布"
          description="按基金类型聚合"
          source="Dashboard / charts"
          :option="pieOption('基金类型', charts.fundTypeDistribution, (value) => fundTypeText(String(value || '')))"
          :empty="isEmpty(charts.fundTypeDistribution)"
          refreshable
          @refresh="loadDashboard"
        />
      </el-col>
      <el-col :xl="8" :lg="8" :md="12" :sm="24" :xs="24">
        <ChartCard
          title="产品风险等级"
          description="组合产品风险画像"
          source="Dashboard / charts"
          :option="pieOption('产品风险', charts.productRiskLevelDistribution, riskText)"
          :empty="isEmpty(charts.productRiskLevelDistribution)"
        />
      </el-col>
      <el-col :xl="8" :lg="8" :md="12" :sm="24" :xs="24">
        <ChartCard
          title="客户风险等级"
          description="客户风险承受能力分布"
          source="Dashboard / charts"
          :option="pieOption('客户风险', charts.customerRiskLevelDistribution, riskText)"
          :empty="isEmpty(charts.customerRiskLevelDistribution)"
        />
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :xl="8" :lg="8" :md="12" :sm="24" :xs="24">
        <ChartCard
          title="交易状态分布"
          description="交易单状态统计"
          :option="pieOption('交易状态', charts.tradeStatusDistribution, statusText)"
          :empty="isEmpty(charts.tradeStatusDistribution)"
        />
      </el-col>
      <el-col :xl="8" :lg="8" :md="12" :sm="24" :xs="24">
        <ChartCard
          title="近 7 天交易数量"
          description="按日期统计交易单数"
          :option="lineOption('交易数量', charts.recentTradeCountTrend, 'value')"
          :empty="isEmpty(charts.recentTradeCountTrend)"
        />
      </el-col>
      <el-col :xl="8" :lg="8" :md="12" :sm="24" :xs="24">
        <ChartCard
          title="近 7 天交易金额"
          description="按日期统计交易金额"
          :option="lineOption('交易金额', charts.recentTradeAmountTrend, 'amount')"
          :empty="isEmpty(charts.recentTradeAmountTrend)"
        />
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import ChartCard from '@/components/chart/ChartCard.vue'
import { getDashboardCharts, getDashboardSummary } from '@/api/dashboard'
import { createPieOption } from '@/utils/chartOptions'
import { fundTypeText, riskText, statusText } from '@/utils/format'
import type { ChartMetricItem, ChartTrendItem } from '@/types/common'
import type { DashboardCharts, DashboardSummary } from '@/types/dashboard'
import type { EChartsOption } from 'echarts'

const loading = ref(false)

const summary = reactive<DashboardSummary>({
  fundCount: 0,
  portfolioProductCount: 0,
  strategyCount: 0,
  customerCount: 0,
  wealthAccountCount: 0,
  tradeOrderCount: 0,
  todayTradeOrderCount: 0,
  pendingApprovalProductCount: 0,
  riskWarningCount: 0,
  failedDeliveryCount: 0,
})

const charts = reactive<DashboardCharts>({
  fundTypeDistribution: [],
  productRiskLevelDistribution: [],
  customerRiskLevelDistribution: [],
  tradeStatusDistribution: [],
  recentTradeCountTrend: [],
  recentTradeAmountTrend: [],
  productPerformanceTrend: [],
  warningTrend: [],
})

const metricCards = computed(() => [
  { key: 'fundCount', label: '基金总数', value: summary.fundCount, hint: '基金研究资产池' },
  { key: 'portfolioProductCount', label: '组合产品', value: summary.portfolioProductCount, hint: '已建组合产品' },
  { key: 'strategyCount', label: '策略数量', value: summary.strategyCount, hint: '策略管理模块' },
  { key: 'customerCount', label: '客户数量', value: summary.customerCount, hint: '客户与账户基础' },
  { key: 'tradeOrderCount', label: '交易单数', value: summary.tradeOrderCount, hint: `今日 ${summary.todayTradeOrderCount}` },
  { key: 'riskWarningCount', label: '风险预警', value: summary.riskWarningCount, hint: `失败交割 ${summary.failedDeliveryCount}` },
])

function isEmpty(list?: unknown[]) {
  return !Array.isArray(list) || list.length === 0
}

function pieOption(name: string, data: ChartMetricItem[], formatter: (value?: string | number | null) => string): EChartsOption {
  return createPieOption(
    name,
    (data || []).map((item) => ({
      ...item,
      name: formatter(item.name || item.code || ''),
    })),
  )
}

function lineOption(name: string, data: ChartTrendItem[], valueKey: 'value' | 'amount'): EChartsOption {
  return {
    tooltip: { trigger: 'axis' },
    grid: { left: 44, right: 24, top: 32, bottom: 42 },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: (data || []).map((item) => item.date),
    },
    yAxis: { type: 'value' },
    series: [
      {
        name,
        type: 'line',
        smooth: true,
        symbolSize: 7,
        areaStyle: {
          color: {
            type: 'linear',
            x: 0,
            y: 0,
            x2: 0,
            y2: 1,
            colorStops: [
              { offset: 0, color: 'rgba(37, 99, 235, 0.22)' },
              { offset: 1, color: 'rgba(37, 99, 235, 0.02)' },
            ],
          },
        },
        lineStyle: { width: 3, color: '#5931b5' },
        itemStyle: { color: '#5931b5' },
        data: (data || []).map((item) => Number(item[valueKey] ?? item.value ?? 0)),
      },
    ],
  }
}

async function loadDashboard() {
  loading.value = true
  try {
    const [summaryRes, chartsRes] = await Promise.all([getDashboardSummary(), getDashboardCharts()])
    Object.assign(summary, summaryRes.data || {})
    Object.assign(charts, chartsRes.data || {})
  } finally {
    loading.value = false
  }
}

onMounted(loadDashboard)
</script>

<style scoped>
.dashboard-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.dashboard-page :deep(.el-row) {
  align-items: stretch;
}

.dashboard-page :deep(.el-col) {
  display: flex;
  margin-bottom: 16px;
}

.dashboard-page :deep(.el-col > *) {
  width: 100%;
}

.summary {
  display:grid;
  margin:0 0 8px;
  grid-template-columns:repeat(6,minmax(0,1fr));
  gap:16px;
  font-size:14px;
  color:var(--muted);
}
.summary dd { color:var(--ink); font-size:24px; font-weight:600; margin:4px 0 }
.summary small { font-size:13px }
@media(max-width:980px) { .summary { grid-template-columns:repeat(3,minmax(0,1fr)) } }
@media(max-width:520px) { .summary { grid-template-columns:repeat(2,minmax(0,1fr)) } }
</style>
