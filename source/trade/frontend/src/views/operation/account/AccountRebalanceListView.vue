<template>
  <div class="operation-page" v-loading="loading">
    <el-form :model="{ accountNo, rebalanceNo, status }" label-position="top" class="operation-query-bar filter-bar" @submit.prevent="searchRows">
      <el-form-item label="财富账号">
        <el-input v-model.trim="accountNo" clearable placeholder="财富账号或片段" />
      </el-form-item>
      <el-form-item label="调仓编号">
        <el-input v-model.trim="rebalanceNo" clearable placeholder="调仓编号或片段" />
      </el-form-item>
      <el-form-item label="方案状态">
        <el-select v-model="status" clearable placeholder="全部" style="width: 170px">
          <el-option v-for="(label, value) in planLabels" :key="value" :label="label" :value="value" />
        </el-select>
      </el-form-item>
      <el-form-item class="query-actions">
        <el-button type="primary" native-type="submit">查询</el-button>
        <el-button @click="resetFilters">重置</el-button>
      </el-form-item>
      <el-form-item class="query-actions create-action"><el-button type="primary" @click="$router.push('/operation/account-rebalance/create')">创建账户调仓</el-button></el-form-item>
    </el-form>
    <el-table :data="rows" row-key="accountRebalanceId" border :empty-text="failed ? '查询失败，请重试' : '未找到匹配的调仓方案'">
      <el-table-column label="财富账号 / 客户" width="146">
        <template #default="{ row }">{{ row.accountNo }}<div class="operation-muted">{{ row.customerName }}</div></template>
      </el-table-column>
      <el-table-column label="调仓编号 / 审批任务" min-width="185">
        <template #default="{ row }">{{ row.rebalanceNo }}<div class="operation-muted">{{ row.approvalTaskNo || '未关联审批' }}</div></template>
      </el-table-column>
      <el-table-column label="当前进度 / 交易单" :min-width="progressWidth">
        <template #default="{ row }">
          <div class="progress-pair">
            <el-tag effect="light" :type="progressType(row)">{{ planProgress(row) }}</el-tag>
            <span>{{ row.tradeOrderNo || (row.tradeOrderId ? '原单待核对' : '未制单') }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="预计买入 / 卖出" width="155" align="right">
        <template #default="{ row }">{{ money(row.estimatedBuyAmount) }}<div>{{ money(row.estimatedSellAmount) }}</div></template>
      </el-table-column>
      <el-table-column prop="productName" label="组合产品" min-width="165" show-overflow-tooltip />
      <el-table-column label="最大偏离" width="103" align="right"><template #default="{ row }">{{ percent(row.maxDeviation) }}</template></el-table-column>
      <el-table-column label="方案状态" width="145"><template #default="{ row }">{{ planLabels[row.status] || '—' }}</template></el-table-column>
      <el-table-column label="创建时间" width="158"><template #default="{ row }">{{ dateTime(row.createdAt) }}</template></el-table-column>
      <el-table-column label="操作" width="197" fixed="right">
        <template #default="{ row }">
          <div class="table-actions">
            <el-button link type="primary" @click="$router.push(planLocation(row.accountRebalanceId))">查看方案</el-button>
            <el-button v-if="row.tradeOrderId && row.tradeOrderNo" link type="primary"
              @click="openTrade(row.accountRebalanceId, row.tradeOrderId)">查看交易单</el-button>
          </div>
        </template>
      </el-table-column>
    </el-table>
    <div class="pager">
      <el-pagination
        v-model:current-page="pageNo"
        v-model:page-size="pageSize"
        :total="total"
        layout="total, sizes, prev, pager, next"
        @current-change="loadRows"
        @size-change="loadRows"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import { formatDecimal, formatYuan } from '@/utils/format'
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { planLabels, planProgress, type PlanProgress } from './planProgress'
import { getAccountRebalances } from '@/api/accountRebalance'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const failed = ref(false)
const rows = ref<any[]>([])
const progressWidth = computed(() => Math.max(305, ...rows.value.map(row =>
  planProgress(row).length * 14 + String(row.tradeOrderNo || '原单待核对').length * 9 + 56)))
const total = ref(0)
const pageNo = ref(Number(route.query.pageNo)||1)
const pageSize = ref(Number(route.query.pageSize)||10)
const accountNo = ref(routeQueryText(route.query.accountNo))
const rebalanceNo = ref(routeQueryText(route.query.rebalanceNo))
const status = ref(routeQueryText(route.query.status))

function progressType(row: PlanProgress) {
  const state = row.tradeOrderId ? row.tradeOrderStatus : row.approvalStatus || row.status
  if (['REJECTED', 'CANCELLED', 'FAILED'].includes(state || '')) return 'danger'
  if (['COMPLETED', 'SUCCESS', 'CONFIRMED', 'APPROVED'].includes(state || '')) return 'success'
  return 'info'
}

function planLocation(id: number) {
  return {
    path: `/operation/account-rebalance/${id}`,
    query: { accountNo: accountNo.value, rebalanceNo: rebalanceNo.value, status: status.value, pageNo: pageNo.value, pageSize: pageSize.value },
  }
}

function openTrade(planId: number, orderId: number) {
  const back = router.resolve(planLocation(planId)).fullPath
  router.push({ path: `/operation/trades/${orderId}`, query: { back } })
}

function money(value?: number | string | null) {
  if (value === null || value === undefined || value === '') return '-'
  return formatYuan(value)
}

function percent(value?: number | string | null) {
  if (value === null || value === undefined || value === '') return '-'
  return `${formatDecimal(Number(value) * 100)}%`
}

function dateTime(value?: string | null) {
  return value ? value.replace('T', ' ').slice(0, 16) : '-'
}

function searchRows() {
  pageNo.value = 1
  loadRows()
}

function resetFilters() {
  accountNo.value = ''
  rebalanceNo.value = ''
  status.value = ''
  pageNo.value = 1
  loadRows()
}

let version = 0
async function loadRows() {
  const request = ++version
  rows.value = []
  loading.value = true
  failed.value = false
  try {
    const res = await getAccountRebalances({
      accountNo: accountNo.value || undefined,
      rebalanceNo: rebalanceNo.value || undefined,
      status: status.value || undefined,
      pageNo: pageNo.value,
      pageSize: pageSize.value,
    })
    if (request !== version) return
    rows.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch {
    if (request === version) {
      total.value = 0
      failed.value = true
    }
  } finally {
    if (request === version) loading.value = false
  }
}

onMounted(loadRows)

function routeQueryText(value: unknown) {
  if (Array.isArray(value)) {
    return value[0] ? String(value[0]) : ''
  }
  return value ? String(value) : ''
}
</script>

<style scoped>
.operation-page {
  display: flex;
  flex-direction: column;
  min-width: 0;
  gap: 16px;
}

.pager {
  display: flex;
  align-items: flex-start;
  justify-content: flex-end;
  gap: 12px;
}

.table-actions { white-space: nowrap; }
.progress-pair { display: flex; align-items: center; gap: 12px; white-space: nowrap; }
.progress-pair .el-tag { flex: none; }
.filter-bar.operation-query-bar :deep(.el-input) { width: 182px; }
.filter-bar {
  min-width: 0;
  padding: 16px;
  border: 1px solid #e6edf5;
  border-radius: 8px;
  background: #fff;
}
</style>
