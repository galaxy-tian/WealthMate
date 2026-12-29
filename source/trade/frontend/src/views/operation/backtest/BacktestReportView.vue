<template>
  <div class="backtest-report-page" v-loading="loading" data-testid="backtest-report-page">
    <el-card class="operation-card report-header" shadow="never">
      <div>
        <div class="page-back-heading">
          <PageBack @click="$router.push(`/operation/backtests/${backtestId}`)" />
          <h2>{{ cleanText(detail?.backtestName) || '回测报告' }}</h2>
        </div>
        <p>{{ cleanText(detail?.strategyName) || '-' }} · {{ formatDate(detail?.startDate) }} ~ {{ formatDate(detail?.endDate) }}</p>
      </div>
      <div class="report-header__actions">
        <el-tag effect="light" type="success">{{ detail?.benchmarkName || '本地模拟基准' }}</el-tag>
      </div>
    </el-card>

    <el-alert
      title="本回测结果基于历史数据和本地模拟规则，不代表未来收益。"
      type="warning"
      :closable="false"
      show-icon
      data-testid="report-disclaimer"
    />

    <div class="report-grid">
      <el-card class="operation-card" shadow="never">
        <template #header><div class="operation-card-title">参数摘要</div></template>
        <el-descriptions :column="2" border>
          <el-descriptions-item label="初始资金">{{ formatMoney(detail?.initialAmount) }}</el-descriptions-item>
          <el-descriptions-item label="任务状态">{{ backtestStatusText(detail?.status) }}</el-descriptions-item>
          <el-descriptions-item label="调仓周期">{{ backtestCycleText(detail?.rebalanceCycle) }}</el-descriptions-item>
          <el-descriptions-item label="比较基准">{{ detail?.benchmarkName || backtestBenchmarkText(detail?.benchmarkType) }}</el-descriptions-item>
          <el-descriptions-item label="净值缺失">{{ missingNavMethodText(detail?.missingNavMethod) }}</el-descriptions-item>
          <el-descriptions-item label="最小基金数">{{ detail?.minFundCount || '-' }}</el-descriptions-item>
          <el-descriptions-item label="买入费率">{{ ratioText(detail?.buyFeeRate) }}</el-descriptions-item>
          <el-descriptions-item label="滑点假设">{{ ratioText(detail?.slippageRate) }}</el-descriptions-item>
        </el-descriptions>
      </el-card>

      <el-card class="operation-card" shadow="never">
        <template #header><div class="operation-card-title">结果摘要</div></template>
        <div class="metric-list">
          <OperationMetricCard v-for="item in metricRows" :key="item.title" v-bind="item" compact />
        </div>
      </el-card>
    </div>

    <el-card class="operation-card" shadow="never">
      <template #header><div class="operation-card-title">净值走势</div></template>
      <BaseChart title="净值与基准" :option="navOption" height="340" />
    </el-card>

    <div class="report-grid">
      <el-card class="operation-card" shadow="never">
        <template #header><div class="operation-card-title">最新资产配置</div></template>
        <el-table :data="latestAssets" stripe>
          <el-table-column label="资产类别" prop="assetName" />
          <el-table-column label="目标比例"><template #default="{ row }">{{ ratioText(row.targetRatio) }}</template></el-table-column>
          <el-table-column label="实际比例"><template #default="{ row }">{{ ratioText(row.actualRatio) }}</template></el-table-column>
          <el-table-column label="偏离"><template #default="{ row }">{{ ratioText(row.deviation) }}</template></el-table-column>
        </el-table>
      </el-card>

      <el-card class="operation-card" shadow="never">
        <template #header><div class="operation-card-title">最新持仓</div></template>
        <el-table :data="latestHoldings" stripe>
          <el-table-column label="基金" min-width="180">
            <template #default="{ row }">
              <strong>{{ cleanText(row.fundName) || '-' }}</strong>
              <p class="muted">{{ row.fundCode }} · {{ fundTypeText(row.fundType) }}</p>
            </template>
          </el-table-column>
          <el-table-column label="权重" width="100"><template #default="{ row }">{{ ratioText(row.weight) }}</template></el-table-column>
          <el-table-column label="市值" width="130"><template #default="{ row }">{{ formatMoney(row.marketValue) }}</template></el-table-column>
        </el-table>
      </el-card>
    </div>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { backtestCurve, navChart } from './backtestCurve'
