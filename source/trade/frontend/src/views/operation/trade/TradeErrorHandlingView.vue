<template>
  <div class="operation-page" v-loading="loading">
    <el-row :gutter="12" class="metric-row">
      <el-col v-for="card in metricCards" :key="card.title" :xs="24" :sm="12" :md="6">
        <OperationMetricCard v-bind="card" />
      </el-col>
    </el-row>

    <el-form @submit.prevent :model="filters" label-position="top" class="operation-query-bar filter-bar">
      <el-form-item label="关键字">
        <el-input v-model="filters.keyword" clearable placeholder="差错、原单、补单、交割、产品或账户" @keyup.enter="filters.pageNo=1;loadErrors()" />
      </el-form-item>
      <el-form-item label="差错类型">
        <el-select v-model="filters.errorType" clearable placeholder="全部" style="width: 180px">
          <el-option v-for="item in errorTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="处理状态">
        <el-select v-model="filters.handleStatus" clearable placeholder="全部" style="width: 180px">
          <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item class="query-actions">
        <el-button type="primary" @click="filters.pageNo=1; loadErrors()">查询</el-button>
        <el-button @click="resetFilters">重置</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="rows" row-key="errorId" border>
      <el-table-column prop="errorNo" label="差错编号" min-width="150" />
      <el-table-column prop="productName" label="产品名称" min-width="170" show-overflow-tooltip />
      <el-table-column label="账户" min-width="160">
        <template #default="{ row }">{{ row.accountNo }} / {{ row.customerName }}</template>
      </el-table-column>
      <el-table-column prop="originalFundName" label="原基金" min-width="160" show-overflow-tooltip />
      <el-table-column label="差错类型" width="150">
        <template #default="{ row }">{{ errorTypeText(row.errorType) }}</template>
      </el-table-column>
      <el-table-column label="失败金额" width="130" align="right">
        <template #default="{ row }">{{ money(row.failedAmount) }}</template>
      </el-table-column>
      <el-table-column label="处理状态" width="140">
        <template #default="{ row }">
          <el-tag :type="statusTag(row.handleStatus)">{{ statusText(row.handleStatus) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="创建时间" width="160">
        <template #default="{ row }">{{ dateTime(row.createTime) }}</template>
      </el-table-column>
      <el-table-column prop="handlerName" label="处理人" width="110" />
      <el-table-column label="操作" width="180" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="$router.push(`/operation/trade-errors/${row.errorId}`)">查看</el-button>
          <el-button v-if="row.handleStatus==='OPEN'" link type="primary" @click="quickAnalyze(row.errorId)">分析</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <el-pagination
        v-model:current-page="filters.pageNo"
        v-model:page-size="filters.pageSize"
        :total="total"
        layout="total, sizes, prev, pager, next"
        @current-change="loadErrors"
        @size-change="loadErrors"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import { formatYuan } from '@/utils/format'
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { analyzeErrorTrade, getTradeErrorTasks } from '@/api/tradeError'

const loading = ref(false)
const rows = ref<any[]>([])
const total = ref(0)

const filters = reactive({
  keyword: '',
  errorType: '',
  handleStatus: '',
  pageNo: 1,
  pageSize: 10,
})

const errorTypeOptions = [
  { label: '基金暂停交易', value: 'FUND_SUSPENDED' },
  { label: '基金交易受限', value: 'FUND_RESTRICTED' },
  { label: '可用资金不足', value: 'INSUFFICIENT_BALANCE' },
  { label: '可用份额不足', value: 'INSUFFICIENT_SHARE' },
  { label: '净值数据缺失', value: 'NAV_MISSING' },
  { label: '账户交易受限', value: 'ACCOUNT_RESTRICTED' },
  { label: '超出交易限额', value: 'LIMIT_EXCEEDED' },
  { label: '基金确认失败', value: 'CONFIRMATION_FAILED' },
  { label: '数据异常', value: 'DATA_ERROR' },
  { label: '其他', value: 'OTHER' },
]

const statusOptions = [
  { label: '待处理', value: 'OPEN' },
  { label: '分析中', value: 'ANALYZING' },
  { label: '已选择替代基金', value: 'REPLACEMENT_SELECTED' },
  { label: '已生成补单', value: 'RETRY_ORDER_CREATED' },
  { label: '已重新下发', value: 'RESUBMITTED' },
  { label: '部分解决', value: 'PARTIAL_RESOLVED' },
  { label: '已解决', value: 'RESOLVED' },
  { label: '已忽略', value: 'IGNORED' },
  { label: '已关闭', value: 'CLOSED' },
]

const metricCards = computed(() => [
  { title: '差错总数', icon: 'list', value: total.value },
  { title: '待处理', icon: 'clock', value: rows.value.filter((item) => item.handleStatus === 'OPEN').length },
  { title: '处理中', icon: 'play', value: rows.value.filter((item) => ['ANALYZING', 'REPLACEMENT_SELECTED', 'RETRY_ORDER_CREATED', 'RESUBMITTED'].includes(item.handleStatus)).length },
  { title: '已解决', icon: 'done', value: rows.value.filter((item) => ['RESOLVED', 'CLOSED'].includes(item.handleStatus)).length },
])

function errorTypeText(value?: string) {
  return errorTypeOptions.find((item) => item.value === value)?.label || '其他'
}

function statusText(value?: string) {
  return statusOptions.find((item) => item.value === value)?.label || '待处理'
}

function statusTag(value?: string) {
  if (['RESOLVED', 'CLOSED'].includes(String(value))) return 'success'
  if (['IGNORED'].includes(String(value))) return 'info'
  if (['OPEN', 'ANALYZING'].includes(String(value))) return 'warning'
  return 'primary'
}

function money(value?: number | string | null) {
  if (value === null || value === undefined || value === '') return '-'
  return formatYuan(value)
}

function dateTime(value?: string | null) {
  return value ? value.replace('T', ' ').slice(0, 16) : '-'
}

function resetFilters() {
  filters.keyword = ''
  filters.errorType = ''
  filters.handleStatus = ''
  filters.pageNo = 1
  loadErrors()
}

async function quickAnalyze(errorId: number) {
  await analyzeErrorTrade(errorId)
  ElMessage.success('已进入分析中')
  await loadErrors()
}

let searchVersion = 0
async function loadErrors() {
  const request = ++searchVersion
  rows.value = []
  loading.value = true
  try {
    const res = await getTradeErrorTasks({
      keyword: filters.keyword || undefined,
      errorType: filters.errorType || undefined,
      handleStatus: filters.handleStatus || undefined,
      pageNo: filters.pageNo,
      pageSize: filters.pageSize,
    })
    if (request !== searchVersion) return
    rows.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    if (request === searchVersion) loading.value = false
  }
}

onMounted(loadErrors)
</script>

<style scoped>
.operation-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.filter-bar {
  background: #fff;
  border: 1px solid #e6edf5;
  border-radius: 8px;
  padding: 16px;
}

.pager {
  display: flex;
  justify-content: flex-end;
}
</style>
