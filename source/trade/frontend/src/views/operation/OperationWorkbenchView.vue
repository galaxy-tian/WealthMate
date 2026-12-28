<template>
  <div class="operation-page operation-workbench" v-loading="loading">
    <div class="workbench-top">
      <OperationMetricCard v-for="card in metricCards" :key="card.title" v-bind="card" />
    </div>

    <ResearchBriefReview />
    <section aria-label="待办与预警" class="workbench-tasks">
      <h2>待办与预警</h2>
      <div class="task-links">
        <button v-for="item in todoItems" :key="item.title" @click="item.action">
          {{ item.title }}
          <strong :class="{ pending: item.count > 0 }">{{ item.count }}</strong>
          <el-icon aria-hidden="true"><ArrowRight /></el-icon>
        </button>
      </div>
      <ValuationAction @completed="loadWorkbench" />
    </section>

    <div class="operation-chart-grid">
      <ChartCard
        title="资产规模趋势"
        source="/api/wealth-account-assets 聚合"
        :option="assetTrendOption"
        :empty="assetTrend.length === 0"
        height="220"
      />
      <ChartCard
        title="组合产品风险分布"
        source="/api/dashboard/charts.productRiskLevelDistribution"
        :option="metricPieOption('风险分布', productRiskData, String(summary.portfolioProductCount || 0))"
        :empty="!hasListData(productRiskData)"
        height="220"
      />
      <ChartCard
        title="策略运行状态"
        source="/api/dashboard/charts.strategyStatusDistribution"
        :option="statusChartOption"
        :empty="strategyStatusData.length === 0"
        height="220"
      />
    </div>

    <div class="workbench-bottom-grid">
      <DataTable :rows="rebalanceTasks" :total="rebalanceTasks.length" row-key="taskId" :pagination="false" :loading="loading">
        <template #header>
          <div class="operation-card-header">
            <div>
              <div class="operation-card-title">调仓任务</div>
            </div>
            <el-button link type="primary" @click="$router.push('/operation/rebalance/approval')">查看全部</el-button>
          </div>
        </template>
        <el-table-column label="任务名称" min-width="150">
          <template #default="{ row }">
            <strong>{{ rebalanceTaskNameText(row) }}</strong>
            <p class="operation-muted">{{ rebalanceProductMetaText(row) }}</p>
          </template>
        </el-table-column>
        <el-table-column label="触发原因" min-width="130" show-overflow-tooltip>
          <template #default="{ row }">{{ rebalanceReasonText(row.triggerReason) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }"><StatusTag :value="row.status" /></template>
        </el-table-column>
        <el-table-column label="提交时间" width="150">
          <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
        </el-table-column>
      </DataTable>

      <DataTable :rows="warnings" :total="warnings.length" row-key="id" :pagination="false" :loading="loading">
        <template #header>
          <div class="operation-card-header">
            <div>
              <div class="operation-card-title">策略预警</div>
            </div>
            <SourceTag source="/api/strategy-warnings" />
          </div>
        </template>
        <el-table-column label="策略" min-width="140">
          <template #default="{ row }">{{ cleanText(row.strategyName) || `策略 ${row.strategyId || '-'}` }}</template>
        </el-table-column>
        <el-table-column label="预警内容" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ cleanText(row.warningContent) || warningTypeText(row.warningType) }}</template>
        </el-table-column>
        <el-table-column label="等级" width="100">
          <template #default="{ row }"><el-tag :type="warningLevelType(row.warningLevel)" effect="light">{{ warningLevelText(row.warningLevel) }}</el-tag></template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }"><StatusTag :value="row.status" /></template>
        </el-table-column>
      </DataTable>

      <el-card class="operation-card trade-overview-card" shadow="never">
        <template #header>
          <div class="operation-card-header">
            <div>
              <div class="operation-card-title">交易概览</div>
            </div>
            <el-button link type="primary" @click="$router.push('/operation/trades')">更多交易数据</el-button>
          </div>
        </template>
        <div class="trade-overview-card__body">
          <div class="trade-overview-card__stats">
            <div><span>订单总数</span><strong>{{ summary.tradeOrderCount || 0 }}</strong></div>
            <div><span>策略数量</span><strong>{{ summary.strategyCount ?? 0 }}</strong></div>
            <div><span>失败交割</span><strong class="operation-danger">{{ summary.failedDeliveryCount || 0 }}</strong></div>
            <div><span>预警数量</span><strong class="operation-warning">{{ summary.riskWarningCount || 0 }}</strong></div>
          </div>
          <BaseChart
            :option="metricPieOption('订单状态', charts.tradeStatusDistribution, String(summary.tradeOrderCount || 0))"
            :empty="!hasListData(charts.tradeStatusDistribution)"
            height="230"
          />
        </div>
        <div class="operation-muted">数据截止：{{ latestDataDate }}</div>
      </el-card>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, reactive, ref } from 'vue'
