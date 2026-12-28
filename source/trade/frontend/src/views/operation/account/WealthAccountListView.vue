<template>
  <div class="operation-page" v-loading="loading">
    <div class="wealth-account-metrics">
      <OperationMetricCard v-for="item in accountMetrics" :key="item.title" v-bind="item" />
    </div>

    <el-form @submit.prevent="filters.pageNo=1;loadAccounts()" :model="filters" label-position="top" class="operation-query-bar filter-bar wealth-filter-bar">
      <el-form-item label="客户或账户">
        <el-input v-model="filters.keyword" clearable placeholder="客户姓名、客户编号、账户编号" />
      </el-form-item>
      <el-form-item label="账户状态">
        <el-select v-model="filters.status" clearable placeholder="全部" style="width: 150px">
          <el-option label="有效" value="ACTIVE" />
          <el-option label="暂停" value="SUSPENDED" />
        </el-select>
      </el-form-item>
      <el-form-item class="query-actions">
        <el-button type="primary" :icon="Search" native-type="submit">查询</el-button>
        <el-button :icon="RefreshRight" @click="resetFilters">重置</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="rows" row-key="wealthAccountId" border class="wealth-account-table" :empty-text="failed ? '查询失败，请重试' : '未找到匹配的财富账户'">
      <el-table-column prop="accountNo" label="账户编号" min-width="150" />
      <el-table-column prop="customerName" label="客户姓名" min-width="130" />
      <el-table-column prop="productName" label="组合产品" min-width="180" show-overflow-tooltip />
      <el-table-column label="总资产" width="130" align="right">
        <template #default="{ row }">{{ money(row.totalAsset) }}</template>
      </el-table-column>
      <el-table-column label="可用资金" width="130" align="right">
        <template #default="{ row }">{{ money(row.availableCash) }}</template>
      </el-table-column>
      <el-table-column prop="holdingFundCount" label="持仓基金数" width="110" />
      <el-table-column label="最大偏离" width="110">
        <template #default="{ row }">{{ percent(row.maxDeviation) }}</template>
      </el-table-column>
      <el-table-column prop="riskLevel" label="风险状态" width="110">
        <template #default="{ row }">
          <el-tag :type="riskTagType(row.riskLevel)" effect="light">{{ row.riskLevel==='PASS'?'正常':monitorRiskStatusText(row.riskLevel || 'NORMAL') }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 'ACTIVE' ? 'success' : 'warning'" effect="light">{{ accountStatusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="300" fixed="right">
        <template #default="{ row }">
          <div class="table-actions">
            <el-button link type="primary" :icon="View" @click="$router.push({path:`/operation/wealth-accounts/${row.wealthAccountId}`,query:{...filters}})">查看账户</el-button>
            <el-button link type="primary" :icon="DataAnalysis" @click="analyze(row.wealthAccountId)">偏离分析</el-button>
            <el-button link type="primary" :icon="Operation" @click="$router.push(`/operation/account-rebalance/create?accountId=${row.wealthAccountId}`)">发起调仓</el-button>
          </div>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <el-pagination
        v-model:current-page="filters.pageNo"
        v-model:page-size="filters.pageSize"
        :total="total"
        layout="total, sizes, prev, pager, next"
        @current-change="loadAccounts"
        @size-change="loadAccounts"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { DataAnalysis, Operation, RefreshRight, Search, View } from '@element-plus/icons-vue'
import { analyzeWealthAccountDeviation, getWealthAccounts } from '@/api/accountRebalance'
import { formatDecimal, formatYuan, monitorRiskStatusText, statusText } from '@/utils/format'

const loading = ref(false)
const failed = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
import {useRoute} from 'vue-router'
const route=useRoute()
const filters = reactive({ keyword: String(route.query.keyword||''), status: String(route.query.status||''), pageNo: Number(route.query.pageNo)||1, pageSize: Number(route.query.pageSize)||10 })

const accountMetrics = computed(() => {
  const activeCount = rows.value.filter((row) => row.status === 'ACTIVE').length
  const pageAsset = rows.value.reduce((sum, row) => sum + Number(row.totalAsset || 0), 0)
  const highRiskCount = rows.value.filter((row) => ['HIGH', 'MEDIUM_HIGH', 'ALERT', 'WARNING'].includes(String(row.riskLevel || '').toUpperCase())).length
  return [
    { title: '账户总数', icon: 'list', value: total.value },
    { title: '当前页有效账户', icon: 'done', value: activeCount },
    { title: '当前页总资产', icon: 'coins', value: money(pageAsset) },
    { title: '需关注风险', icon: 'warning', value: highRiskCount },
  ]
})

function money(value?: number | string | null) {
  if (value === null || value === undefined || value === '') return '-'
  return formatYuan(value)
}

function percent(value?: number | string | null) {
  if (value === null || value === undefined || value === '') return '-'
  return `${formatDecimal(Number(value) * 100)}%`
}

function accountStatusText(value?: string | null) {
  const normalized = String(value || '').toUpperCase()
  if (normalized === 'ACTIVE') return '有效'
  if (normalized === 'SUSPENDED') return '暂停'
  return statusText(value)
}

function riskTagType(value?: string | null) {
  const normalized = String(value || '').toUpperCase()
  if (['HIGH', 'ALERT', 'DANGER'].includes(normalized)) return 'danger'
  if (['MEDIUM_HIGH', 'WARNING'].includes(normalized)) return 'warning'
  if (['LOW', 'NORMAL'].includes(normalized)) return 'success'
  return 'info'
}

async function analyze(accountId: number) {
  await analyzeWealthAccountDeviation(accountId)
  ElMessage.success('偏离分析已刷新')
  await loadAccounts()
}

function resetFilters() {
  filters.keyword = ''
  filters.status = ''
  filters.pageNo = 1
  loadAccounts()
}

let queryVersion=0
async function loadAccounts() {
  const version=++queryVersion
  rows.value=[]
  loading.value = true
  failed.value = false
  try {
    const res = await getWealthAccounts({
      keyword: filters.keyword || undefined,
      status: filters.status || undefined,
      pageNo: filters.pageNo,
      pageSize: filters.pageSize,
    })
    if(version!==queryVersion) return
    rows.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch {
    if (version === queryVersion) {
      total.value = 0
      failed.value = true
    }
  } finally {
    if (version === queryVersion) loading.value = false
  }
}

onMounted(loadAccounts)
</script>

<style scoped>
.operation-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.wealth-account-metrics {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.filter-bar {
  background: #fff;
  border: 1px solid #e6edf5;
  border-radius: 8px;
  padding: 16px;
}

.wealth-filter-bar :deep(.el-form-item__label) {
  white-space: nowrap;
}

.wealth-filter-bar :deep(.el-input) {
  width: 260px;
}

.wealth-account-table {
  border-radius: 8px;
  overflow: hidden;
}

.table-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  white-space: nowrap;
}

.pager {
  display: flex;
  justify-content: flex-end;
}

@media (max-width: 1180px) {
  .wealth-account-metrics {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 720px) {
  .wealth-account-metrics {
    grid-template-columns: 1fr;
  }
}
</style>
