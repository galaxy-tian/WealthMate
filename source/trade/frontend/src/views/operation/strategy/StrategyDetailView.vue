<template>
  <div class="strategy-detail-page" v-loading="loading">
    <el-card class="operation-card detail-hero" shadow="never">
      <div>
        <div class="detail-hero__tags">
          <el-tag effect="light">{{ strategyTypeText(detail?.strategyType) }}</el-tag>
          <el-tag :type="riskType(detail?.riskLevel)" effect="light">{{ riskText(detail?.riskLevel) }}</el-tag>
          <el-tag :type="strategyStatusType(detail?.status)" effect="light">{{ strategyStatusText(detail?.status) }}</el-tag>
          <el-tag effect="plain">第 {{ detail?.version || 1 }} 版</el-tag>
        </div>
        <div class="page-back-heading">
          <PageBack @click="$router.push('/operation/strategies')" />
          <h2>{{ cleanText(detail?.strategyName) || '策略详情' }}</h2>
        </div>
        <p>{{ detail?.strategyCode }} · {{ cleanText(detail?.investmentObjective) || cleanText(detail?.description) || '多资产配置策略' }}</p>
      </div>
      <div class="detail-hero__actions">
        <el-button :icon="EditPen" @click="$router.push(`/operation/strategies/${strategyId}/edit`)">编辑策略</el-button>
        <el-button type="primary" :icon="Tickets" @click="$router.push(`/operation/strategies/${strategyId}/funds`)">管理成分基金</el-button>
      </div>
    </el-card>

    <div class="metric-grid">
      <OperationMetricCard v-for="item in metrics" :key="item.title" v-bind="item" />
    </div>

    <div class="chart-grid">
      <ChartCard
        title="净值与基准走势"
        :option="multiLineOption(navSeries)"
        :empty="performance.length === 0"
        height="320"
      />
      <ChartCard
        title="累计收益"
        :option="trendLineOption('累计收益', cumulativeReturnLine)"
        :empty="cumulativeReturnLine.length === 0"
        height="320"
      />
      <ChartCard
        title="大类资产配置"
        :option="metricPieOption('大类资产', assetAllocationPie, '100%')"
        :empty="assetAllocationPie.length === 0"
        height="300"
      />
      <ChartCard
        title="基金权重"
        :option="metricPieOption('基金权重', holdingWeightPie, '100%')"
        :empty="holdingWeightPie.length === 0"
        height="300"
      />
      <ChartCard
        title="收益贡献"
        :option="metricBarOption('收益贡献', holdingContributionBar)"
        :empty="holdingContributionBar.length === 0"
        height="300"
      />
      <el-card class="operation-card risk-card" shadow="never">
        <template #header><div class="operation-card-title">风险指标</div></template>
        <div class="risk-grid">
          <div><span>年化收益</span><strong>{{ formatPercent(normalizeRatio(riskMetric?.annualReturn)) }}</strong></div>
          <div><span>年化波动</span><strong>{{ formatPercent(normalizeRatio(riskMetric?.annualVolatility)) }}</strong></div>
          <div><span>最大回撤</span><strong>{{ formatPercent(normalizeRatio(riskMetric?.maxDrawdown)) }}</strong></div>
          <div><span>夏普比率</span><strong>{{ formatNumber(riskMetric?.sharpeRatio) }}</strong></div>
          <div><span>索提诺比率</span><strong>{{ formatNumber(riskMetric?.sortinoRatio) }}</strong></div>
          <div><span>卡玛比率</span><strong>{{ formatNumber(riskMetric?.calmarRatio) }}</strong></div>
        </div>
      </el-card>
    </div>

    <el-card class="operation-card" shadow="never">
      <template #header>
        <div class="operation-card-header">
          <div>
            <div class="operation-card-title">资产配置明细</div>
          </div>
        </div>
      </template>
      <el-table :data="assetAllocations" stripe>
        <el-table-column label="资产类别" min-width="180">
          <template #default="{ row }">{{ assetTypeText(row.assetType) }}</template>
        </el-table-column>
        <el-table-column label="目标比例" width="130">
          <template #default="{ row }">{{ percentText(row.targetRatio) }}</template>
        </el-table-column>
        <el-table-column label="下限" width="120">
          <template #default="{ row }">{{ percentText(row.lowerLimit) }}</template>
        </el-table-column>
        <el-table-column label="上限" width="120">
          <template #default="{ row }">{{ percentText(row.upperLimit) }}</template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card class="operation-card" shadow="never">
      <template #header>
        <div class="operation-card-header">
          <div>
            <div class="operation-card-title">成分基金</div>
          </div>
          <el-button type="primary" :icon="Tickets" @click="$router.push(`/operation/strategies/${strategyId}/funds`)">调整成分基金</el-button>
        </div>
      </template>
      <el-table :data="holdings" stripe>
        <el-table-column label="基金代码" prop="fundCode" width="120" />
        <el-table-column label="基金名称" min-width="220">
          <template #default="{ row }">
            <strong>{{ cleanText(row.fundName) || '-' }}</strong>
            <p class="muted">{{ cleanText(row.companyName) || '基金管理人' }}</p>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="110">
          <template #default="{ row }">{{ fundTypeText(row.fundType) || '-' }}</template>
        </el-table-column>
        <el-table-column label="风险" width="110">
          <template #default="{ row }"><el-tag :type="riskType(row.riskLevel)" effect="light">{{ riskText(row.riskLevel) }}</el-tag></template>
        </el-table-column>
        <el-table-column label="目标权重" width="110">
          <template #default="{ row }">{{ percentText(row.targetWeight) }}</template>
        </el-table-column>
        <el-table-column label="角色" width="130">
          <template #default="{ row }">{{ strategyRoleTypeText(row.roleType) }}</template>
        </el-table-column>
        <el-table-column label="指标日期" width="120">
          <template #default="{ row }">{{ row.metricDate || '—' }}</template>
        </el-table-column>
        <el-table-column label="近252期收益" width="120">
          <template #default="{ row }">{{ formatPercent(row.return1y) }}</template>
        </el-table-column>
        <el-table-column label="最大回撤" width="120">
          <template #default="{ row }">{{ formatPercent(row.maxDrawdown) }}</template>
        </el-table-column>
        <el-table-column label="因子评分" width="110">
          <template #default="{ row }">{{ formatNumber(row.factorScore) }}</template>
        </el-table-column>
        <el-table-column label="风格" width="120">
          <template #default="{ row }">{{ styleNameText(row.primaryStyle) }}</template>
        </el-table-column>
        <el-table-column label="筛选理由" min-width="240">
          <template #default="{ row }">{{ cleanText(row.selectionReason) || '纳入策略基金池' }}</template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card class="operation-card linked-card" shadow="never">
      <div>
        <span>关联组合产品</span>
        <strong>0 个</strong>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { EditPen, Tickets } from '@element-plus/icons-vue'
