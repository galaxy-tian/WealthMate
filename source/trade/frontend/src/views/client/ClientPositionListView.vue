<template>
  <div class="client-flow-page" v-loading="loading">
    <div class="flow-title-row">
      <div>
        <h1>我的持仓</h1>
        <p>按投顾组合产品查看当前市值、收益和持仓详情。</p>
      </div>
    </div>

    <el-row :gutter="16">
      <el-col :xl="6" :lg="12" :md="12" :sm="24">
        <MetricCard title="持仓总市值（元）" :value="formatMoney(totalMarketValue)" subtitle="当前产品持仓汇总" :icon="Wallet" />
      </el-col>
      <el-col :xl="6" :lg="12" :md="12" :sm="24">
        <MetricCard title="累计收益（元）" :value="formatMoney(totalIncome)" subtitle="按产品收益汇总" :trend="totalIncome >= 0 ? 'up' : 'down'" :icon="TrendCharts" icon-bg="rgba(16, 185, 129, 0.12)" icon-color="#10b981" />
      </el-col>
      <el-col :xl="6" :lg="12" :md="12" :sm="24">
        <MetricCard title="最近估值日收益（元）" :value="formatMoney(todayIncome)" subtitle="最新资产快照" :trend="todayIncome >= 0 ? 'up' : 'down'" :icon="Coin" icon-bg="rgba(245, 158, 11, 0.12)" icon-color="#d97706" />
      </el-col>
      <el-col :xl="6" :lg="12" :md="12" :sm="24">
        <MetricCard title="实际持仓产品数（个）" :value="holdings.length" :subtitle="`已开户 ${positions.length} 个 · 仅计市值大于零的产品`" :icon="Box" icon-bg="rgba(37, 99, 235, 0.12)" icon-color="#5931b5" />
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :xl="11" :lg="24" :md="24">
        <ChartCard title="产品市值分布" description="占持仓总市值的比例，不含账户现金" :option="marketPieOption" :empty="!holdings.length" empty-text="暂无持仓市值" height="320" />
      </el-col>
      <el-col :xl="13" :lg="24" :md="24">
        <ChartCard title="产品收益对比" description="按累计收益展示" :option="incomeBarOption" :empty="positions.length === 0" height="320" />
      </el-col>
    </el-row>

    <SearchPanel :model="filters" :loading="loading" @search="applyFilters" @reset="resetFilters">
      <el-row :gutter="14">
        <el-col :xl="8" :lg="8" :md="12" :sm="24">
          <el-form-item label="产品名称/编码">
            <el-input v-model="filters.keyword" placeholder="搜索产品名称或编码" clearable />
          </el-form-item>
        </el-col>
        <el-col :xl="5" :lg="8" :md="12" :sm="24">
          <el-form-item label="风险等级">
            <el-select v-model="filters.riskLevel" placeholder="全部风险" clearable>
              <el-option label="低风险" value="LOW" />
              <el-option label="中低风险" value="MEDIUM_LOW" />
              <el-option label="中风险" value="MEDIUM" />
              <el-option label="中高风险" value="MEDIUM_HIGH" />
              <el-option label="高风险" value="HIGH" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :xl="5" :lg="8" :md="12" :sm="24">
          <el-form-item label="收益状态">
            <el-select v-model="filters.incomeStatus" placeholder="全部状态" clearable>
              <el-option label="盈利" value="profit" />
              <el-option label="亏损" value="loss" />
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>
    </SearchPanel>

    <DataTable
      v-model:pageNo="pageNo"
      v-model:pageSize="pageSize"
      :rows="pagedPositions"
      :total="filteredPositions.length"
      :loading="loading"
      row-key="positionId"
      @update:pageNo="noop"
      @update:pageSize="noop"
    >
      <template #header>
        <div>
          <strong>已开户产品</strong>
          <p class="flow-muted">按账户列示，包含当前市值为零的账户。</p>
        </div>
      </template>
      <el-table-column label="产品名称" min-width="230">
        <template #default="{ row }">
          <strong>{{ cleanText(row.productName) }}</strong>
          <p class="flow-muted">{{ row.productCode }}</p>
        </template>
      </el-table-column>
      <el-table-column label="风险等级" width="120">
        <template #default="{ row }"><el-tag :type="riskType(row.riskLevel)" effect="light">{{ row.riskLevelLabel }}</el-tag></template>
      </el-table-column>
      <el-table-column label="当前市值" width="140">
        <template #default="{ row }">{{ money(row.marketValue) }}</template>
      </el-table-column>
      <el-table-column label="成本金额" width="140">
        <template #default="{ row }">{{ money(row.costAmount) }}</template>
      </el-table-column>
      <el-table-column label="最近估值日收益" width="155">
        <template #default="{ row }"><strong :class="row.todayIncome >= 0 ? 'return-up' : 'return-down'">{{ money(row.todayIncome) }}</strong></template>
      </el-table-column>
      <el-table-column label="累计收益" width="130">
        <template #default="{ row }"><strong :class="row.accumulatedIncome >= 0 ? 'return-up' : 'return-down'">{{ money(row.accumulatedIncome) }}</strong></template>
      </el-table-column>
      <el-table-column label="收益率" width="120">
        <template #default="{ row }"><strong :class="row.returnRate >= 0 ? 'return-up' : 'return-down'">{{ formatPercent(row.returnRate) }}</strong></template>
      </el-table-column>
      <el-table-column label="状态" width="110">
        <template #default="{ row }"><el-tag type="success" effect="light">{{ row.statusLabel }}</el-tag></template>
      </el-table-column>
      <el-table-column label="操作" width="260" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" :icon="View" @click="$router.push(`/client/positions/${row.positionId}`)">详情</el-button>
          <el-button link type="primary" :icon="Plus" @click="$router.push({ path: '/client/buy-confirm', query: { productId: row.productId, accountId: row.accountId } })">追加</el-button>
          <el-button link type="primary" :icon="Minus" @click="$router.push({ path: '/client/redeem-confirm', query: { productId: row.productId, accountId: row.accountId } })">赎回</el-button>
        </template>
      </el-table-column>
    </DataTable>

    <el-card class="flow-card" shadow="never">
      <template #header>
        <div class="flow-card__header">
          <span>持仓相关披露</span>
          <router-link to="/client/disclosures">查看全部</router-link>
        </div>
      </template>
      <div class="disclosure-list">
        <button v-for="item in disclosures" :key="item.disclosureId" @click="$router.push(`/client/disclosures/${item.disclosureId}`)">
          <strong>{{ cleanText(item.title) }}</strong>
          <span>{{ item.disclosureTypeLabel }} · {{ formatDate(item.publishTime) }}</span>
        </button>
      </div>
      <EmptyState v-if="disclosures.length === 0" description="暂无披露" />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { collectPages } from '@/utils/searchPages'
