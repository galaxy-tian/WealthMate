<template>
  <div class="client-flow-page" v-loading="loading">
    <div class="flow-title-row">
      <div>
        <div class="page-back-heading">
          <PageBack v-if="filters.orderId" @click="$router.push({ path: `/client/orders/${filters.orderId}`, query: { ...route.query, orderId: undefined } })" />
          <h1>费用明细</h1>
        </div>
        <p>查看投顾服务费、交易费用和产品相关费用的扣收明细。</p>
      </div>
    </div>

    <div v-if="!filters.orderId" class="client-stat-grid">
      <MetricCard title="本月费用（元）" :value="formatMoney(summary.currentMonthFee)" subtitle="本月已确认费用" :icon="Calendar" />
      <MetricCard title="本年费用（元）" :value="formatMoney(summary.currentYearFee)" subtitle="自然年累计" :icon="TrendCharts" icon-bg="rgba(37, 99, 235, 0.12)" icon-color="#5931b5" />
      <MetricCard title="累计费用（元）" :value="formatMoney(summary.totalFee)" subtitle="全部可见费用" :icon="Money" icon-bg="rgba(16, 185, 129, 0.12)" icon-color="#10b981" />
      <MetricCard title="待扣收费用（元）" :value="formatMoney(summary.pendingFee)" :subtitle="`含已计提服务费 ${formatMoney(summary.pendingAdviceFee ?? 0)} 元`" :icon="Clock" icon-bg="rgba(245, 158, 11, 0.12)" icon-color="#d97706" />
    </div>

    <el-row v-if="!filters.orderId" :gutter="16">
      <el-col :xl="10" :lg="24" :md="24">
        <ChartCard title="近 12 个月费用趋势" description="按扣收日期汇总" :option="trendOption" :empty="summary.trends.length === 0" height="310" />
      </el-col>
      <el-col :xl="7" :lg="12" :md="24">
        <ChartCard title="费用类型分布" description="按费用类型汇总" :option="typeOption" :empty="summary.typeAmounts.length === 0" height="310" />
      </el-col>
      <el-col :xl="7" :lg="12" :md="24">
        <ChartCard title="产品费用分布" description="按持仓产品汇总" :option="productOption" :empty="summary.productAmounts.length === 0" height="310" />
      </el-col>
    </el-row>

    <el-alert v-if="filters.orderId" type="info" :closable="false">
      当前仅显示该委托的费用，退款以负数冲减。
      <el-button link type="primary" @click="$router.replace('/client/fees')">全部费用</el-button>
    </el-alert>
    <SearchPanel :model="filters" :loading="loading" @search="search" @reset="resetFilters">
      <el-row :gutter="14">
        <el-col :xl="5" :lg="8" :md="12" :sm="24">
          <el-form-item label="费用类型">
            <el-select v-model="filters.feeType" placeholder="全部类型" clearable>
              <el-option label="投顾服务费" value="ADVISORY_FEE" />
              <el-option label="申购费" value="SUBSCRIPTION_FEE" />
              <el-option label="申购费退还" value="SUBSCRIPTION_REFUND" />
              <el-option label="赎回费" value="REDEMPTION_FEE" />
              <el-option label="管理费" value="MANAGEMENT_FEE" />
              <el-option label="交易费用" value="TRANSACTION_FEE" />
              <el-option label="业绩报酬" value="PERFORMANCE_FEE" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :xl="6" :lg="8" :md="12" :sm="24">
          <el-form-item label="产品">
            <el-select v-model="filters.productId" placeholder="全部产品" clearable>
              <el-option v-for="item in positionOptions" :key="item.productId" :label="item.productName" :value="item.productId" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :xl="5" :lg="8" :md="12" :sm="24">
          <el-form-item label="扣收状态">
            <el-select v-model="filters.status" placeholder="全部状态" clearable>
              <el-option label="待扣收" value="PENDING" />
              <el-option label="已扣收" value="CHARGED" />
              <el-option label="已退还" value="REFUNDED" />
              <el-option label="已取消" value="CANCELLED" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :xl="8" :lg="12" :md="24" :sm="24">
          <el-form-item label="扣收日期">
            <el-date-picker v-model="dateRange" type="daterange" start-placeholder="开始日期" end-placeholder="结束日期" value-format="YYYY-MM-DD" clearable />
          </el-form-item>
        </el-col>
      </el-row>
    </SearchPanel>

    <DataTable
      v-model:pageNo="filters.pageNo"
      v-model:pageSize="filters.pageSize"
      :rows="fees"
      :total="total"
      :loading="loading"
      row-key="feeId"
      @update:pageNo="loadFees"
      @update:pageSize="loadFees"
    >
      <template #header>
        <div>
          <strong>费用列表</strong>
          <p class="flow-muted">费用可追溯到产品、委托和交易流程。</p>
        </div>
      </template>
      <el-table-column label="费用编号" min-width="160" prop="feeNo" show-overflow-tooltip />
      <el-table-column label="费用类型" width="120">
        <template #default="{ row }"><el-tag effect="light">{{ row.feeTypeLabel }}</el-tag></template>
      </el-table-column>
      <el-table-column label="产品名称" min-width="210">
        <template #default="{ row }"><strong>{{ cleanText(row.productName) }}</strong></template>
      </el-table-column>
      <el-table-column label="关联委托" min-width="170">
        <template #default="{ row }">
          <el-button v-if="row.orderId" link type="primary" @click="$router.push(`/client/orders/${row.orderId}`)">{{ row.orderNo }}</el-button>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="计算基数" width="130">
        <template #default="{ row }">{{ money(row.calculationBase) }}</template>
      </el-table-column>
      <el-table-column label="费率" width="110">
        <template #default="{ row }">{{ formatFeeRate(row.feeRate) }}</template>
      </el-table-column>
      <el-table-column label="金额" width="130">
        <template #default="{ row }"><strong>{{ money(row.feeAmount) }}</strong></template>
      </el-table-column>
      <el-table-column label="状态" width="110">
        <template #default="{ row }"><el-tag :type="statusTag(row.status)" effect="light">{{ row.statusLabel }}</el-tag></template>
      </el-table-column>
      <el-table-column label="扣收时间" width="130">
        <template #default="{ row }">{{ formatDate(row.chargeDate) }}</template>
      </el-table-column>
      <el-table-column label="说明" min-width="230" show-overflow-tooltip>
        <template #default="{ row }">{{ toChineseBusinessText(row.description, '-') }}</template>
      </el-table-column>
    </DataTable>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { useRoute } from 'vue-router'
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { Calendar, Clock, Money, TrendCharts } from '@element-plus/icons-vue'
import ChartCard from '@/components/chart/ChartCard.vue'
import DataTable from '@/components/table/DataTable.vue'
import MetricCard from '@/components/common/MetricCard.vue'
import SearchPanel from '@/components/form/SearchPanel.vue'
import { getClientFees, getClientFeeSummary, getClientPositions } from '@/api/clientC2'
import { formatFeeRate } from '@/utils/clientTrade'
import { cleanText, formatDate, formatMoney, toChineseBusinessText } from '@/utils/format'
import { barChartOption, pieChartOption } from '@/utils/clientFlow'
import type { ClientFeeItem, ClientFeeQuery, ClientFeeSummary, ClientPositionListItem } from '@/types/clientC2'
import type { ElementStatusType } from '@/utils/format'
import type { EChartsOption } from 'echarts'

