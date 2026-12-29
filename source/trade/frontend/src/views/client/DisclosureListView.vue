<template>
  <div class="client-flow-page disclosure-page" v-loading="loading">
    <div class="flow-title-row">
      <div>
        <h1>信息披露</h1>
        <p>查看持仓产品公告、投资报告、风险提示、持仓报告和调仓通知。</p>
      </div>
      <div class="title-actions">
        <SourceTag source="/api/client/disclosures" />
        <el-button type="primary" plain @click="markAllRead">全部标为已读</el-button>
      </div>
    </div>

    <div class="client-stat-grid client-stat-grid--five">
      <MetricCard v-for="item in statCards" :key="item.label" :title="item.label" :value="item.value" :subtitle="item.subtitle" :icon="item.icon" :icon-bg="item.bg" :icon-color="item.color" :action="() => openCategory(item.category)" />
    </div>

    <SearchPanel :model="filters" :loading="loading" @search="search" @reset="resetFilters">
      <el-row :gutter="14">
        <el-col :xl="6" :lg="8" :md="12" :sm="24">
          <el-form-item label="关键词">
            <el-input v-model="filters.keyword" clearable placeholder="搜索标题、摘要或产品" />
          </el-form-item>
        </el-col>
        <el-col :xl="5" :lg="8" :md="12" :sm="24">
          <el-form-item label="持仓产品">
            <el-select v-model="filters.productId" clearable filterable placeholder="全部产品">
              <el-option v-for="item in products" :key="item.productId" :label="cleanText(item.productName)" :value="item.productId" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :xl="5" :lg="8" :md="12" :sm="24">
          <el-form-item label="披露类型">
            <el-select v-model="filters.disclosureType" clearable placeholder="全部类型">
              <el-option v-for="item in disclosureTypes" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :xl="4" :lg="8" :md="12" :sm="24">
          <el-form-item label="阅读状态">
            <el-select v-model="filters.readStatus" clearable placeholder="全部状态">
              <el-option label="未读" value="UNREAD" />
              <el-option label="已读" value="READ" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :xl="4" :lg="8" :md="12" :sm="24">
          <el-form-item label="日期范围">
            <el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" />
          </el-form-item>
        </el-col>
      </el-row>
    </SearchPanel>

    <el-tabs :model-value="activeTab" @update:model-value="activeTab = String($event); search()">
      <el-tab-pane v-for="item in tabs" :key="item.value" :label="item.label" :name="item.value" />
    </el-tabs>

    <DataTable
      v-model:pageNo="pageNo"
      v-model:pageSize="pageSize"
      :rows="rows"
      :total="total"
      :loading="loading"
      row-key="disclosureId"
      @update:pageNo="loadData"
      @update:pageSize="loadData"
    >
      <template #header>
        <div>
          <strong>披露列表</strong>
        </div>
        <SourceTag source="/api/client/disclosures" />
      </template>
      <el-table-column label="标题" min-width="260" show-overflow-tooltip>
        <template #default="{ row }">
          <div class="title-cell">
            <strong>{{ cleanText(row.title) }}</strong>
            <small>{{ cleanText(row.summary) }}</small>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="产品名称" min-width="180" show-overflow-tooltip>
        <template #default="{ row }">{{ cleanText(row.productName) }}</template>
      </el-table-column>
      <el-table-column label="披露类型" width="120">
        <template #default="{ row }"><el-tag effect="light">{{ row.disclosureTypeLabel }}</el-tag></template>
      </el-table-column>
      <el-table-column label="发布时间" width="160">
        <template #default="{ row }">{{ formatDateTimeMinute(row.publishTime) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="120">
        <template #default="{ row }">
          <el-tag :type="row.read ? 'info' : 'danger'" effect="light">{{ row.readStatusLabel }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="标记" width="100">
        <template #default="{ row }">
          <el-tag v-if="row.important" type="warning" effect="light">重要</el-tag>
          <span v-else class="flow-muted">普通</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="210" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="router.push({ path: `/client/disclosures/${row.disclosureId}`, query: route.query })">查看</el-button>
          <el-button v-if="!row.read" link type="primary" @click="markRead(row)">标为已读</el-button>
          <el-button link type="primary" @click="router.push(`/portfolios/${row.productId}`)">查看产品</el-button>
        </template>
      </el-table-column>
    </DataTable>
    <EmptyState v-if="!loading && rows.length === 0" description="暂无可见披露" hint="当前筛选条件下没有已发布披露。" />
  </div>
</template>

<script setup lang="ts">
import { collectPages } from '@/utils/searchPages'
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Bell, Document, Files, TrendCharts, Warning } from '@element-plus/icons-vue'
import DataTable from '@/components/table/DataTable.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import MetricCard from '@/components/common/MetricCard.vue'
import SearchPanel from '@/components/form/SearchPanel.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import { getClientProducts } from '@/api/portfolio'
import {
  getClientDisclosures,
  getClientDisclosureStats,
  markAllClientDisclosuresRead,
  markClientDisclosureRead,
} from '@/api/clientDisclosureReport'
import { cleanText, formatDateTimeMinute } from '@/utils/format'
import type { ClientDisclosureItem } from '@/types/clientDisclosureReport'
import type { PortfolioProduct } from '@/types/portfolio'