import { heldProducts } from '@/utils/positionCurve'
import { useClientRefresh } from './useClientRefresh'
import { computed, onMounted, reactive, ref } from 'vue'
import { Box, Coin, Minus, Plus, TrendCharts, View, Wallet } from '@element-plus/icons-vue'
import ChartCard from '@/components/chart/ChartCard.vue'
import DataTable from '@/components/table/DataTable.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import MetricCard from '@/components/common/MetricCard.vue'
import SearchPanel from '@/components/form/SearchPanel.vue'
import { getClientPositions } from '@/api/clientC2'
import { getClientDisclosures } from '@/api/clientDisclosureReport'
import { cleanText, formatDate, formatMoney, formatPercent, riskType, toNumber } from '@/utils/format'
import { pieChartOption } from '@/utils/clientFlow'
import type { ClientPositionListItem } from '@/types/clientC2'
import type { ClientDisclosureItem } from '@/types/clientDisclosureReport'
import type { EChartsOption } from 'echarts'

const loading = ref(false)
const positions = ref<ClientPositionListItem[]>([])
const disclosures = ref<ClientDisclosureItem[]>([])
const pageNo = ref(1)
const pageSize = ref(10)
const filters = reactive({ keyword: '', riskLevel: '', incomeStatus: '' })

const holdings = computed(() => heldProducts(positions.value))
const totalMarketValue = computed(() => holdings.value.reduce((sum, item) => sum + item.marketValue, 0))
const totalIncome = computed(() => positions.value.reduce((sum, item) => sum + toNumber(item.accumulatedIncome), 0))
const todayIncome = computed(() => positions.value.reduce((sum, item) => sum + toNumber(item.todayIncome), 0))

