<template>
  <div class="client-flow-page" v-loading="loading">
    <div class="flow-title-row">
      <div>
        <h1>委托查询</h1>
        <p>查看买入、赎回、调仓和差错补单的处理进度。</p>
      </div>
    </div>

    <div class="client-stat-grid">
      <MetricCard title="委托总数" :value="summary.total" subtitle="当前客户全部委托" :icon="Tickets" :action="() => openGroup('')" />
      <MetricCard title="处理中" :value="summary.processing" subtitle="待提交、处理中或待确认" :icon="Clock" icon-bg="rgba(245, 158, 11, 0.14)" icon-color="#d97706" :action="() => openGroup('GROUP_PROCESSING')" />
      <MetricCard title="已确认" :value="summary.confirmed" subtitle="已完成确认" trend="up" :icon="CircleCheck" icon-bg="rgba(16, 185, 129, 0.12)" icon-color="#10b981" :action="() => openGroup('GROUP_CONFIRMED')" />
      <MetricCard title="失败或异常" :value="summary.abnormal" subtitle="失败、驳回或取消" :icon="Warning" icon-bg="rgba(239, 68, 68, 0.12)" icon-color="#ef4444" :action="() => openGroup('GROUP_ABNORMAL')" />
    </div>

    <SearchPanel class="client-order-search-panel" :model="filters" label-width="118px" :loading="loading" :show-default-actions="false" @search="search" @reset="resetFilters">
      <div class="client-order-filter">
        <el-row :gutter="16">
          <el-col :xl="8" :lg="8" :md="12" :sm="24">
            <el-form-item label="委托编号/产品">
              <el-input v-model="filters.keyword" placeholder="输入编号或产品名称" clearable />
            </el-form-item>
          </el-col>
          <el-col :xl="6" :lg="8" :md="12" :sm="24">
            <el-form-item label="委托类型">
              <el-select v-model="filters.orderType" placeholder="全部类型" clearable>
                <el-option label="买入" value="BUY" />
                <el-option label="定投" value="AUTO_INVEST" />
                <el-option label="赎回" value="REDEEM" />
                <el-option label="调仓" value="REBALANCE" />
                <el-option label="差错补单" value="ERROR_RETRY" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xl="6" :lg="8" :md="12" :sm="24">
            <el-form-item label="委托状态">
              <el-select v-model="filters.orderStatus" placeholder="全部状态" clearable>
                <el-option v-for="group in orderGroups" :key="group.value" :label="group.label" :value="group.value" />
                <el-option label="已创建" value="CREATED" />
                <el-option label="已提交" value="SUBMITTED" />
                <el-option label="处理中" value="PROCESSING" />
                <el-option label="部分确认" value="PARTIAL_CONFIRMED" />
                <el-option label="已确认" value="CONFIRMED" />
                <el-option label="失败" value="FAILED" />
                <el-option label="已驳回" value="REJECTED" />
                <el-option label="已撤销" value="CANCELLED" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :xl="8" :lg="8" :md="12" :sm="24">
            <el-form-item label="产品">
              <el-select v-model="filters.productId" placeholder="全部产品" clearable>
                <el-option v-for="item in positionOptions" :key="item.productId" :label="item.productName" :value="item.productId" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xl="10" :lg="10" :md="12" :sm="24">
            <el-form-item label="申请日期">
              <el-date-picker v-model="dateRange" type="daterange" start-placeholder="开始日期" end-placeholder="结束日期" value-format="YYYY-MM-DD" clearable />
            </el-form-item>
          </el-col>
          <el-col :xl="6" :lg="6" :md="24" :sm="24" class="client-order-filter__actions">
            <div class="client-order-filter__actions-inner">
              <el-button :loading="loading" type="primary" :icon="Search" @click="search">查询</el-button>
              <el-button :icon="RefreshRight" @click="resetFilters">重置</el-button>
            </div>
          </el-col>
        </el-row>
      </div>
    </SearchPanel>

    <DataTable
      v-model:pageNo="filters.pageNo"
      v-model:pageSize="filters.pageSize"
      :rows="orders"
      :total="total"
      :loading="loading"
      row-key="orderId"
      @update:pageNo="loadData"
      @update:pageSize="loadData"
    >
      <template #header>
        <div>
          <strong>委托列表</strong>
          <p class="flow-muted">按申请时间倒序展示当前客户委托。</p>
        </div>
      </template>
      <el-table-column label="委托编号" min-width="170" prop="orderNo" show-overflow-tooltip />
      <el-table-column label="产品名称" min-width="220">
        <template #default="{ row }">
          <strong>{{ cleanText(row.productName) }}</strong>
        </template>
      </el-table-column>
      <el-table-column label="委托类型" width="110">
        <template #default="{ row }"><el-tag effect="light">{{ row.orderTypeLabel }}</el-tag></template>
      </el-table-column>
      <el-table-column label="申请 / 确认份额" width="170" align="right">
        <template #default="{ row }">{{ units(row.applyShare) }} / {{ row.applyShare != null && isPendingConfirmation(row) ? '待确认' : units(row.confirmedShare) }}</template>
      </el-table-column>
      <el-table-column label="申请金额" align="right" width="140">
        <template #default="{ row }">{{ money(row.applyAmount) }}</template>
      </el-table-column>
      <el-table-column label="确认金额" align="right" width="140">
        <template #default="{ row }">{{ confirmedMoney(row) }}</template>
      </el-table-column>
      <el-table-column label="实收费用" align="right" width="120">
        <template #default="{ row }">{{ feeMoney(row) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="120">
        <template #default="{ row }"><el-tag :type="statusTag(row.status)" effect="light">{{ row.statusLabel }}</el-tag></template>
      </el-table-column>
      <el-table-column label="申请时间" width="170">
        <template #default="{ row }">{{ formatDateTimeMinute(row.applyTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="260" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" :icon="View" @click="openOrder(row.orderId)">详情</el-button>
          <el-button link type="primary" :icon="Box" @click="$router.push(`/portfolios/${row.productId}`)">产品</el-button>
          <el-button link type="primary" :icon="Wallet" @click="goPosition(row.productId)">持仓</el-button>
        </template>
      </el-table-column>
    </DataTable>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { orderGroupPage, orderGroups } from '@/utils/clientOrderGroups'