const router = useRouter()
const route = useRoute()
const loading = ref(false)
const rows = ref<ClientDisclosureItem[]>([])
const products = ref<PortfolioProduct[]>([])
const total = ref(0)
const pageNo = ref(1)
const pageSize = ref(10)
const dateRange = ref<string[]>([])
const activeTab = ref('ALL')
const stats = ref({ total: 0, unread: 0, riskNotice: 0, investmentReport: 0, rebalanceNotice: 0 })
const filters = reactive<{ keyword: string; productId?: number; disclosureType: string; readStatus: string }>({
  keyword: '',
  productId: undefined,
  disclosureType: '',
  readStatus: '',
})

const disclosureTypes = [
  { label: '产品公告', value: 'ANNOUNCEMENT' },
  { label: '月度报告', value: 'MONTHLY_REPORT' },
  { label: '季度报告', value: 'QUARTERLY_REPORT' },
  { label: '风险提示', value: 'RISK_NOTICE' },
  { label: '持仓报告', value: 'POSITION_REPORT' },
  { label: '调仓通知', value: 'REBALANCE_NOTICE' },
]

const tabs = [
  { label: '全部', value: 'ALL' },
  { label: '产品公告', value: 'ANNOUNCEMENT' },
  { label: '投资报告', value: 'REPORT' },
  { label: '风险提示', value: 'RISK_NOTICE' },
  { label: '持仓报告', value: 'POSITION_REPORT' },
  { label: '调仓通知', value: 'REBALANCE_NOTICE' },
]

const statCards = computed(() => [
  { category: 'ALL', label: '全部披露', value: stats.value.total, subtitle: '已发布可见', icon: Files, bg: 'rgba(37, 99, 235, 0.12)', color: '#5931b5' },
  { category: 'UNREAD', label: '未读披露', value: stats.value.unread, subtitle: '待读取', icon: Bell, bg: 'rgba(239, 68, 68, 0.12)', color: '#ef4444' },
  { category: 'RISK_NOTICE', label: '风险提示', value: stats.value.riskNotice, subtitle: '重点关注', icon: Warning, bg: 'rgba(249, 115, 22, 0.12)', color: '#f97316' },
  { category: 'REPORT', label: '投资报告', value: stats.value.investmentReport, subtitle: '产品报告', icon: Document, bg: 'rgba(16, 185, 129, 0.12)', color: '#10b981' },
  { category: 'REBALANCE_NOTICE', label: '调仓通知', value: stats.value.rebalanceNotice, subtitle: '组合调整', icon: TrendCharts, bg: 'rgba(139, 92, 246, 0.12)', color: '#8b5cf6' },
])