import BaseChart from '@/components/chart/BaseChart.vue'
import { getBacktest, getBacktestAssetAllocation, getBacktestHoldings, getBacktestNav, getBacktestResult } from '@/api/backtest'
import type { StrategyBacktest, StrategyBacktestAssetSnapshot, StrategyBacktestHoldingSnapshot, StrategyBacktestMetrics, StrategyBacktestNavPoint } from '@/types/operation'
import {
  formatDecimal,
  backtestBenchmarkText,
  backtestCycleText,
  backtestStatusText,
  cleanText,
  formatDate,
  formatMoney,
  formatPercent,
  fundTypeText,
  missingNavMethodText,
  normalizeRatio,
  toNumber,
} from '@/utils/format'

const route = useRoute()
const loading = ref(false)
const backtestId = computed(() => Number(route.params.id))
const detail = ref<StrategyBacktest | null>(null)
const result = ref<StrategyBacktestMetrics | null>(null)
const navRows = ref<StrategyBacktestNavPoint[]>([])
const holdings = ref<StrategyBacktestHoldingSnapshot[]>([])
const assets = ref<StrategyBacktestAssetSnapshot[]>([])

const metricRows = computed(() => [
  { title: '累计收益', icon: 'bars', value: ratioText(result.value?.cumulativeReturn), valueClass: numberClass(result.value?.cumulativeReturn) },
  { title: '年化收益', icon: 'chart', value: ratioText(result.value?.annualReturn), valueClass: numberClass(result.value?.annualReturn) },
  { title: '基准收益', icon: 'target', value: ratioText(result.value?.benchmarkReturn), valueClass: numberClass(result.value?.benchmarkReturn) },
  { title: '超额收益', icon: 'coins', value: ratioText(result.value?.excessReturn), valueClass: numberClass(result.value?.excessReturn) },
  { title: '最大回撤', icon: 'down', value: ratioText(result.value?.maxDrawdown), valueClass: 'negative' },
  { title: '年化波动', icon: 'wave', value: ratioText(result.value?.annualVolatility ?? result.value?.volatility), valueClass: '' },
  { title: '夏普比率', icon: 'pie', value: numberText(result.value?.sharpeRatio), valueClass: '' },
  { title: '卡玛比率', icon: 'shield', value: numberText(result.value?.calmarRatio), valueClass: '' },
  { title: '胜率', icon: 'done', value: ratioText(result.value?.winRate), valueClass: '' },
  { title: '正收益日占比', icon: 'calendar', value: ratioText(result.value?.positiveDayRatio), valueClass: '' },
  { title: '调仓次数', icon: 'list', value: String(result.value?.rebalanceCount ?? 0), valueClass: '' },
  { title: '交易费用', icon: 'coins', value: formatMoney(result.value?.totalFee), valueClass: '' },
])

const curve = computed(() => backtestCurve(navRows.value, detail.value))
const navOption = computed(() => navChart(curve.value))

const latestAssetDate = computed(() => assets.value[0]?.snapshotDate)
const latestHoldingDate = computed(() => holdings.value[0]?.snapshotDate)
const latestAssets = computed(() => assets.value.filter((item) => item.snapshotDate === latestAssetDate.value))
const latestHoldings = computed(() => holdings.value.filter((item) => item.snapshotDate === latestHoldingDate.value))

async function loadPage() {
  if (!backtestId.value) return
  loading.value = true
  try {
    const [detailRes, resultRes, navRes, holdingRes, assetRes] = await Promise.all([
      getBacktest(backtestId.value),
      getBacktestResult(backtestId.value),
      getBacktestNav(backtestId.value),
      getBacktestHoldings(backtestId.value),
      getBacktestAssetAllocation(backtestId.value),
    ])
    detail.value = detailRes.data
    result.value = resultRes.data
    navRows.value = navRes.data || []
    holdings.value = holdingRes.data || []
    assets.value = assetRes.data || []
  } finally {
    loading.value = false
  }
}

function ratioText(value?: number | string | null) {
  return formatPercent(normalizeRatio(value))
}

function numberText(value?: number | string | null) {
  if (value === null || value === undefined || value === '') return '-'
  return formatDecimal(value)
}

function numberClass(value?: number | string | null) {
  return toNumber(value) >= 0 ? 'positive' : 'negative'
}

onMounted(loadPage)
</script>

<style scoped>
.backtest-report-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.report-header :deep(.el-card__body),
.report-header__actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.report-header :deep(.el-card__body) {
  justify-content: space-between;
}

.report-header h2 {
  margin: 0;
  color: #10243e;
  font-size: 22px;
}

.report-header p,
.muted {
  margin: 4px 0 0;
  color: #64748b;
  font-size: 12px;
}

.report-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.metric-list {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.positive {
  color: #c2410c !important;
}

.negative {
  color: #047857 !important;
}

@media (max-width: 1180px) {
  .report-grid {
    grid-template-columns: 1fr;
  }

  .metric-list {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
