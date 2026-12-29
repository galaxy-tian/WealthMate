<template>
  <div class="factor-log-detail" v-loading="loading">
    <el-card class="detail-card" shadow="never">
      <template #header>
        <div class="card-head">
          <div>
            <div class="page-back-heading">
              <PageBack @click="router.push('/factor-import-logs')" />
              <strong>{{ log?.batchNo || '导入日志详情' }}</strong>
            </div>
          </div>
          <el-tag :type="statusTagType(log?.importStatus)" effect="light">{{ factorStatusText(log?.importStatus) }}</el-tag>
        </div>
      </template>
      <el-descriptions :column="3" border>
        <el-descriptions-item label="文件名">{{ log?.fileName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="导入类型">{{ factorSourceTypeText(log?.sourceType) }}</el-descriptions-item>
        <el-descriptions-item label="操作人">{{ log?.operatorName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="总行数">{{ log?.totalCount || 0 }}</el-descriptions-item>
        <el-descriptions-item label="成功行">{{ log?.successCount || 0 }}</el-descriptions-item>
        <el-descriptions-item label="失败行">{{ log?.failCount || 0 }}</el-descriptions-item>
        <el-descriptions-item label="开始时间">{{ formatDateTimeMinute(log?.createdAt) }}</el-descriptions-item>
        <el-descriptions-item label="完成时间">{{ formatDateTimeMinute(log?.finishTime || log?.createdAt) }}</el-descriptions-item>
        <el-descriptions-item label="因子范围">{{ log?.factorCode || '-' }}</el-descriptions-item>
      </el-descriptions>
    </el-card>

    <el-card class="detail-card" shadow="never">
      <template #header>
        <div class="card-head">
          <div>
            <strong>错误明细</strong>
            <span>失败行和失败原因</span>
          </div>
        </div>
      </template>
      <el-table v-if="errorRows.length" :data="errorRows" stripe>
        <el-table-column label="序号" type="index" width="70" />
        <el-table-column label="错误原因" prop="message" min-width="300" show-overflow-tooltip />
      </el-table>
      <EmptyState v-else description="暂无异常内容" />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import EmptyState from '@/components/common/EmptyState.vue'
import { getFactorImportLogDetail } from '@/api/factor'
import { factorSourceTypeText, factorStatusText, formatDateTimeMinute } from '@/utils/format'
import type { ElementStatusType } from '@/utils/format'
import type { FactorImportLog } from '@/types/operation'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const log = ref<FactorImportLog | null>(null)
const errorRows = computed(() => String(log.value?.errorMessage || '').split(';').map((message) => message.trim()).filter(Boolean).map((message) => ({ message })))

function statusTagType(value?: string): ElementStatusType {
  if (value === 'SUCCESS') return 'success'
  if (value === 'PARTIAL_SUCCESS') return 'warning'
  if (value === 'FAILED') return 'danger'
  return 'info'
}

onMounted(async () => {
  loading.value = true
  try {
    const res = await getFactorImportLogDetail(Number(route.params.id))
    log.value = res.data
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.factor-log-detail {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.detail-card {
  border: 1px solid #e5edf6;
  border-radius: 8px;
}

.card-head {
  width: 100%;
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
}

.card-head strong,
.card-head span {
  display: block;
}

.card-head strong {
  margin-top: 8px;
}

.card-head span {
  margin-top: 4px;
  color: #64748b;
  font-size: 13px;
}
</style>
