<template>
  <div class="backtest-page" v-loading="loading" data-testid="backtest-list-page">
    <el-card class="operation-card toolbar" shadow="never">
      <div>
        <h2>策略回测任务</h2>
      </div>
      <div class="toolbar__actions">
        <el-button :icon="Switch" @click="$router.push('/operation/backtests/compare')">回测对比</el-button>
        <el-button type="primary" :icon="Plus" @click="$router.push('/operation/strategies/1/backtest')">创建回测</el-button>
      </div>
    </el-card>

    <div class="stats">
      <OperationMetricCard v-for="item in stats" :key="item.title" v-bind="item" />
    </div>

    <el-card class="operation-card" shadow="never">
      <div class="filters">
        <el-input v-model="query.keyword" clearable placeholder="搜索回测名称 / 策略" @keyup.enter="query.pageNo=1; loadBacktests()" />
        <el-select v-model="query.status" clearable placeholder="任务状态">
          <el-option label="待执行" value="PENDING" />
          <el-option label="执行中" value="RUNNING" />
          <el-option label="已完成" value="SUCCESS" />
          <el-option label="部分完成" value="PARTIAL_SUCCESS" />
          <el-option label="执行失败" value="FAILED" />
          <el-option label="已取消" value="CANCELLED" />
        </el-select>
        <el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" />
        <el-button type="primary" @click="query.pageNo=1; loadBacktests()">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </div>

      <el-table :data="backtests" stripe>
        <el-table-column label="回测任务" min-width="310">
          <template #default="{ row }">
            <strong class="task-name" :title="cleanText(row.backtestName)">{{ cleanText(row.backtestName) || '-' }}</strong>
            <p class="muted">{{ cleanText(row.strategyName) || '-' }} · {{ row.backtestNo || '-' }}</p>
          </template>
        </el-table-column>
        <el-table-column label="区间" width="222">
          <template #default="{ row }"><span class="task-period">{{ formatDate(row.startDate) }} ~ {{ formatDate(row.endDate) }}</span></template>
        </el-table-column>
        <el-table-column label="初始资金" width="116">
          <template #default="{ row }">{{ formatMoney(row.initialAmount) }}</template>
        </el-table-column>
        <el-table-column label="基准" width="130">
          <template #default="{ row }">
            <span>{{ backtestBenchmarkText(row.benchmarkType) }}</span>
            <p class="muted">{{ row.benchmarkName || '本地模拟基准' }}</p>
          </template>
        </el-table-column>
        <el-table-column label="调仓" width="80">
          <template #default="{ row }">{{ backtestCycleText(row.rebalanceCycle) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="104">
          <template #default="{ row }">
            <el-tag :type="backtestStatusType(row.status)" effect="light">{{ backtestStatusText(row.status) }}</el-tag>
            <el-progress v-if="row.status === 'RUNNING'" :percentage="row.progress || 0" :show-text="false" />
          </template>
        </el-table-column>
        <el-table-column label="累计收益" width="104">
          <template #default="{ row }"><strong :class="numberClass(row.cumulativeReturn)">{{ ratioText(row.cumulativeReturn) }}</strong></template>
        </el-table-column>
        <el-table-column label="最大回撤" width="104">
          <template #default="{ row }">{{ ratioText(row.maxDrawdown) }}</template>
        </el-table-column>
        <el-table-column label="夏普" width="76">
          <template #default="{ row }">{{ numberText(row.sharpeRatio) }}</template>
        </el-table-column>
        <el-table-column label="净值点" width="84">
          <template #default="{ row }">{{ row.navCount || 0 }}</template>
        </el-table-column>
        <el-table-column label="创建时间" width="150">
          <template #default="{ row }">{{ formatDateTimeMinute(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="310" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" :icon="View" @click="$router.push(`/operation/backtests/${row.backtestId}`)">详情</el-button>
            <el-button link type="primary" :icon="Document" @click="$router.push(`/operation/backtests/${row.backtestId}/report`)">报告</el-button>
            <el-button v-if="row.status === 'PENDING'" link type="primary" :icon="VideoPlay" @click="execute(row)">执行</el-button>
            <el-button v-if="row.status === 'FAILED'" link type="warning" @click="retry(row)">重试</el-button>
            <el-button link type="primary" :icon="CopyDocument" @click="copy(row)">复制</el-button>
            <el-button v-if="['PENDING', 'RUNNING'].includes(row.status || '')" link type="danger" @click="cancel(row)">取消</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination">
        <el-pagination
          v-model:current-page="query.pageNo"
          v-model:page-size="query.pageSize"
          layout="total, sizes, prev, pager, next"
          :total="total"
          :page-sizes="[10, 20, 50]"
          @current-change="loadBacktests"
          @size-change="loadBacktests"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { CopyDocument, Document, Plus, RefreshRight, Switch, VideoPlay, View } from '@element-plus/icons-vue'
