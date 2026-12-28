<template>
  <div class="client-flow-page" v-loading="loading">
    <div class="flow-title-row">
      <div>
        <div class="page-back-heading">
          <PageBack v-if="orderId && activeTab === 'flows'" @click="router.push({ path: `/client/orders/${orderId}`, query: { ...route.query, orderId: undefined } })" />
          <h1>{{ activeTab === 'income' ? '收益明细' : '资金流水' }}</h1>
        </div>
        <p>按收益和资金流水两个维度查看账户表现，支持筛选、分页和账户明细核对。</p>
      </div>
      <SourceTag source="/api/client/income-details + /api/client/transaction-flows" />
    </div>

    <el-tabs v-model="activeTab" class="income-tabs" @tab-change="handleTabChange">
      <el-tab-pane label="收益概览" name="income" />
      <el-tab-pane label="资金流水" name="flows" />
    </el-tabs>

    <template v-if="activeTab === 'income'">
      <div class="client-stat-grid">
        <MetricCard title="最近估值日收益（元）" :value="formatMoney(yesterdayIncome)" :subtitle="days[0]?.incomeDate || '最近收益记录'" :trend="yesterdayIncome >= 0 ? 'up' : 'down'" :icon="Coin" />
        <MetricCard title="估值当月收益（元）" :value="formatMoney(monthIncome)" subtitle="按收益日期汇总" :trend="monthIncome >= 0 ? 'up' : 'down'" :icon="TrendCharts" icon-bg="rgba(16, 185, 129, 0.12)" icon-color="#10b981" />
        <MetricCard title="估值年度收益（元）" :value="formatMoney(yearIncome)" subtitle="按自然年汇总" :trend="yearIncome >= 0 ? 'up' : 'down'" :icon="DataLine" icon-bg="rgba(249, 115, 22, 0.12)" icon-color="#f97316" />
        <MetricCard title="累计收益（元）" :value="formatMoney(accumulatedIncome)" subtitle="收益明细累计" :trend="accumulatedIncome >= 0 ? 'up' : 'down'" :icon="Wallet" icon-bg="rgba(139, 92, 246, 0.12)" icon-color="#8b5cf6" />
      </div>

      <el-row :gutter="16">
        <el-col :xl="8" :lg="24" :md="24">
          <ChartCard title="收益分布" description="按收益变动绝对值汇总" source="/api/client/income-details" :option="incomePieOption" :empty="incomeDetails.length === 0" height="320" />
        </el-col>
        <el-col :xl="16" :lg="24" :md="24">
          <ChartCard title="收益趋势" description="收益金额和累计收益走势" source="/api/client/income-details" :option="incomeTrendOption" :empty="incomeDetails.length === 0" height="320" />
        </el-col>
      </el-row>

      <SearchPanel :model="incomeFilters" :loading="loading" @search="incomeFilters.pageNo = 1; loadIncome()" @reset="resetIncomeFilters">
        <el-row :gutter="14">
          <el-col :xl="6" :lg="8" :md="12" :sm="24">
            <el-form-item label="收益类型">
              <el-select v-model="incomeFilters.incomeType" placeholder="全部类型" clearable>
                <el-option label="日收益" value="DAILY" />
                <el-option label="分红" value="DIVIDEND" />
                <el-option label="赎回收益" value="REDEEM" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xl="6" :lg="8" :md="12" :sm="24">
            <el-form-item label="产品名称">
              <el-select v-model="incomeFilters.productId" placeholder="全部产品" clearable filterable>
                <el-option
                  v-for="item in products"
                  :key="item.productId"
                  :label="cleanText(item.productName) || item.productCode"
                  :value="item.productId"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xl="6" :lg="8" :md="12" :sm="24">
            <el-form-item label="基金名称">
              <el-select v-model="incomeFilters.fundId" placeholder="全部基金" clearable filterable>
                <el-option
                  v-for="item in funds"
                  :key="item.fundId"
                  :label="cleanText(item.fundName) || item.fundCode"
                  :value="item.fundId"
                />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
      </SearchPanel>

      <DataTable
        v-model:pageNo="incomeFilters.pageNo"
        v-model:pageSize="incomeFilters.pageSize"
        :rows="filteredIncomeDetails"
        :total="incomeTotal"
        :loading="loading"
        row-key="id"
        @update:pageNo="loadIncome"
        @update:pageSize="loadIncome"
      >
        <template #header>
          <div>
            <strong>收益明细</strong>
            <p class="flow-muted">按组合和底层基金列示，累计收益为对应账户当日收盘值。</p>
          </div>
          <el-button plain :icon="Download" @click="showExportTip">导出</el-button>
        </template>
        <el-table-column label="日期" min-width="150">
          <template #default="{ row }">{{ row.incomeDate }}</template>
        </el-table-column>
        <el-table-column label="产品 / 基金名称" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">{{ incomeDisplayName(row) }}</template>
        </el-table-column>
        <el-table-column label="本笔收益（元）" width="160">
          <template #default="{ row }">
            <strong :class="toNumber(row.incomeAmount) >= 0 ? 'return-up' : 'return-down'">{{ formatMoney(row.incomeAmount) }}</strong>
          </template>
        </el-table-column>
        <el-table-column label="收益类型" width="130">
          <template #default="{ row }">{{ incomeTypeText(row.incomeType) }}</template>
        </el-table-column>
        <el-table-column label="账户累计收益（元）" width="160">
          <template #default="{ row }">{{ formatMoney(row.accumulatedIncome) }}</template>
        </el-table-column>
        <el-table-column label="备注" min-width="180">
          <template #default="{ row }">{{ incomeRemark(row) }}</template>
        </el-table-column>
      </DataTable>
      <EmptyState v-if="incomeDetails.length === 0" description="暂无收益明细" hint="请确认账户已产生资产快照或收益明细数据。" />
    </template>

    <template v-else>
      <el-alert v-if="orderId" type="info" :closable="false">
        当前仅显示该委托的资金流水，金额为可用资金变动。
        <el-button link type="primary" @click="router.replace('/client/cash-flows')">全部流水</el-button>
      </el-alert>
      <el-row v-else :gutter="16">
        <el-col v-for="item in flowMetrics" :key="item.title" :xl="5" :lg="8" :md="12" :sm="24">
          <MetricCard :title="item.title" :value="formatMoney(item.value)" :subtitle="item.subtitle" :trend="item.trend" :icon="item.icon" :icon-bg="item.bg" :icon-color="item.color" />
        </el-col>
      </el-row>

      <SearchPanel :model="flowFilters" :loading="loading" @search="flowFilters.pageNo = 1; loadFlows()" @reset="resetFlowFilters">
        <el-row :gutter="14">
          <el-col :xl="6" :lg="8" :md="12" :sm="24">
            <el-form-item label="流水类型">
              <el-select v-model="flowFilters.flowType" placeholder="全部类型" clearable>
                <el-option label="申购" value="BUY_APPLY" />
                <el-option label="买入冻结" value="BUY_FREEZE" />
                <el-option label="买入确认" value="BUY_CONFIRM" />
                <el-option label="申购费扣收" value="FEE_DEDUCT" />
                <el-option label="交割费用" value="FEE" />
                <el-option label="申购解冻" value="BUY_RELEASE" />
                <el-option label="申购费退还" value="FEE_REFUND" />
                <el-option label="卖出转在途" value="TRANSIT" />
                <el-option label="卖出款到账" value="CASH_ARRIVE" />
                <el-option label="调仓冻结" value="STAGE_HOLD" />
                <el-option label="调仓解冻" value="STAGE_RELEASE" />
                <el-option label="赎回确认" value="REDEEM_CONFIRM" />
                <el-option label="赎回到账" value="REDEEM_ARRIVE" />
                <el-option label="分红" value="DIVIDEND" />
                <el-option label="转入" value="TRANSFER_IN" />
                <el-option label="转出" value="TRANSFER_OUT" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xl="6" :lg="8" :md="12" :sm="24">
            <el-form-item label="产品名称">
              <el-select v-model="flowFilters.productId" placeholder="全部产品" clearable filterable>
                <el-option
                  v-for="item in products"
                  :key="item.productId"
                  :label="cleanText(item.productName) || item.productCode"
                  :value="item.productId"
                />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
      </SearchPanel>

      <DataTable
        v-model:pageNo="flowFilters.pageNo"
        v-model:pageSize="flowFilters.pageSize"
        :rows="flows"
        :total="flowTotal"
        :loading="loading"
        row-key="id"
        @update:pageNo="loadFlows"
        @update:pageSize="loadFlows"
      >
        <template #header>
          <div>
            <strong>资金流水</strong>
            <p class="flow-muted">流水表格展示交易资金流水明细。</p>
          </div>
          <el-button plain :icon="Download" @click="showExportTip">导出流水</el-button>
        </template>
        <el-table-column label="交易时间" min-width="170">
          <template #default="{ row }">{{ formatDateTimeMinute(row.flowTime) }}</template>
        </el-table-column>
        <el-table-column label="类型" width="130">
          <template #default="{ row }">
            <el-tag :type="flowTypeTag(row.flowType)" effect="light">{{ row.flowTypeLabel || flowTypeText(row.flowType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="委托编号" min-width="176">
          <template #default="{ row }"><router-link v-if="row.orderId" :to="`/client/orders/${row.orderId}`">{{ row.orderNo || row.orderId }}</router-link><span v-else>—</span></template>
        </el-table-column>
        <el-table-column label="金额（元）" align="right" width="140">
          <template #default="{ row }">
            <strong :class="toNumber(row.amount) >= 0 ? 'return-up' : 'return-down'">{{ formatMoney(row.amount) }}</strong>
          </template>
        </el-table-column>
        <el-table-column label="变动前" align="right" width="140">
          <template #default="{ row }">{{ formatMoney(row.beforeAmount) }}</template>
        </el-table-column>
        <el-table-column label="变动后" align="right" width="140">
          <template #default="{ row }">{{ formatMoney(row.afterAmount) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="120">
          <template #default="{ row }"><StatusTag :value="row.status" /></template>
        </el-table-column>
        <el-table-column label="流水号" prop="flowNo" min-width="210" show-overflow-tooltip />
        <el-table-column label="备注" prop="remark" min-width="180" show-overflow-tooltip />
      </DataTable>
      <EmptyState v-if="flows.length === 0" description="暂无资金流水" hint="买入、赎回、开户等交易成功后会生成流水。" />
    </template>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import http from '@/api/http'
import type { ApiResponse, PageResult } from '@/types/common'
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { useRoute, useRouter } from 'vue-router'
import { Coin, DataLine, Download, Money, TrendCharts, Wallet } from '@element-plus/icons-vue'
import ChartCard from '@/components/chart/ChartCard.vue'
import DataTable from '@/components/table/DataTable.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import MetricCard from '@/components/common/MetricCard.vue'
import SearchPanel from '@/components/form/SearchPanel.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import StatusTag from '@/components/common/StatusTag.vue'
import { getClientTransactionFlows } from '@/api/clientC2'
import { getClientProducts } from '@/api/portfolio'
import { getFunds } from '@/api/fund'
import { cleanText, filterDisplayRecords, flowTypeText, formatDateTimeMinute, formatMoney, toNumber } from '@/utils/format'
import { lineChartOption, pieChartOption } from '@/utils/clientFlow'
import type { IncomeDetail } from '@/types/client'
import type { TransactionFlow } from '@/types/trade'
import type { PortfolioProduct } from '@/types/portfolio'
import type { FundListItem } from '@/types/fund'
import type { EChartsOption } from 'echarts'

const route = useRoute()
const orderId = computed(() => Number(route.query.orderId) || undefined)
const router = useRouter()
const loading = ref(false)
const activeTab = ref(route.path.includes('cash-flows') ? 'flows' : 'income')
const days = ref<IncomeDetail[]>([])
const amounts = ref<{incomeType: string; amount: number}[]>([])
const incomeDetails = ref<IncomeDetail[]>([])
const flows = ref<TransactionFlow[]>([])
const flowMetricRecords = ref<TransactionFlow[]>([])
const products = ref<PortfolioProduct[]>([])
const funds = ref<FundListItem[]>([])
const incomeTotal = ref(0)
const flowTotal = ref(0)

const incomeFilters = reactive<{ productId?: number; fundId?: number; incomeType: string; pageNo: number; pageSize: number }>({
  productId: undefined,
  fundId: undefined,
  incomeType: '',
  pageNo: 1,
  pageSize: 20,
})

const flowFilters = reactive<{ productId?: number; flowType: string; pageNo: number; pageSize: number }>({
  productId: undefined,
  flowType: '',
  pageNo: 1,
  pageSize: 20,
})

const filteredIncomeDetails = computed(() =>
  incomeDetails.value.filter((item) => !incomeFilters.incomeType || String(item.incomeType || '').toUpperCase() === incomeFilters.incomeType),
)

const productNameMap = computed(() => Object.fromEntries(products.value.map((item) => [item.productId, cleanText(item.productName) || item.productCode || ''])))
const fundNameMap = computed(() => Object.fromEntries(funds.value.map((item) => [item.fundId, cleanText(item.fundName) || item.fundCode || ''])))

const yesterdayIncome = computed(() => toNumber(days.value[0]?.incomeAmount))
const accumulatedIncome = computed(() => toNumber(days.value[0]?.accumulatedIncome))
function periodIncome(length: number) {
  const prefix = days.value[0]?.incomeDate?.slice(0, length)
  return days.value.filter(item => prefix && item.incomeDate?.startsWith(prefix)).reduce((sum, item) => sum + toNumber(item.incomeAmount), 0)
}
const monthIncome = computed(() => periodIncome(7))
const yearIncome = computed(() => periodIncome(4))
const incomePieOption = computed(() => pieChartOption(amounts.value.map(row => ({ name: incomeTypeText(row.incomeType), value: row.amount }))))
const incomeTrendOption = computed<EChartsOption>(() => {
  const sorted = days.value.slice().reverse()
  return {
    tooltip: { trigger: 'axis' },
    legend: { top: 0, data: ['当日收益', '累计收益'] },
    grid: { left: 52, right: 28, top: 42, bottom: 42 },
    xAxis: { type: 'category', data: sorted.map((item) => item.incomeDate || '') },
    yAxis: [{ type: 'value' }, { type: 'value' }],
    series: [
      { name: '当日收益', type: 'bar', itemStyle: { borderRadius: [6, 6, 0, 0] }, data: sorted.map((item) => toNumber(item.incomeAmount)), color: '#5931b5' },
      { name: '累计收益', type: 'line', smooth: true, yAxisIndex: 1, data: sorted.map((item) => toNumber(item.accumulatedIncome)), color: '#10b981' },
    ],
  }
})

const flowMetrics = computed(() => {
  const sumBy = (types: string[]) => flowMetricRecords.value.filter((item) => types.includes(String(item.flowType))).reduce((sum, item) => sum + Math.abs(toNumber(item.amount)), 0)
  return [
    { title: '累计转入（元）', value: sumBy(['TRANSFER_IN', 'OPEN_ACCOUNT']), subtitle: '开户/转入流水', trend: 'up' as const, icon: Wallet, bg: 'rgba(37, 99, 235, 0.12)', color: '#5931b5' },
    { title: '累计转出（元）', value: sumBy(['TRANSFER_OUT']), subtitle: '转出流水', trend: 'down' as const, icon: Money, bg: 'rgba(16, 185, 129, 0.12)', color: '#10b981' },
    { title: '累计申购（元）', value: sumBy(['BUY_FREEZE', 'BUY_CONFIRM']) - sumBy(['BUY_RELEASE']), subtitle: '本金占用，扣除已解冻', trend: 'flat' as const, icon: Coin, bg: 'rgba(249, 115, 22, 0.12)', color: '#f97316' },
    { title: '累计赎回（元）', value: sumBy(['REDEEM_CONFIRM', 'REDEEM_ARRIVE', 'REDEEM_SUCCESS']), subtitle: '成交毛额，费用及到账另列', trend: 'flat' as const, icon: DataLine, bg: 'rgba(139, 92, 246, 0.12)', color: '#8b5cf6' },
    { title: '累计分红（元）', value: sumBy(['DIVIDEND']), subtitle: '分红到账流水', trend: 'up' as const, icon: TrendCharts, bg: 'rgba(239, 68, 68, 0.1)', color: '#ef4444' },
  ]
})

function incomeTypeText(value?: string | null) {
  const map: Record<string, string> = {
    DAILY: '日收益',
    DIVIDEND: '分红',
    REDEEM: '赎回收益',
    INTEREST: '利息',
    BOND_INTEREST: '债券票息收益',
    MONEY_FUND: '货币基金收益',
  }
  return map[String(value || '').toUpperCase()] || '收益'
}

function incomeDisplayName(row: IncomeDetail) {
  const productName = row.productId ? productNameMap.value[row.productId] : ''
  const fundName = row.fundId ? fundNameMap.value[row.fundId] : ''
  return [productName, fundName].filter(Boolean).join(' / ') || '账户组合收益'
}

function incomeRemark(row: IncomeDetail) {
  const type = String(row.incomeType || '').toUpperCase()
  if (type === 'DIVIDEND') return '分红收益已计入账户'
  if (type === 'INTEREST' || type === 'BOND_INTEREST') return '债券票息收益已确认'
  if (type === 'MONEY_FUND') return '货币基金收益已确认'
  if (type === 'REDEEM') return '赎回收益已确认'
  return `${incomeDisplayName(row)}每日收益`
}

function flowTypeTag(value?: string | null) {
  const normalized = String(value || '').toUpperCase()
  if (['TRANSFER_IN', 'DIVIDEND'].includes(normalized)) return 'success'
  if (['TRANSFER_OUT', 'FEE_DEDUCT', 'FEE_DEBIT', 'FEE'].includes(normalized)) return 'danger'
  if (normalized === 'REDEEM_APPLY') return 'warning'
  return 'primary'
}

function showExportTip() {
  ElMessage.info('当前列表已按账户明细展示，可用于页面核对。')
}

async function loadIncome() {
  loading.value = true
  try {
    const filters = { productId: incomeFilters.productId, fundId: incomeFilters.fundId, incomeType: incomeFilters.incomeType || undefined }
    const [res, summary] = await Promise.all([
      http.get<unknown, ApiResponse<PageResult<IncomeDetail & {incomeId: number}>>>('/api/client/income-details', {
        params: { ...filters, pageNo: incomeFilters.pageNo, pageSize: incomeFilters.pageSize },
      }),
      http.get<unknown, ApiResponse<{days: IncomeDetail[]; types: {incomeType: string; amount: number}[]}>>('/api/client/activity/income', { params: filters }),
    ])
    incomeDetails.value = res.data.records.map(item => ({ ...item, id: item.incomeId }))
    incomeTotal.value = Number(res.data.total)
    days.value = summary.data.days
    amounts.value = summary.data.types
  } finally {
    loading.value = false
  }
}

async function loadDictionaries() {
  const [productRes, fundRes] = await Promise.allSettled([
    getClientProducts({ pageNo: 1, pageSize: 100, status: 'LISTED' }),
    getFunds({ pageNo: 1, pageSize: 200 }),
  ])
  products.value =
    productRes.status === 'fulfilled'
      ? filterDisplayRecords(productRes.value.data?.records || [], ['productCode', 'productName', 'description'])
      : []
  funds.value =
    fundRes.status === 'fulfilled'
      ? filterDisplayRecords(fundRes.value.data?.records || [], ['fundCode', 'fundName', 'companyName'])
      : []
}

function normalizeFlowRecords(records: TransactionFlow[]) {
  return filterDisplayRecords(records, ['flowNo', 'remark', 'summary']).map((item) => {
    const source = item as TransactionFlow & { flowId?: number; summary?: string }
    return {
      ...item,
      id: source.id ?? source.flowId,
      remark: source.remark || source.summary,
    }
  })
}

async function loadFlowMetrics() {
  const res = await http.get<unknown, ApiResponse<TransactionFlow[]>>('/api/client/activity/flows', {
    params: { productId: flowFilters.productId },
  })
  flowMetricRecords.value = res.data
}

async function loadFlows() {
  loading.value = true
  try {
    const [res] = await Promise.all([
      getClientTransactionFlows({
      orderId: orderId.value,
      productId: flowFilters.productId,
      flowType: flowFilters.flowType || undefined,
      pageNo: flowFilters.pageNo,
      pageSize: flowFilters.pageSize,
      }),
      orderId.value ? null : loadFlowMetrics(),
    ])
    const displayRecords = normalizeFlowRecords(res.data?.records || [])
    flows.value = displayRecords
    flowTotal.value = Number(res.data?.total || displayRecords.length)
  } finally {
    loading.value = false
  }
}

function resetIncomeFilters() {
  incomeFilters.productId = undefined
  incomeFilters.fundId = undefined
  incomeFilters.incomeType = ''
  incomeFilters.pageNo = 1
  loadIncome()
}

function resetFlowFilters() {
  flowFilters.productId = undefined
  flowFilters.flowType = ''
  flowFilters.pageNo = 1
  loadFlows()
}

function handleTabChange(name: string | number) {
  const tab = String(name)
  router.replace(tab === 'flows' ? '/client/cash-flows' : '/client/income')
  if (tab === 'flows' && !flows.value.length) loadFlows()
  if (tab === 'income' && !incomeDetails.value.length) loadIncome()
}

watch(
  () => route.path,
  (path) => {
    activeTab.value = path.includes('cash-flows') ? 'flows' : 'income'
  },
)

watch(orderId, () => { flowFilters.pageNo = 1; void loadFlows() })
onMounted(async () => {
  await loadDictionaries()
  await Promise.all([loadIncome(), loadFlows()])
})
</script>

<style scoped>
.income-tabs {
  --el-color-primary: #5931b5;
}
</style>