import ChartCard from '@/components/chart/ChartCard.vue'
import { getStrategyAssetAllocation, getStrategyCharts, getStrategyDetail, getStrategyFunds, getStrategyPerformance, getStrategyRiskMetric } from '@/api/strategy'
import type { ChartMetricItem, ChartTrendItem } from '@/types/common'
import type { StrategyAssetAllocation, StrategyCharts, StrategyDetail, StrategyHolding, StrategyPerformance, StrategyRiskMetric } from '@/types/operation'
import { formatDecimal, assetTypeText, cleanText, formatPercent, fundTypeText, normalizeRatio, riskText, riskType, statusText, strategyRoleTypeText, strategyStatusText, strategyStatusType, strategyTypeText, styleNameText, toNumber } from '@/utils/format'
import { metricBarOption, metricPieOption, multiLineOption, trendLineOption } from '@/utils/operationChart'

const route = useRoute()
const loading = ref(false)
const detail = ref<StrategyDetail | null>(null)
const charts = ref<StrategyCharts | null>(null)
const assetAllocations = ref<StrategyAssetAllocation[]>([])
const holdings = ref<StrategyHolding[]>([])
const performance = ref<StrategyPerformance[]>([])
const riskMetric = ref<StrategyRiskMetric | null>(null)
const strategyId = computed(() => Number(route.params.id))