import { cancelBacktest, copyBacktest, executeBacktest, getBacktests, retryBacktest } from '@/api/backtest'
import type { BacktestQuery, StrategyBacktest } from '@/types/operation'
import {
  formatDecimal,
  backtestBenchmarkText,
  backtestCycleText,
  backtestStatusText,
  backtestStatusType,
  cleanText,
  formatDate,
  formatDateTimeMinute,
  formatMoney,
  formatPercent,
  normalizeRatio,
  toNumber,
} from '@/utils/format'

const loading = ref(false)
const backtests = ref<StrategyBacktest[]>([])
const total = ref(0)
const dateRange = ref<[string, string] | null>(null)

const query = reactive<BacktestQuery>({
  pageNo: 1,
  pageSize: 10,
  keyword: '',
  status: '',
})

const stats = computed(() => [
  { title: '当前页任务', icon: 'list', value: backtests.value.length },
  { title: '已完成', icon: 'done', value: backtests.value.filter((item) => item.status === 'SUCCESS').length },
  { title: '执行中', icon: 'play', value: backtests.value.filter((item) => item.status === 'RUNNING').length },
  { title: '失败待处理', icon: 'warning', value: backtests.value.filter((item) => item.status === 'FAILED').length },
])

function buildParams() {
  const params: BacktestQuery = { ...query }
  if (dateRange.value?.length === 2) {
    params.startDate = dateRange.value[0]
    params.endDate = dateRange.value[1]
  }
  return Object.fromEntries(Object.entries(params).filter(([, value]) => value !== '' && value !== null && value !== undefined)) as BacktestQuery
}

async function loadBacktests() {
  loading.value = true
  try {
    const res = await getBacktests(buildParams())
    backtests.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

function resetQuery() {
  query.pageNo = 1
  query.pageSize = 10
  query.keyword = ''
  query.status = ''
  dateRange.value = null
  loadBacktests()
}

async function execute(row: StrategyBacktest) {
  if (!row.backtestId) return
  await executeBacktest(row.backtestId)
  ElMessage.success('回测已执行完成')
  await loadBacktests()
}

async function retry(row: StrategyBacktest) {
  if (!row.backtestId) return
  await retryBacktest(row.backtestId)
  ElMessage.success('回测已重新执行')
  await loadBacktests()
}

async function copy(row: StrategyBacktest) {
  if (!row.backtestId) return
  await copyBacktest(row.backtestId)
  ElMessage.success('已复制回测参数')
  await loadBacktests()
}

async function cancel(row: StrategyBacktest) {
  if (!row.backtestId) return
  await cancelBacktest(row.backtestId)
  ElMessage.success('任务已取消')
  await loadBacktests()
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

onMounted(loadBacktests)
</script>

<style scoped>
.backtest-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.toolbar :deep(.el-card__body),
.toolbar__actions,
.filters {
  display: flex;
  align-items: center;
  gap: 12px;
}

.toolbar :deep(.el-card__body) {
  justify-content: space-between;
}

.toolbar h2 {
  margin: 0;
  color: #10243e;
  font-size: 22px;
}

.task-name {
  display: block;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.task-period { white-space: nowrap; font-variant-numeric: tabular-nums; }

.muted {
  margin: 4px 0 0;
  color: #64748b;
  font-size: 12px;
}

.stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.filters {
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.filters .el-input,
.filters .el-select {
  width: 210px;
}

.pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.positive {
  color: #c2410c;
}

.negative {
  color: #047857;
}

@media (max-width: 1080px) {
  .stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .toolbar :deep(.el-card__body) {
    align-items: stretch;
    flex-direction: column;
  }
}
</style>
