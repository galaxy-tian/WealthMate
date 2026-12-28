<template>
  <div class="backtest-detail-page" v-loading="loading" data-testid="backtest-detail-page">
    <el-card class="operation-card header-card" shadow="never">
      <div>
        <div class="page-back-heading">
          <PageBack @click="$router.push('/operation/strategy-backtests')" />
          <h2>{{ cleanText(detail?.backtestName) || '回测详情' }}</h2>
        </div>
        <p>{{ cleanText(detail?.strategyName) || '-' }} · {{ formatDate(detail?.startDate) }} ~ {{ formatDate(detail?.endDate) }} · {{ detail?.benchmarkName || '本地模拟基准' }}</p>
      </div>
      <div class="header-actions">
        <el-tag :type="backtestStatusType(detail?.status)" effect="light">{{ backtestStatusText(detail?.status) }}</el-tag>
        <el-button type="primary" @click="$router.push(`/operation/backtests/${backtestId}/report`)">查看报告</el-button>
      </div>
    </el-card>

    <div class="metric-grid" data-testid="metric-cards">
      <OperationMetricCard v-for="item in metricCards" :key="item.title" v-bind="item" />
    </div>

    <div class="chart-grid">
      <el-card class="operation-card" shadow="never" data-testid="nav-chart">
        <template #header><div class="operation-card-title">净值与基准</div></template>
        <BaseChart title="净值与基准" :option="navOption" height="340" />
      </el-card>
      <el-card class="operation-card" shadow="never" data-testid="drawdown-chart">
        <template #header><div class="operation-card-title">回撤曲线</div></template>
        <BaseChart title="回撤曲线" :option="drawdownOption" height="340" />
      </el-card>
    </div>

    <el-card class="operation-card" shadow="never">
      <el-descriptions :column="4" border>
        <el-descriptions-item label="初始资金">{{ formatMoney(detail?.initialAmount) }}</el-descriptions-item>
        <el-descriptions-item label="调仓周期">{{ backtestCycleText(detail?.rebalanceCycle) }}</el-descriptions-item>
        <el-descriptions-item label="比较基准">{{ detail?.benchmarkName || backtestBenchmarkText(detail?.benchmarkType) }}</el-descriptions-item>
        <el-descriptions-item label="净值缺失">{{ missingNavMethodText(detail?.missingNavMethod) }}</el-descriptions-item>
        <el-descriptions-item label="交易次数">{{ result?.tradeCount || detail?.tradeCount || 0 }}</el-descriptions-item>
        <el-descriptions-item label="调仓次数">{{ result?.rebalanceCount || detail?.rebalanceCount || 0 }}</el-descriptions-item>
        <el-descriptions-item label="总费用">{{ formatMoney(result?.totalFee || detail?.totalFee) }}</el-descriptions-item>
        <el-descriptions-item label="换手率">{{ ratioText(result?.turnoverRate || detail?.turnoverRate) }}</el-descriptions-item>
      </el-descriptions>
    </el-card>

    <el-tabs v-model="activeTab" class="detail-tabs">
      <el-tab-pane label="持仓快照" name="holdings">
        <el-card class="operation-card" shadow="never" data-testid="holding-table">
          <el-table :data="holdings" stripe height="420">
            <el-table-column label="日期" prop="snapshotDate" width="115" />
            <el-table-column label="基金" min-width="220">
              <template #default="{ row }">
                <strong>{{ cleanText(row.fundName) || '-' }}</strong>
                <p class="muted">{{ row.fundCode }} · {{ fundTypeText(row.fundType) }}</p>
              </template>
            </el-table-column>
            <el-table-column label="市值" width="130"><template #default="{ row }">{{ formatMoney(row.marketValue) }}</template></el-table-column>
            <el-table-column label="实际权重" width="115"><template #default="{ row }">{{ ratioText(row.weight) }}</template></el-table-column>
            <el-table-column label="目标权重" width="115"><template #default="{ row }">{{ ratioText(row.targetWeight) }}</template></el-table-column>
            <el-table-column label="偏离" width="115"><template #default="{ row }">{{ ratioText(row.deviation) }}</template></el-table-column>
            <el-table-column label="浮动盈亏" width="130"><template #default="{ row }">{{ formatMoney(row.floatingProfit) }}</template></el-table-column>
          </el-table>
        </el-card>
      </el-tab-pane>
      <el-tab-pane label="调仓交易" name="trades">
        <el-card class="operation-card" shadow="never" data-testid="trade-table">
          <el-table :data="trades" stripe height="420">
            <el-table-column label="日期" prop="tradeDate" width="115" />
            <el-table-column label="基金" min-width="220">
              <template #default="{ row }">
                <strong>{{ cleanText(row.fundName) || '-' }}</strong>
                <p class="muted">{{ row.fundCode }}</p>
              </template>
            </el-table-column>
            <el-table-column label="方向" width="110"><template #default="{ row }">{{ backtestTradeDirectionText(row.tradeDirection) }}</template></el-table-column>
            <el-table-column label="原因" width="120" show-overflow-tooltip>
              <template #default="{ row }">{{ toChineseBusinessText(row.tradeReason) }}</template>
            </el-table-column>
            <el-table-column label="金额" width="130"><template #default="{ row }">{{ formatMoney(row.tradeAmount) }}</template></el-table-column>
            <el-table-column label="费用" width="120"><template #default="{ row }">{{ formatMoney(row.feeAmount) }}</template></el-table-column>
            <el-table-column label="成交净值" width="110"><template #default="{ row }">{{ numberText(row.tradeNav) }}</template></el-table-column>
            <el-table-column label="换手" width="105"><template #default="{ row }">{{ ratioText(row.turnoverRate) }}</template></el-table-column>
          </el-table>
        </el-card>
      </el-tab-pane>
      <el-tab-pane label="资产配置" name="assets">
        <el-card class="operation-card" shadow="never" data-testid="asset-table">
          <el-table :data="assets" stripe height="420">
            <el-table-column label="日期" prop="snapshotDate" width="115" />
            <el-table-column label="资产类别" prop="assetName" min-width="180" />
            <el-table-column label="目标比例" width="120"><template #default="{ row }">{{ ratioText(row.targetRatio) }}</template></el-table-column>
            <el-table-column label="实际比例" width="120"><template #default="{ row }">{{ ratioText(row.actualRatio) }}</template></el-table-column>
            <el-table-column label="偏离" width="120"><template #default="{ row }">{{ ratioText(row.deviation) }}</template></el-table-column>
            <el-table-column label="市值" width="150"><template #default="{ row }">{{ formatMoney(row.marketValue) }}</template></el-table-column>
          </el-table>
        </el-card>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { backtestCurve, navChart, drawdownChart } from './backtestCurve'