const loading = ref(false)
const fees = ref<ClientFeeItem[]>([])
const total = ref(0)
const dateRange = ref<[string, string] | null>(null)
const positionOptions = ref<ClientPositionListItem[]>([])
const summary = ref<ClientFeeSummary>({
  currentMonthFee: 0,
  currentYearFee: 0,
  totalFee: 0,
  pendingFee: 0,
  typeAmounts: [],
  productAmounts: [],
  trends: [],
})
const route = useRoute()
const filters = reactive<ClientFeeQuery>({ orderId: Number(route.query.orderId) || undefined, pageNo: 1, pageSize: 20, feeType: '', productId: undefined, status: '' })

watch(dateRange, (value) => {
  filters.startDate = value?.[0]
  filters.endDate = value?.[1]
})

const trendOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 48, right: 24, top: 36, bottom: 42 },
  xAxis: { type: 'category', data: summary.value.trends.map((item) => item.month) },
  yAxis: { type: 'value' },
  series: [
    {
      name: '费用金额',
      type: 'line',
      smooth: true,
      areaStyle: { color: 'rgba(37, 99, 235, 0.12)' },
      data: summary.value.trends.map((item) => item.amount),
      color: '#5931b5',
    },
  ],
}))

const typeOption = computed(() =>
  pieChartOption(
    summary.value.typeAmounts.map((item) => ({ name: item.name, value: item.amount })),
    summary.value.typeAmounts.length ? '费用类型' : '',
  ),
)

const productOption = computed(() =>
  barChartOption(
    summary.value.productAmounts.map((item) => ({ name: cleanText(item.name), value: item.amount })),
    '产品费用',
  ),
)

function money(value?: number | null) {
  return `${formatMoney(value)} 元`
}

function statusTag(status?: string): ElementStatusType {
  const normalized = String(status || '').toUpperCase()
  if (['CHARGED','DEBITED'].includes(normalized)) return 'success'
  if (normalized === 'PENDING') return 'warning'
  if (['REFUNDED', 'CANCELLED', 'CANCELED'].includes(normalized)) return 'info'
  return 'info'
}

function search() {
  filters.pageNo = 1
  loadFees()
}

function resetFilters() {
  filters.feeType = ''
  filters.productId = undefined
  filters.status = ''
  filters.startDate = undefined
  filters.endDate = undefined
  dateRange.value = null
  search()
}

async function loadFees() {
  const response = await getClientFees(filters)
  fees.value = response.data?.records || []
  total.value = Number(response.data?.total || 0)
}

async function loadData() {
  loading.value = true
  try {
    const [feeRes, summaryRes, positionRes] = await Promise.all([
      getClientFees(filters),
      filters.orderId ? null : getClientFeeSummary(),
      positionOptions.value.length ? Promise.resolve(null) : getClientPositions({ pageNo: 1, pageSize: 20 }),
    ])
    fees.value = feeRes.data?.records || []
    total.value = Number(feeRes.data?.total || 0)
    summary.value = summaryRes?.data || summary.value
    if (positionRes?.data?.records) {
      positionOptions.value = positionRes.data.records
    }
  } finally {
    loading.value = false
  }
}

watch(() => route.query.orderId, id => {
  filters.orderId = Number(id) || undefined
  filters.pageNo = 1
  void loadData()
})
onMounted(loadData)
</script>