import { units } from '@/utils/clientTrade'
import { useRoute, useRouter } from 'vue-router'
import { Box, CircleCheck, Clock, RefreshRight, Search, Tickets, View, Wallet, Warning } from '@element-plus/icons-vue'
import DataTable from '@/components/table/DataTable.vue'
import MetricCard from '@/components/common/MetricCard.vue'
import SearchPanel from '@/components/form/SearchPanel.vue'
import { getClientOrders, getClientOrderSummary, getClientPositions } from '@/api/clientC2'
import { useClientRefresh } from './useClientRefresh'
import { cleanText, formatDateTimeMinute, formatMoney, toNumber } from '@/utils/format'
import type { ClientOrderListItem, ClientOrderQuery, ClientOrderSummary, ClientPositionListItem } from '@/types/clientC2'
import type { ElementStatusType } from '@/utils/format'

const loading = ref(false)
const router = useRouter()
const route = useRoute()
const orders = ref<ClientOrderListItem[]>([])
const total = ref(0)
const dateRange = ref<[string, string] | null>(null)
const positionOptions = ref<ClientPositionListItem[]>([])
const summary = ref<ClientOrderSummary>({ total: 0, processing: 0, confirmed: 0, abnormal: 0 })
const filters = reactive<ClientOrderQuery>({ pageNo: 1, pageSize: 20, keyword: '', orderType: '', orderStatus: '', productId: undefined })

function applyQuery() {
  const query = route.query
  for (const k of ['keyword', 'orderStatus', 'orderType', 'startDate', 'endDate'] as const) {
    filters[k] = typeof query[k] === 'string' ? query[k] : undefined
  }
  dateRange.value = filters.startDate && filters.endDate ? [filters.startDate, filters.endDate] : null
  filters.pageNo = Math.max(1, Number(query.pageNo) || 1)
  filters.pageSize = Number(query.pageSize) || 20
  filters.productId = Number(query.productId) || undefined
  void loadData()
}