import BaseChart from '@/components/chart/BaseChart.vue'
import { getBacktest, getBacktestAssetAllocation, getBacktestHoldings, getBacktestNav, getBacktestResult, getBacktestTrades } from '@/api/backtest'
import type {
  StrategyBacktest,
  StrategyBacktestAssetSnapshot,
  StrategyBacktestHoldingSnapshot,
  StrategyBacktestMetrics,
  StrategyBacktestNavPoint,
  StrategyBacktestTrade,
} from '@/types/operation'
import {
  formatDecimal,
  backtestBenchmarkText,
  backtestCycleText,
  backtestStatusText,
  backtestStatusType,
  backtestTradeDirectionText,
  cleanText,
  formatDate,
  formatMoney,
  formatPercent,
  fundTypeText,
  missingNavMethodText,
  normalizeRatio,
  toChineseBusinessText,
  toNumber,
} from '@/utils/format'

const route = useRoute()
const loading = ref(false)
const activeTab = ref('holdings')
const detail = ref<StrategyBacktest | null>(null)
const result = ref<StrategyBacktestMetrics | null>(null)
const navRows = ref<StrategyBacktestNavPoint[]>([])
const holdings = ref<StrategyBacktestHoldingSnapshot[]>([])
const trades = ref<StrategyBacktestTrade[]>([])
const assets = ref<StrategyBacktestAssetSnapshot[]>([])
const backtestId = computed(() => Number(route.params.id))

