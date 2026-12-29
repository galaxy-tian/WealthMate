<template>
  <div class="client-flow-page report-page" v-loading="loading">
    <div class="flow-title-row">
      <div>
        <h1>投资报告</h1>
        <p>查看账户月度报告与季度报告，核对资产、收益、持仓、交易、费用和风险指标。</p>
      </div>
      <GenerateReport />
    </div>

    <div class="client-stat-grid">
      <MetricCard v-for="item in statCards" :key="item.label" :title="item.label" :value="item.value" :subtitle="item.subtitle" :icon="item.icon" :icon-bg="item.bg" :icon-color="item.color" />
    </div>

    <SearchPanel :model="filters" :loading="loading" @search="loadData" @reset="resetFilters">
      <el-row :gutter="14">
        <el-col :xl="5" :lg="8" :md="12" :sm="24">
          <el-form-item label="报告类型">
            <el-select v-model="filters.reportType" clearable placeholder="全部报告">
              <el-option label="月度报告" value="MONTHLY" />
              <el-option label="季度报告" value="QUARTERLY" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :xl="5" :lg="8" :md="12" :sm="24">
          <el-form-item label="年份">
            <el-select v-model="filters.year" clearable placeholder="全部年份">
              <el-option v-for="year in years" :key="year" :label="`${year}年`" :value="year" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :xl="6" :lg="8" :md="12" :sm="24">
          <el-form-item label="产品">
            <el-select v-model="filters.productId" clearable filterable placeholder="全部产品">
              <el-option v-for="item in products" :key="item.productId" :label="cleanText(item.productName)" :value="item.productId" />
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>
    </SearchPanel>

    <DataTable
      v-model:pageNo="pageNo"
      v-model:pageSize="pageSize"
      :rows="rows"
      :total="total"
      :loading="loading"
      row-key="reportId"
      @update:pageNo="loadData"
      @update:pageSize="loadData"
    >
      <template #header>
        <div>
          <strong>报告列表</strong>
          <p class="flow-muted">仅展示当前客户账户已发布报告。</p>
        </div>
        <SourceTag source="/api/client/reports" />
      </template>
      <el-table-column label="报告标题" min-width="240" show-overflow-tooltip>
        <template #default="{ row }">
          <strong>{{ cleanText(row.reportTitle) }}</strong>
          <p class="flow-muted">{{ row.reportPeriodLabel }}</p>
        </template>
      </el-table-column>
      <el-table-column label="类型" width="110">
        <template #default="{ row }"><el-tag effect="light">{{ row.reportTypeLabel }}</el-tag></template>
      </el-table-column>
      <el-table-column label="发布时间" width="160">
        <template #default="{ row }">{{ formatDateTimeMinute(row.publishTime) }}</template>
      </el-table-column>
      <el-table-column label="期末资产（元）" width="150">
        <template #default="{ row }">{{ formatMoney(row.closingAsset) }}</template>
      </el-table-column>
      <el-table-column label="本期收益（元）" width="150">
        <template #default="{ row }"><strong :class="toNumber(row.periodIncome) >= 0 ? 'return-up' : 'return-down'">{{ formatMoney(row.periodIncome) }}</strong></template>
      </el-table-column>
      <el-table-column label="本期收益率" width="130">
        <template #default="{ row }">{{ formatPercent(row.periodReturn) }}</template>
      </el-table-column>
      <el-table-column label="风险等级" width="120">
        <template #default="{ row }"><el-tag type="warning" effect="light">{{ row.riskLevelLabel }}</el-tag></template>
      </el-table-column>
      <el-table-column label="操作" width="120" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="router.push(`/client/reports/${row.reportId}`)">查看报告</el-button>
        </template>
      </el-table-column>
    </DataTable>
    <EmptyState v-if="!loading && rows.length === 0" description="暂无投资报告" hint="当前筛选条件下没有已发布报告。" />
  </div>
</template>

<script setup lang="ts">
import GenerateReport from './GenerateReport.vue'
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Document, Files, TrendCharts, Wallet } from '@element-plus/icons-vue'
import DataTable from '@/components/table/DataTable.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import MetricCard from '@/components/common/MetricCard.vue'
import SearchPanel from '@/components/form/SearchPanel.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import { getClientProducts } from '@/api/portfolio'
import { getClientReports, getClientReportStats } from '@/api/clientDisclosureReport'
import { cleanText, formatDateTimeMinute, formatMoney, formatPercent, toNumber } from '@/utils/format'
import type { ClientReportItem } from '@/types/clientDisclosureReport'
import type { PortfolioProduct } from '@/types/portfolio'

const router = useRouter()
const loading = ref(false)
const rows = ref<ClientReportItem[]>([])
const products = ref<PortfolioProduct[]>([])
const stats = ref({ total: 0, currentYear: 0, monthly: 0, quarterly: 0 })
const total = ref(0)
const pageNo = ref(1)
const pageSize = ref(10)
const filters = reactive<{ reportType: string; productId?: number; year?: number }>({
  reportType: '',
  productId: undefined,
  year: undefined,
})
const years = Array.from({length:10},(_,i)=>new Date().getFullYear()-i)

const statCards = computed(() => [
  { label: '报告总数', value: stats.value.total, subtitle: '已发布报告', icon: Files, bg: 'rgba(37, 99, 235, 0.12)', color: '#5931b5' },
  { label: '本年度报告', value: stats.value.currentYear, subtitle: '当前年度', icon: TrendCharts, bg: 'rgba(16, 185, 129, 0.12)', color: '#10b981' },
  { label: '月度报告', value: stats.value.monthly, subtitle: '累计已发布', icon: Document, bg: 'rgba(249, 115, 22, 0.12)', color: '#f97316' },
  { label: '季度报告', value: stats.value.quarterly, subtitle: '累计已发布', icon: Wallet, bg: 'rgba(139, 92, 246, 0.12)', color: '#8b5cf6' },
])

async function loadData() {
  loading.value = true
  try {
    const [listRes, statsRes] = await Promise.all([
      getClientReports({
        pageNo: pageNo.value,
        pageSize: pageSize.value,
        reportType: filters.reportType || undefined,
        productId: filters.productId,
        year: filters.year,
      }),
      getClientReportStats(),
    ])
    rows.value = listRes.data?.records || []
    total.value = listRes.data?.total || 0
    stats.value = statsRes.data || stats.value
  } finally {
    loading.value = false
  }
}

async function loadProducts() {
  const res = await getClientProducts({ pageNo: 1, pageSize: 50, status: 'LISTED' })
  products.value = res.data?.records || []
}

function resetFilters() {
  filters.reportType = ''
  filters.productId = undefined
  filters.year = undefined
  pageNo.value = 1
  loadData()
}

onMounted(() => {
  loadProducts()
  loadData()
})
</script>

<style scoped>
.report-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

</style>