const metrics = computed(() => [
  { title: '目标年化收益', icon: 'target', value: formatPercent(normalizeRatio(detail.value?.targetReturn)) },
  { title: '最大回撤约束', icon: 'down', value: formatPercent(-Math.abs(normalizeRatio(detail.value?.maxDrawdownLimit))) },
  { title: '投资期限', icon: 'calendar', value: detail.value?.investmentHorizon || '-' },
  { title: '适用客户', icon: 'shield', value: cleanText(detail.value?.applicableCustomer) || '-' },
  { title: '成分基金', icon: 'pie', value: `${holdings.value.length} 只` },
  { title: '更新时间', icon: 'clock', value: detail.value?.updatedAt?.slice(0, 10) || detail.value?.createdAt?.slice(0, 10) || '-' },
])
const assetAllocationPie = computed<ChartMetricItem[]>(() =>
  (charts.value?.assetAllocationPie?.length ? charts.value.assetAllocationPie : assetAllocations.value.map((item) => ({
    name: assetTypeText(item.assetType),
    value: normalizeRatio(item.targetRatio),
  }))) || [],
)
const holdingWeightPie = computed<ChartMetricItem[]>(() =>
  (charts.value?.holdingWeightPie?.length ? charts.value.holdingWeightPie : holdings.value.map((item) => ({
    name: cleanText(item.fundName) || String(item.fundId),
    value: normalizeRatio(item.targetWeight),
  }))) || [],
)
const holdingContributionBar = computed<ChartMetricItem[]>(() => charts.value?.holdingContributionBar || [])
const cumulativeReturnLine = computed<ChartTrendItem[]>(() =>
  (charts.value?.cumulativeReturnLine?.length ? charts.value.cumulativeReturnLine : performance.value.map((item) => ({
    date: item.performanceDate || '',
    value: normalizeRatio(item.cumulativeReturn),
  }))) || [],
)
const navSeries = computed(() => [
  {
    name: '策略净值',
    data: performance.value.map((item) => ({ date: item.performanceDate || '', value: toNumber(item.navValue) })),
  },
  {
    name: '基准净值',
    data: performance.value.map((item) => ({ date: item.performanceDate || '', value: toNumber(item.benchmarkNav) })),
  },
])

function percentText(value?: number | string | null) {
  if (value === null || value === undefined || value === '') return '-'
  return `${formatDecimal(normalizeRatio(value))}%`
}

function formatNumber(value?: number | string | null) {
  if (value === null || value === undefined || value === '') return '-'
  return formatDecimal(value)
}

async function loadPage() {
  loading.value = true
  try {
    const [detailRes, chartsRes, allocationRes, holdingRes, performanceRes, riskRes] = await Promise.all([
      getStrategyDetail(strategyId.value),
      getStrategyCharts(strategyId.value).catch(() => null),
      getStrategyAssetAllocation(strategyId.value).catch(() => null),
      getStrategyFunds(strategyId.value).catch(() => null),
      getStrategyPerformance(strategyId.value).catch(() => null),
      getStrategyRiskMetric(strategyId.value).catch(() => null),
    ])
    detail.value = detailRes.data
    charts.value = chartsRes?.data || null
    assetAllocations.value = allocationRes?.data || detailRes.data.assetAllocations || []
    holdings.value = holdingRes?.data || detailRes.data.holdings || []
    performance.value = performanceRes?.data || detailRes.data.performance || []
    riskMetric.value = riskRes?.data || detailRes.data.riskMetric || null
  } finally {
    loading.value = false
  }
}

onMounted(loadPage)
</script>

<style scoped>
.strategy-detail-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.detail-hero :deep(.el-card__body),
.detail-hero__actions,
.operation-card-header {
  display: flex;
  align-items: center;
  gap: 12px;
}

.detail-hero :deep(.el-card__body),
.operation-card-header {
  justify-content: space-between;
}

.detail-hero__actions { flex: 0 0 auto; flex-wrap: wrap; }
.detail-hero__actions .el-button + .el-button { margin-left: 0; }
@media (max-width: 1080px) {
  .detail-hero :deep(.el-card__body) { flex-wrap: wrap; }
}

.detail-hero__tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;
}

.detail-hero h2 {
  margin: 0;
  color: #10243e;
  font-size: 24px;
}

.detail-hero p,
.muted {
  margin: 4px 0 0;
  color: #64748b;
  font-size: 13px;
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

.risk-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.risk-grid div {
  padding: 16px;
  border: 1px solid #e6edf6;
  border-radius: 8px;
  background: #f8fbff;
}

.risk-grid span,
.risk-grid strong {
  display: block;
}

.risk-grid span {
  color: #64748b;
  font-size: 13px;
}

.risk-grid strong {
  margin-top: 8px;
  color: #10243e;
  font-size: 20px;
}

.linked-card span,
.linked-card strong {
  display: block;
}

.linked-card span {
  color: #64748b;
}

.linked-card strong {
  margin-top: 8px;
  color: #10243e;
  font-size: 24px;
}

@media (max-width: 1280px) {
  .metric-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 980px) {
  .chart-grid {
    grid-template-columns: 1fr;
  }

  .detail-hero :deep(.el-card__body),
  .operation-card-header {
    align-items: stretch;
    flex-direction: column;
  }
}
@media (max-width: 920px) {
  .metric-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
</style>