import { useUserStore } from '@/stores/user'
import { isAdminRole } from '@/utils/workspaceAccess'
import { useRouter } from 'vue-router'
import { ArrowRight } from '@element-plus/icons-vue'
import ResearchBriefReview from '@/components/ResearchBriefReview.vue'
import ValuationAction from '@/components/common/ValuationAction.vue'
import BaseChart from '@/components/chart/BaseChart.vue'
import ChartCard from '@/components/chart/ChartCard.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import StatusTag from '@/components/common/StatusTag.vue'
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import DataTable from '@/components/table/DataTable.vue'
import { getOperationDashboardCharts, getOperationDashboardSummary } from '@/api/operationDashboard'
import { getPortfolioProducts } from '@/api/portfolio'
import { getRebalanceTasks } from '@/api/rebalance'
import { getStrategyWarnings } from '@/api/strategy'
import { getOperationTradeCharts } from '@/api/operationTrade'
import { cleanText, formatDate, formatSummaryMoney, rebalanceProductMetaText, rebalanceReasonText, rebalanceTaskNameText, riskText, statusText, toNumber, warningLevelText, warningLevelType, warningTypeText } from '@/utils/format'
import type { EChartsOption } from 'echarts'
import { chartTheme } from '@/utils/chartTheme'
import { hasListData, metricPieOption, trendLineOption } from '@/utils/operationChart'
import type { ChartMetricItem, ChartTrendItem } from '@/types/common'
import type { OperationDashboardCharts, OperationDashboardSummary, OperationTradeCharts, RebalanceTask, StrategyWarning } from '@/types/operation'

const router = useRouter()
const user = useUserStore()
const reviewing = computed(() => isAdminRole(user.roles))
const loading = ref(false)
const rebalanceTasks = ref<RebalanceTask[]>([])
const warnings = ref<StrategyWarning[]>([])
const tradeCharts = ref<OperationTradeCharts | null>(null)
const assetTrend = ref<ChartTrendItem[]>([])

const summary = reactive<OperationDashboardSummary>({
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
  runningStrategyCount: 0,
  pendingRebalanceTaskCount: 0,
  totalAccountAsset: 0,
})

const charts = reactive<OperationDashboardCharts>({
  fundTypeDistribution: [],
  productRiskLevelDistribution: [],
  customerRiskLevelDistribution: [],
  tradeStatusDistribution: [],
  recentTradeCountTrend: [],
  recentTradeAmountTrend: [],
  productPerformanceTrend: [],
  warningTrend: [],
})

const strategyStatusData = computed<ChartMetricItem[]>(() => {
  return (charts.strategyStatusDistribution || []).map(row => ({
    ...row, name: statusText(row.code || row.name || 'UNKNOWN'),
  }))
})

const productRiskData = computed<ChartMetricItem[]>(() =>
  (charts.productRiskLevelDistribution || []).map((item) => ({
    ...item,
    name: riskText(item.name || item.code || ''),
  })),
)