function buildParams() {
  const disclosureType =
    activeTab.value === 'REPORT'
      ? undefined
      : activeTab.value === 'ALL'
        ? filters.disclosureType || undefined
        : activeTab.value
  return {
    pageNo: pageNo.value,
    pageSize: pageSize.value,
    keyword: filters.keyword || undefined,
    productId: filters.productId,
    disclosureType,
    readStatus: filters.readStatus || undefined,
    startDate: dateRange.value?.[0],
    endDate: dateRange.value?.[1],
  }
}

let requestId = 0
async function loadData() {
  const current = ++requestId
  loading.value = true
  try {
    const params = buildParams()
    const reportsOnly = activeTab.value === 'REPORT'
    const [listRes, statsRes] = await Promise.all([
      reportsOnly ? collectPages(pageNo => getClientDisclosures({ ...params, pageNo, pageSize: 50 }))
        : getClientDisclosures(params).then(result => result.data),
      getClientDisclosureStats(),
    ])
    if (current !== requestId) return
    if (Array.isArray(listRes)) {
      const reports = listRes.filter(item => ['MONTHLY_REPORT', 'QUARTERLY_REPORT'].includes(item.disclosureType || '') || ['月度报告', '季度报告'].includes(item.disclosureTypeLabel || ''))
      total.value = reports.length
      rows.value = reports.slice((pageNo.value - 1)*pageSize.value, pageNo.value*pageSize.value)
    } else {
      rows.value = listRes.records
      total.value = listRes.total
    }
    stats.value = statsRes.data || stats.value
  } finally {
    if (current === requestId) loading.value = false
  }
}

async function loadProducts() {
  const res = await getClientProducts({ pageNo: 1, pageSize: 50, status: 'LISTED' })
  products.value = res.data?.records || []
}

function applyQuery() {
  const { tab, readStatus, disclosureType, keyword, productId, startDate, endDate } = route.query
  activeTab.value = tabs.find(item => item.value === tab)?.value || 'ALL'
  filters.readStatus = readStatus === 'UNREAD' || readStatus === 'READ' ? readStatus : ''
  filters.disclosureType = disclosureTypes.find(item => item.value === disclosureType)?.value || ''
  filters.keyword = typeof keyword === 'string' ? keyword : ''
  filters.productId = Number(productId) || undefined
  dateRange.value = typeof startDate === 'string' && typeof endDate === 'string' ? [startDate, endDate] : []
  pageNo.value = 1
  void loadData()
}

function openCategory(category: string) {
  const query = category === 'UNREAD' ? { readStatus: 'UNREAD' } : category === 'ALL' ? {} : { tab: category }
  const target = { path: '/client/disclosures', query }
  if (router.resolve(target).fullPath === route.fullPath) applyQuery()
  else void router.push(target)
}

function search() {
  const query = {
    tab: activeTab.value === 'ALL' ? undefined : activeTab.value,
    keyword: filters.keyword || undefined,
    productId: filters.productId,
    disclosureType: activeTab.value === 'ALL' ? filters.disclosureType || undefined : undefined,
    readStatus: filters.readStatus || undefined,
    startDate: dateRange.value?.[0],
    endDate: dateRange.value?.[1],
  }
  const target = { path: '/client/disclosures', query }
  if (router.resolve(target).fullPath === route.fullPath) applyQuery()
  else void router.replace(target)
}

function resetFilters() {
  openCategory('ALL')
}

async function markRead(row: ClientDisclosureItem) {
  await markClientDisclosureRead(row.disclosureId)
  row.read = true
  row.readStatusLabel = '已读'
  ElMessage.success('已标记为已读')
  await loadData()
}

async function markAllRead() {
  await markAllClientDisclosuresRead()
  ElMessage.success('已全部标为已读')
  await loadData()
}

onMounted(loadProducts)
watch(() => route.query, applyQuery, { immediate: true })
</script>

<style scoped>
.disclosure-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.title-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.title-cell strong,
.title-cell small {
  display: block;
}

.title-cell small {
  margin-top: 4px;
  color: #64748b;
}
</style>
