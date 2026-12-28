<template>
  <div class="factor-log-page" v-loading="loading">
    <el-card class="filter-card" shadow="never">
      <el-form :model="filters" label-width="88px">
        <div class="filter-grid">
          <el-form-item label="批次号">
            <el-input v-model="filters.batchNo" clearable placeholder="输入批次号" />
          </el-form-item>
          <el-form-item label="因子编码">
            <el-input v-model="filters.factorCode" clearable placeholder="输入因子编码" />
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="filters.importStatus" clearable placeholder="全部">
              <el-option label="成功" value="SUCCESS" />
              <el-option label="部分成功" value="PARTIAL_SUCCESS" />
              <el-option label="失败" value="FAILED" />
              <el-option label="处理中" value="PROCESSING" />
            </el-select>
          </el-form-item>
        </div>
        <div class="actions">
          <el-button type="primary" :icon="Search" @click="filters.pageNo=1; loadLogs()">查询</el-button>
          <el-button :icon="RefreshRight" @click="resetFilters">重置</el-button>
          <el-button plain :icon="Upload" @click="router.push('/factors/import')">新建导入</el-button>
        </div>
      </el-form>
    </el-card>

    <DataTable
      v-model:page-no="filters.pageNo"
      v-model:page-size="filters.pageSize"
      :rows="logs"
      :total="total"
      row-key="importLogId"
      :loading="loading"
      @update:page-no="loadLogs"
      @update:page-size="loadLogs"
    >
      <template #header>
        <div class="table-head">
          <div>
            <strong>因子导入日志</strong>
            <span>每次导入任务的处理结果</span>
          </div>
        </div>
      </template>
      <el-table-column label="批次号" min-width="180" show-overflow-tooltip>
        <template #default="{ row }">
          <el-button link type="primary" @click="router.push(`/factor-import-logs/${row.importLogId}`)">{{ row.batchNo || '-' }}</el-button>
        </template>
      </el-table-column>
      <el-table-column label="文件名" prop="fileName" min-width="170" show-overflow-tooltip />
      <el-table-column label="类型" width="110">
        <template #default="{ row }">{{ factorSourceTypeText(row.sourceType) }}</template>
      </el-table-column>
      <el-table-column label="总行数" prop="totalCount" width="100" />
      <el-table-column label="成功" prop="successCount" width="90" />
      <el-table-column label="失败" prop="failCount" width="90" />
      <el-table-column label="状态" width="120">
        <template #default="{ row }">
          <el-tag :type="statusTagType(row.importStatus)" effect="light">{{ factorStatusText(row.importStatus) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作人" prop="operatorName" width="110" />
      <el-table-column label="完成时间" width="160">
        <template #default="{ row }">{{ formatDateTimeMinute(row.finishTime || row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="100" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="router.push(`/factor-import-logs/${row.importLogId}`)">详情</el-button>
        </template>
      </el-table-column>
    </DataTable>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { RefreshRight, Search, Upload } from '@element-plus/icons-vue'
import DataTable from '@/components/table/DataTable.vue'
import { getFactorImportLogs } from '@/api/factor'
import { factorSourceTypeText, factorStatusText, formatDateTimeMinute } from '@/utils/format'
import type { ElementStatusType } from '@/utils/format'
import type { FactorImportLog } from '@/types/operation'

const router = useRouter()
const loading = ref(false)
const logs = ref<FactorImportLog[]>([])
const total = ref(0)
const filters = reactive({
  batchNo: '',
  factorCode: '',
  importStatus: '',
  pageNo: 1,
  pageSize: 10,
})

function statusTagType(value?: string): ElementStatusType {
  if (value === 'SUCCESS') return 'success'
  if (value === 'PARTIAL_SUCCESS') return 'warning'
  if (value === 'FAILED') return 'danger'
  return 'info'
}

function resetFilters() {
  filters.batchNo = ''
  filters.factorCode = ''
  filters.importStatus = ''
  filters.pageNo = 1
  loadLogs()
}

async function loadLogs() {
  loading.value = true
  try {
    const res = await getFactorImportLogs({
      batchNo: filters.batchNo || undefined,
      factorCode: filters.factorCode || undefined,
      importStatus: filters.importStatus || undefined,
      pageNo: filters.pageNo,
      pageSize: filters.pageSize,
    })
    logs.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

onMounted(loadLogs)
</script>

<style scoped>
.factor-log-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.filter-card,
.factor-log-page :deep(.panel-card) {
  border: 1px solid #e5edf6;
  border-radius: 8px;
}

.filter-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(180px, 1fr));
  gap: 12px;
}

.actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
}

.table-head strong,
.table-head span {
  display: block;
}

.table-head span {
  margin-top: 4px;
  color: #64748b;
  font-size: 13px;
}

@media (max-width: 900px) {
  .filter-grid {
    grid-template-columns: 1fr;
  }

  .actions {
    justify-content: flex-start;
    flex-wrap: wrap;
  }
}
</style>
