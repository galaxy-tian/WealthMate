<template>
  <div class="system-page">
    <SearchPanel title="操作日志" :model="filters" :loading="loading" @search="handleSearch" @reset="handleReset">
      <el-row :gutter="16">
        <el-col :xl="4" :lg="6" :md="8" :sm="12" :xs="24">
          <el-form-item label="用户ID">
            <el-input-number v-model="filters.userId" :min="1" style="width: 100%" />
          </el-form-item>
        </el-col>
        <el-col :xl="5" :lg="6" :md="8" :sm="12" :xs="24">
          <el-form-item label="模块">
            <el-input v-model="filters.module" clearable />
          </el-form-item>
        </el-col>
        <el-col :xl="5" :lg="6" :md="8" :sm="12" :xs="24">
          <el-form-item label="操作">
            <el-input v-model="filters.operation" clearable />
          </el-form-item>
        </el-col>
        <el-col :xl="5" :lg="6" :md="8" :sm="12" :xs="24">
          <el-form-item label="结果">
            <el-select v-model="filters.result" clearable placeholder="全部">
              <el-option label="成功" value="SUCCESS" />
              <el-option label="失败" value="FAILED" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :xl="8" :lg="12" :md="24" :sm="24" :xs="24">
          <el-form-item label="时间范围">
            <el-date-picker
              v-model="timeRange"
              type="datetimerange"
              value-format="YYYY-MM-DDTHH:mm:ss"
              start-placeholder="开始时间"
              end-placeholder="结束时间"
              range-separator="至"
              style="width: 100%"
            />
          </el-form-item>
        </el-col>
      </el-row>
    </SearchPanel>

    <DataTable
      :rows="rows"
      :total="total"
      v-model:page-no="filters.pageNo"
      v-model:page-size="filters.pageSize"
      :loading="loading"
      @update:page-no="loadList"
      @update:page-size="loadList"
    >
      <template #header>
        <div class="table-title">日志列表</div>
      </template>

      <el-table-column label="ID" prop="id" width="80" />
      <el-table-column label="用户ID" prop="userId" width="100" />
      <el-table-column label="模块" prop="module" min-width="140" />
      <el-table-column label="操作" prop="operation" min-width="160" />
      <el-table-column label="请求路径" prop="requestUri" min-width="220" show-overflow-tooltip />
      <el-table-column label="方法" prop="requestMethod" width="100" />
      <el-table-column label="IP" prop="ip" width="140" />
      <el-table-column label="结果" prop="result" width="100" />
      <el-table-column label="错误信息" prop="errorMessage" min-width="220" show-overflow-tooltip />
      <el-table-column label="时间" prop="createdAt" min-width="180" />
    </DataTable>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import SearchPanel from '@/components/form/SearchPanel.vue'
import DataTable from '@/components/table/DataTable.vue'
import { getOperationLogs } from '@/api/system'
import type { OperationLog, OperationLogQuery } from '@/types/system'

const loading = ref(false)
const rows = ref<OperationLog[]>([])
const total = ref(0)
const timeRange = ref<string[]>([])

const filters = reactive<OperationLogQuery>({
  userId: undefined,
  module: '',
  operation: '',
  result: '',
  startTime: '',
  endTime: '',
  pageNo: 1,
  pageSize: 10,
})

async function loadList() {
  loading.value = true
  try {
    const res = await getOperationLogs({
      userId: filters.userId || undefined,
      module: filters.module || undefined,
      operation: filters.operation || undefined,
      result: filters.result || undefined,
      startTime: filters.startTime || undefined,
      endTime: filters.endTime || undefined,
      pageNo: filters.pageNo,
      pageSize: filters.pageSize,
    })
    rows.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  filters.pageNo = 1
  loadList()
}

function handleReset() {
  filters.userId = undefined
  filters.module = ''
  filters.operation = ''
  filters.result = ''
  filters.startTime = ''
  filters.endTime = ''
  timeRange.value = []
  filters.pageNo = 1
  filters.pageSize = 10
  loadList()
}

watch(timeRange, (value) => {
  filters.startTime = value?.[0] || ''
  filters.endTime = value?.[1] || ''
})

onMounted(loadList)
</script>

<style scoped>
.system-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.table-title {
  font-size: 16px;
  font-weight: 700;
  color: #10243e;
}
</style>
