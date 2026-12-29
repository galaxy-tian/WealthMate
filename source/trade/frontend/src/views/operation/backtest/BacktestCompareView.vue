<template>
  <div class="backtest-compare-page" v-loading="loading" data-testid="backtest-compare-page">
    <el-card class="operation-card compare-toolbar" shadow="never">
      <div>
        <div class="page-back-heading">
          <PageBack @click="$router.push('/operation/strategy-backtests')" />
          <h2>回测对比</h2>
        </div>
      </div>
      <div class="compare-toolbar__actions">
        <el-select v-model="selectedIds" multiple filterable collapse-tags collapse-tags-tooltip placeholder="选择回测任务">
          <el-option v-for="item in candidates" :key="item.backtestId" :label="`${cleanText(item.backtestName) || '-'} · ${cleanText(item.strategyName) || '-'}`" :value="item.backtestId" />
        </el-select>
        <el-button type="primary" @click="runCompare">对比</el-button>
      </div>
    </el-card>

    <el-card class="operation-card" shadow="never" data-testid="compare-chart">
      <template #header><div class="operation-card-title">净值对比</div></template>
      <BaseChart title="净值对比" :option="compareOption" height="380" />
    </el-card>

    <el-card class="operation-card" shadow="never" data-testid="compare-table">
      <template #header><div class="operation-card-title">指标对比</div></template>
      <el-table :data="metricRows" stripe>
        <el-table-column label="回测任务" min-width="220">
          <template #default="{ row }">
            <strong>{{ cleanText(row.backtestName) || '-' }}</strong>
            <p class="muted">{{ cleanText(row.strategyName) || '-' }}</p>
          </template>
        </el-table-column>
        <el-table-column label="累计收益" width="120"><template #default="{ row }">{{ ratioText(row.cumulativeReturn) }}</template></el-table-column>
        <el-table-column label="年化收益" width="120"><template #default="{ row }">{{ ratioText(row.annualReturn) }}</template></el-table-column>
        <el-table-column label="基准收益" width="120"><template #default="{ row }">{{ ratioText(row.benchmarkReturn) }}</template></el-table-column>
        <el-table-column label="超额收益" width="120"><template #default="{ row }">{{ ratioText(row.excessReturn) }}</template></el-table-column>
        <el-table-column label="最大回撤" width="120"><template #default="{ row }">{{ ratioText(row.maxDrawdown) }}</template></el-table-column>
        <el-table-column label="年化波动" width="120"><template #default="{ row }">{{ ratioText(row.annualVolatility ?? row.volatility) }}</template></el-table-column>
        <el-table-column label="夏普" width="90"><template #default="{ row }">{{ numberText(row.sharpeRatio) }}</template></el-table-column>
        <el-table-column label="索提诺" width="90"><template #default="{ row }">{{ numberText(row.sortinoRatio) }}</template></el-table-column>
        <el-table-column label="卡玛" width="90"><template #default="{ row }">{{ numberText(row.calmarRatio) }}</template></el-table-column>
        <el-table-column label="交易次数" width="100" prop="tradeCount" />
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { compareChart } from './backtestCurve'
import BaseChart from '@/components/chart/BaseChart.vue'
import { compareBacktests, getBacktests } from '@/api/backtest'
import type { BacktestCompareResult, StrategyBacktest, StrategyBacktestMetrics } from '@/types/operation'
import { formatDecimal, cleanText, formatPercent, normalizeRatio } from '@/utils/format'

const loading = ref(false)
const candidates = ref<StrategyBacktest[]>([])
const selectedIds = ref<number[]>([])
const compareResult = ref<BacktestCompareResult | null>(null)

const metricRows = computed(() => {
  const strategyNames = new Map<number, string | undefined>(
    (compareResult.value?.backtests || [])
      .filter((item) => typeof item.backtestId === 'number')
      .map((item) => [item.backtestId as number, item.strategyName]),
  )
  return (compareResult.value?.metrics || []).map((item) => ({
    ...item,
    strategyName: typeof item.backtestId === 'number' ? strategyNames.get(item.backtestId) : undefined,
  })) as StrategyBacktestMetrics[]
})

const compareOption = computed(() => compareChart(compareResult.value))

async function loadCandidates() {
  const res = await getBacktests({ pageNo: 1, pageSize: 50, status: 'SUCCESS' })
  candidates.value = res.data?.records || []
  selectedIds.value = candidates.value.slice(0, 3).map((item) => item.backtestId).filter(Boolean)
  await runCompare()
}

async function runCompare() {
  if (selectedIds.value.length < 2) {
    ElMessage.warning('至少选择两个已完成回测')
    return
  }
  loading.value = true
  try {
    const res = await compareBacktests({ backtestIds: selectedIds.value })
    compareResult.value = res.data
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

onMounted(loadCandidates)
</script>

<style scoped>
.backtest-compare-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.compare-toolbar :deep(.el-card__body),
.compare-toolbar__actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.compare-toolbar :deep(.el-card__body) {
  justify-content: space-between;
}

.compare-toolbar h2 {
  margin: 0;
  color: #10243e;
  font-size: 22px;
}

.muted {
  margin: 4px 0 0;
  color: #64748b;
  font-size: 12px;
}

.compare-toolbar__actions .el-select {
  width: 520px;
}

@media (max-width: 980px) {
  .compare-toolbar :deep(.el-card__body),
  .compare-toolbar__actions {
    align-items: stretch;
    flex-direction: column;
  }

  .compare-toolbar__actions .el-select {
    width: 100%;
  }
}
</style>