const metricCards = computed(() => [
  { title: '累计收益', icon: 'bars', value: ratioText(result.value?.cumulativeReturn ?? detail.value?.cumulativeReturn), valueClass: numberClass(result.value?.cumulativeReturn ?? detail.value?.cumulativeReturn) },
  { title: '年化收益', icon: 'chart', value: ratioText(result.value?.annualReturn ?? detail.value?.annualReturn), valueClass: numberClass(result.value?.annualReturn ?? detail.value?.annualReturn) },
  { title: '近三月收益', icon: 'calendar', value: ratioText(result.value?.return3m), valueClass: numberClass(result.value?.return3m) },
  { title: '基准收益', icon: 'target', value: ratioText(result.value?.benchmarkReturn ?? detail.value?.benchmarkReturn), valueClass: numberClass(result.value?.benchmarkReturn ?? detail.value?.benchmarkReturn) },
  { title: '超额收益', icon: 'coins', value: ratioText(result.value?.excessReturn ?? detail.value?.excessReturn), valueClass: numberClass(result.value?.excessReturn ?? detail.value?.excessReturn) },
  { title: '最大回撤', icon: 'down', value: ratioText(result.value?.maxDrawdown ?? detail.value?.maxDrawdown), valueClass: 'negative' },
  { title: '年化波动', icon: 'wave', value: ratioText(result.value?.annualVolatility ?? result.value?.volatility ?? detail.value?.volatility), valueClass: '' },
  { title: '下行波动', icon: 'down', value: ratioText(result.value?.downsideVolatility), valueClass: '' },
  { title: '夏普比率', icon: 'pie', value: numberText(result.value?.sharpeRatio ?? detail.value?.sharpeRatio), valueClass: '' },
  { title: '索提诺比率', icon: 'shield', value: numberText(result.value?.sortinoRatio), valueClass: '' },
  { title: '卡玛比率', icon: 'chart', value: numberText(result.value?.calmarRatio), valueClass: '' },
  { title: '信息比率', icon: 'list', value: numberText(result.value?.informationRatio), valueClass: '' },
])

const curve = computed(() => backtestCurve(navRows.value, detail.value))
const navOption = computed(() => navChart(curve.value))
const drawdownOption = computed(() => drawdownChart(curve.value))

async function loadPage() {
  if (!backtestId.value) return
  loading.value = true
  try {
    const [detailRes, resultRes, navRes, holdingRes, tradeRes, assetRes] = await Promise.all([
      getBacktest(backtestId.value),
      getBacktestResult(backtestId.value),
      getBacktestNav(backtestId.value),
      getBacktestHoldings(backtestId.value),
      getBacktestTrades(backtestId.value),
      getBacktestAssetAllocation(backtestId.value),
    ])
    detail.value = detailRes.data
    result.value = resultRes.data
    navRows.value = navRes.data || []
    holdings.value = holdingRes.data || []
    trades.value = tradeRes.data || []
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
.backtest-detail-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.header-card :deep(.el-card__body),
.header-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.header-card :deep(.el-card__body) {
  justify-content: space-between;
}

.header-card h2 {
  margin: 0;
  color: #10243e;
  font-size: 22px;
}

.header-card p,
.muted {
  margin: 4px 0 0;
  color: #64748b;
  font-size: 12px;
}

.metric-grid {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 12px;
}

.chart-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.2fr) minmax(0, 1fr);
  gap: 16px;
}

.detail-tabs {
  min-width: 0;
}

.positive {
  color: #c2410c !important;
}

.negative {
  color: #047857 !important;
}

@media (max-width: 1320px) {
  .metric-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .chart-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 860px) {
  .metric-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .header-card :deep(.el-card__body) {
    align-items: stretch;
    flex-direction: column;
  }
}
</style>