function openGroup(orderStatus: string) {
  const target = { path: route.path, query: orderStatus ? { orderStatus } : {} }
  if (router.resolve(target).fullPath === route.fullPath) applyQuery()
  else void router.push(target)
}

function openOrder(id: number) {
  router.push({ path: `/client/orders/${id}`, query: { ...filters } })
}
watch(dateRange, (value) => {
  filters.startDate = value?.[0]
  filters.endDate = value?.[1]
})

function money(value?: number | null) {
  return `${formatMoney(value)} 元`
}

function isPendingConfirmation(row: ClientOrderListItem) {
  const normalized = String(row.status || '').toUpperCase()
  return ['PENDING', 'CREATED', 'PENDING_APPROVAL', 'SUBMITTED', 'PROCESSING', 'EXECUTING'].includes(normalized) && !row.confirmedTime
}

function confirmedMoney(row: ClientOrderListItem) {
  if (isPendingConfirmation(row) && toNumber(row.confirmedAmount) === 0) {
    return '待确认'
  }
  return money(row.confirmedAmount)
}

function feeMoney(row: ClientOrderListItem) {
  if (isPendingConfirmation(row) && toNumber(row.feeAmount) === 0) {
    return '待计费'
  }
  return money(row.feeAmount)
}

function statusTag(status?: string): ElementStatusType {
  const normalized = String(status || '').toUpperCase()
  if (['CONFIRMED', 'SUCCESS'].includes(normalized)) return 'success'
  if (['FAILED', 'REJECTED', 'CANCELLED', 'CANCELED'].includes(normalized)) return 'danger'
  if (['PARTIAL_CONFIRMED', 'PROCESSING', 'SUBMITTED', 'CREATED'].includes(normalized)) return 'warning'
  return 'info'
}

function search() {
  filters.pageNo = 1
  const target = { path: route.path, query: { ...filters } }
  if (router.resolve(target).fullPath === route.fullPath) void loadData()
  else void router.replace(target)
}

function resetFilters() {
  openGroup('')
}

function goPosition(productId: number) {
  const position = positionOptions.value.find((item) => item.productId === productId)
  if (position) {
    router.push(`/client/positions/${position.positionId}`)
    return
  }
  router.push('/client/positions')
}

let requestId = 0
async function loadData() {
  const current = ++requestId
  loading.value = true
  try {
    const [listRes, summaryRes, positionRes] = await Promise.all([
      orderGroupPage({ ...filters }, getClientOrders),
      getClientOrderSummary(),
      positionOptions.value.length ? Promise.resolve(null) : getClientPositions({ pageNo: 1, pageSize: 100 }),
    ])
    if (current !== requestId) return
    orders.value = listRes.records
    total.value = Number(listRes.total)
    summary.value = summaryRes.data || summary.value
    if (positionRes?.data?.records) {
      positionOptions.value = Array.from(new Map(positionRes.data.records.map(p => [p.productId, p])).values())
    }
  } finally {
    if (current === requestId) loading.value = false
  }
}

watch(() => route.query, applyQuery, { immediate: true })
useClientRefresh(() => {
  if (!loading.value && !['INPUT', 'TEXTAREA'].includes(document.activeElement?.tagName || '')) void loadData()
})
</script>

<style scoped>
.client-order-filter {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.client-order-search-panel :deep(.el-form-item) {
  margin-bottom: 0;
}

.client-order-search-panel :deep(.el-form-item__label) {
  flex: 0 0 118px;
  white-space: nowrap;
  word-break: keep-all;
}

.client-order-search-panel :deep(.el-form-item__content) {
  min-width: 0;
}

.client-order-search-panel :deep(.el-input),
.client-order-search-panel :deep(.el-select),
.client-order-search-panel :deep(.el-date-editor) {
  width: 100%;
}

.client-order-filter__actions {
  display: flex;
  align-items: flex-start;
}

.client-order-filter__actions-inner {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  width: 100%;
}

@media (max-width: 992px) {
  .client-order-filter__actions-inner {
    justify-content: flex-start;
  }
}
</style>