const assetTrendOption = computed<EChartsOption>(() => ({
  ...trendLineOption('账户总资产', assetTrend.value),
  tooltip: { ...chartTheme.tooltip, trigger: 'axis', confine: true },
  grid: { top: 20, right: 22, bottom: 16, left: 4, containLabel: true },
  xAxis: {
    type: 'category',
    boundaryGap: false,
    data: assetTrend.value.map((item) => String(item.date || '')),
    axisTick: { show: false },
    axisLine: chartTheme.axis.axisLine,
    axisLabel: {
      ...chartTheme.axis.axisLabel,
      hideOverlap: true,
      formatter: (date: string) => date.replace(/^\d{4}-/, ''),
    },
  },
  yAxis: {
    type: 'value', scale: true, splitNumber: 4,
    axisLabel: chartTheme.axis.axisLabel,
    splitLine: { lineStyle: { color: '#e7ecf2' } },
  },
}))

const statusChartOption = computed<EChartsOption>(() => ({
  tooltip: { ...chartTheme.tooltip, trigger: 'axis', confine: true },
  grid: { top: 16, right: 32, bottom: 16, left: 4, containLabel: true },
  xAxis: {
    type: 'value', minInterval: 1, splitNumber: 5,
    axisLabel: chartTheme.axis.axisLabel,
    splitLine: chartTheme.axis.splitLine,
  },
  yAxis: {
    type: 'category', data: strategyStatusData.value.map((row) => row.name || '未分类'),
    axisLabel: { ...chartTheme.axis.axisLabel, margin: 12 },
    axisTick: { show: false },
    axisLine: chartTheme.axis.axisLine,
  },
  series: [{
    type: 'bar', name: '策略状态', barMaxWidth: 13,
    itemStyle: { color: '#89a5bd' },
    label: { show: true, position: 'right', distance: 7, color: '#465970' },
    data: strategyStatusData.value.map((row) => toNumber(row.value)),
  }],
}))

const metricCards = computed(() => [
  { title: '组合产品总数', value: summary.portfolioProductCount || 0 },
  { title: '运行中策略', value: summary.runningStrategyCount ?? 0 },
  { title: '待审批调仓任务', value: summary.pendingRebalanceTaskCount || 0 },
  { title: '最近订单日委托', value: summary.latestOrderCount || 0, detail: latestDataDate.value },
  { title: '账户总资产', value: `${formatSummaryMoney(summary.totalAccountAsset)} 元` },
])

const todoItems = computed(() => [
  {
    title: reviewing.value ? '调仓审批' : '调仓审批进度',
    count: summary.pendingRebalanceTaskCount || 0,
    action: () => router.push('/operation/rebalance/approval'),
  },
  {
    title: '策略预警',
    count: summary.riskWarningCount || 0,
    action: () => router.push('/operation/strategy-warnings'),
  },
  {
    title: '交易差错',
    count: summary.pendingErrorCount || 0,
    action: () => router.push('/operation/trade-errors'),
  },
  {
    title: reviewing.value ? '产品审核' : '产品审核进度',
    count: summary.pendingApprovalProductCount || 0,
    action: () => router.push('/operation/products/approvals'),
  },
])

const latestDataDate = computed(() => summary.lastOrderDate || '—')