const filteredPositions = computed(() => {
  const keyword = filters.keyword.trim().toLowerCase()
  return positions.value.filter((item) => {
    const text = `${cleanText(item.productName)} ${item.productCode || ''}`.toLowerCase()
    const matchKeyword = !keyword || text.includes(keyword)
    const matchRisk = !filters.riskLevel || String(item.riskLevel || '').toUpperCase() === filters.riskLevel
    const matchIncome = !filters.incomeStatus || (filters.incomeStatus === 'profit' ? item.accumulatedIncome >= 0 : item.accumulatedIncome < 0)
    return matchKeyword && matchRisk && matchIncome
  })
})

const pagedPositions = computed(() => filteredPositions.value.slice((pageNo.value - 1) * pageSize.value, pageNo.value * pageSize.value))

const marketPieOption = computed(() =>
  pieChartOption(
    holdings.value.map((item) => ({ name: cleanText(item.productName), value: item.marketValue })),
    totalMarketValue.value ? `${formatMoney(totalMarketValue.value)} 元` : '',
  ),
)

const incomeBarOption = computed<EChartsOption>(() => {
  const values = positions.value.map((item) => toNumber(item.accumulatedIncome))
  const maximum = Math.max(0, ...values)
  const minimum = Math.min(0, ...values)
  const range = Math.max(Math.abs(maximum), Math.abs(minimum), 1)
  const axisLimit = Math.ceil(range * 1.18)

  return {
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      formatter: (params: any) => {
        const item = Array.isArray(params) ? params[0] : params
        return item ? `${item.name}<br/>累计收益：${formatMoney(item.value)} 元` : ''
      },
    },
    grid: { left: 62, right: 24, top: 24, bottom: 44 },
    xAxis: {
      type: 'category',
      data: positions.value.map((item) => cleanText(item.productName)),
      axisLabel: { interval: 0, rotate: positions.value.length > 4 ? 18 : 0 },
    },
    yAxis: {
      type: 'value',
      min: -axisLimit,
      max: axisLimit,
      axisLabel: { formatter: (value: number) => `${value}` },
      splitLine: { lineStyle: { color: '#e8eef7' } },
    },
    series: [
      {
        name: '累计收益',
        type: 'bar',
        barMaxWidth: 36,
        data: positions.value.map((item) => {
          const value = toNumber(item.accumulatedIncome)
          return {
            value,
            itemStyle: {
              color: value >= 0 ? '#ef4444' : '#10b981',
              borderRadius: value >= 0 ? [8, 8, 0, 0] : [0, 0, 8, 8],
            },
          }
        }),
        markLine: {
          symbol: 'none',
          silent: true,
          data: [{ yAxis: 0 }],
          lineStyle: { color: '#94a3b8', width: 1.2 },
          label: { show: false },
        },
      },
    ],
  }
})

function money(value?: number | null) {
  return `${formatMoney(value)} 元`
}

function applyFilters() {
  pageNo.value = 1
}

function resetFilters() {
  filters.keyword = ''
  filters.riskLevel = ''
  filters.incomeStatus = ''
  pageNo.value = 1
}

function noop() {
  return undefined
}

async function loadData() {
  loading.value = true
  try {
    const [positionRes, disclosureRes] = await Promise.all([
      collectPages(pageNo => getClientPositions({ pageNo, pageSize: 100 })),
      getClientDisclosures({ pageNo: 1, pageSize: 5 }).catch(() => null),
    ])
    positions.value = positionRes
    disclosures.value = disclosureRes?.data?.records || []
  } finally {
    loading.value = false
  }
}

onMounted(loadData)
useClientRefresh(() => {
  if (!loading.value && !['INPUT', 'TEXTAREA'].includes(document.activeElement?.tagName || '')) void loadData()
})
</script>

<style scoped>
.disclosure-list {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.disclosure-list button {
  padding: 12px;
  border: 1px solid #e6edf6;
  border-radius: 8px;
  background: #fff;
  text-align: left;
  cursor: pointer;
}

.disclosure-list strong,
.disclosure-list span {
  display: block;
}

.disclosure-list span {
  margin-top: 8px;
  color: #64748b;
  font-size: 12px;
}

@media (max-width: 1024px) {
  .disclosure-list {
    grid-template-columns: 1fr;
  }
}
</style>