async function loadWorkbench() {
  loading.value = true
  try {
    const [summaryRes, chartsRes, rebalanceRes, warningRes, tradeChartRes, productRes] = await Promise.all([
      getOperationDashboardSummary().catch(() => null),
      getOperationDashboardCharts().catch(() => null),
      getRebalanceTasks({ pageNo: 1, pageSize: 100 }).catch(() => null),
      getStrategyWarnings({ pageNo: 1, pageSize: 100 }).catch(() => null),
      getOperationTradeCharts({ days: 30 }).catch(() => null),
      getPortfolioProducts({ pageNo: 1, pageSize: 1 }).catch(() => null),
    ])
    Object.assign(summary, summaryRes?.data || {})
    Object.assign(charts, chartsRes?.data || {})
    rebalanceTasks.value = (rebalanceRes?.data?.records || []).filter(row => ['SUBMITTED','UNDER_REVIEW','APPROVED','ORDER_GENERATED','EXECUTING'].includes(String(row.status))).slice(0, 5)
    warnings.value = (warningRes?.data?.records || []).filter(row => ['OPEN','ACKNOWLEDGED','PROCESSING'].includes(String(row.status))).slice(0, 5)
    tradeCharts.value = tradeChartRes?.data || null
    if (productRes?.data?.total !== undefined) {
      summary.portfolioProductCount = productRes.data.total
    }
    assetTrend.value = (charts.accountAssetTrend || []).slice().reverse()
  } finally {
    loading.value = false
  }
}

function refreshWorkbench() {
  if (!document.hidden && !loading.value) void loadWorkbench()
}
onMounted(() => {
  void loadWorkbench()
  window.addEventListener('focus', refreshWorkbench)
})
onUnmounted(() => window.removeEventListener('focus', refreshWorkbench))
</script>

<style scoped>
.workbench-top {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr)) minmax(0, 1.45fr);
  padding-block: 4px;
}
.workbench-tasks {
  display: flex;
  align-items: center;
  gap: clamp(20px, 4vw, 68px);
  border-top: 1px solid var(--rule);
  padding-top: 16px;
}
.operation-workbench .workbench-tasks h2 {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
}
.task-links {
  flex: 1;
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 8px 24px;
}
.task-links button {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 4px 0;
  color: var(--ink);
  background: none;
  border: 0;
  cursor: pointer;
  font: inherit;
  font-size: 14px;
}
.task-links button:hover, .task-links button:focus-visible { color: var(--fp); }
.task-links strong {
  font-size: 17px;
  font-weight: 600;
}
.task-links .pending { color: var(--zh-danger); }
.task-links i { color: var(--muted); font-size: 12px; }

.operation-chart-grid :deep(.chart-card),
.operation-chart-grid :deep(.chart-card > .el-card__body) {
  min-width: 0;
  max-width: 100%;
}
.operation-chart-grid :deep(.chart-card > .el-card__body) {
  overflow: clip;
}

.workbench-bottom-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.1fr) minmax(0, 1fr);
  gap: 16px;
}
.workbench-bottom-grid :deep(.operation-card-header) { width: 100%; }
.workbench-bottom-grid :deep(.operation-muted) { margin: 4px 0 0; }
.trade-overview-card { grid-column: 1 / -1; }
.trade-overview-card__body {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 28px;
  align-items: center;
}
.trade-overview-card__stats {
  display: grid;
  gap: 12px;
}
.trade-overview-card__stats div {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 8px;
  border-bottom: 1px solid var(--rule);
}
.trade-overview-card__stats span { color: var(--muted); }

@media (min-width: 1700px) {
  .workbench-bottom-grid { grid-template-columns: minmax(0, 1.12fr) minmax(0, 1fr) minmax(370px, 0.8fr); }
  .trade-overview-card { grid-column: auto; }
  .trade-overview-card__body { grid-template-columns: minmax(120px, .7fr) minmax(200px, 1.3fr); gap: 12px; }
}
@media (min-width: 1040px) {
  .operation-workbench .operation-chart-grid { grid-template-columns: minmax(0, 1.2fr) minmax(0, 1fr) minmax(0, 1fr); }
}
@media (max-width: 1150px) {
  .workbench-bottom-grid { grid-template-columns: minmax(0, 1fr); }
}
@media (min-width: 761px) and (max-width: 1039px) {
  .operation-chart-grid :deep(.chart-card:first-child) { grid-column: 1 / -1; }
}
@media (max-width: 800px) {
  .workbench-tasks { display: block; }
  .task-links { margin-top: 8px; grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 540px) {
  .trade-overview-card__body { grid-template-columns: minmax(0, 1fr); }
}
</style>
