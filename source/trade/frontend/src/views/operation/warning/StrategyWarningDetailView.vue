<template>
  <div class="warning-detail-page" v-loading="loading" data-testid="strategy-warning-detail-page">
    <el-card class="operation-card header-card" shadow="never">
      <div class="header-info">
        <div class="page-back-heading">
          <PageBack @click="$router.push('/operation/strategy-warnings')" />
          <h2>{{ detail?.warningTitle || '预警详情' }}</h2>
        </div>
        <p>{{ detail?.warningNo }} / {{ cleanText(detail?.strategyName) }}</p>
      </div>
      <div class="header-actions">
        <el-tag :type="warningLevelType(detail?.warningLevel)">{{ warningLevelText(detail?.warningLevel) }}</el-tag>
        <el-tag :type="warningStatusType(detail?.warningStatus)">{{ warningStatusText(detail?.warningStatus) }}</el-tag>
      </div>
    </el-card>

    <el-card class="operation-card" shadow="never">
      <el-descriptions :column="3" border>
        <el-descriptions-item label="预警类型">{{ warningTypeText(detail?.warningType) }}</el-descriptions-item>
        <el-descriptions-item label="指标值">{{ ratioText(detail?.metricValue) }}</el-descriptions-item>
        <el-descriptions-item label="阈值">{{ ratioText(detail?.thresholdValue) }}</el-descriptions-item>
        <el-descriptions-item label="触发时间">{{ formatDateTimeMinute(detail?.triggerTime) }}</el-descriptions-item>
        <el-descriptions-item label="处理人">{{ detail?.handlerName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="处理时间">{{ formatDateTimeMinute(detail?.handledAt) }}</el-descriptions-item>
        <el-descriptions-item label="预警内容" :span="3">{{ detail?.warningContent || detail?.warningMessage || '-' }}</el-descriptions-item>
        <el-descriptions-item label="建议措施" :span="3">{{ suggestionText }}</el-descriptions-item>
      </el-descriptions>
    </el-card>

    <el-card class="operation-card" shadow="never">
      <template #header><div class="operation-card-title">处理动作</div></template>
      <div class="action-row">
        <el-button @click="doAction('acknowledge')">确认</el-button>
        <el-button type="primary" @click="doAction('process')">开始处理</el-button>
        <el-button type="success" @click="finishAction('resolve')">标记解决</el-button>
        <el-button type="warning" @click="finishAction('ignore')">忽略</el-button>
        <el-button type="danger" @click="finishAction('close')">关闭</el-button>
        <el-button v-if="detail?.warningType === 'REBALANCE_REQUIRED' || detail?.warningType === 'ASSET_DEVIATION'" @click="$router.push(`/operation/strategies/${detail?.strategyId}/rebalance`)">生成再平衡建议</el-button>
      </div>
    </el-card>

    <el-card class="operation-card" shadow="never" data-testid="warning-handle-logs">
      <template #header><div class="operation-card-title">处理记录</div></template>
      <el-timeline>
        <el-timeline-item v-for="item in detail?.handleLogs || []" :key="item.logId" :timestamp="formatDateTimeMinute(item.createTime)">
          <strong>{{ actionText(item.operation) }}：{{ warningStatusText(item.beforeStatus) }} → {{ warningStatusText(item.afterStatus) }}</strong>
          <p>{{ item.operatorName || '-' }} / {{ item.opinion || '已记录处理动作' }}</p>
        </el-timeline-item>
      </el-timeline>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { actionStrategyWarning, getStrategyWarningDetail } from '@/api/strategyRebalanceMonitor'
import type { StrategyWarning } from '@/types/rebalanceMonitor'
import {
  cleanText,
  formatDateTimeMinute,
  formatPercent,
  normalizeRatio,
  warningLevelText,
  warningLevelType,
  warningStatusText,
  warningStatusType,
  warningTypeText,
} from '@/utils/format'

const route = useRoute()
const loading = ref(false)
const detail = ref<StrategyWarning | null>(null)
const warningId = computed(() => Number(route.params.id))

const suggestionText = computed(() => {
  const type = detail.value?.warningType
  if (type === 'CASH_SHORTAGE') return '优先补足现金比例，避免买入建议导致负现金。'
  if (type === 'ASSET_DEVIATION' || type === 'REBALANCE_REQUIRED') return '执行再平衡检查，生成调仓前后对比后再创建任务。'
  if (type?.includes('CONCENTRATION')) return '降低集中持仓，分散至同类基金或资产类别。'
  return '复核策略运行指标，记录处理意见并持续观察。'
})

onMounted(loadDetail)

async function loadDetail() {
  loading.value = true
  try {
    const res = await getStrategyWarningDetail(warningId.value)
    detail.value = res.data
  } finally {
    loading.value = false
  }
}

async function doAction(action: string) {
  await actionStrategyWarning(warningId.value, action)
  ElMessage.success('处理状态已更新')
  await loadDetail()
}

async function finishAction(action: string) {
  const { value } = await ElMessageBox.prompt('请输入处理意见', '处理预警', { inputValue: '已复核风险影响并完成处理。' })
  await actionStrategyWarning(warningId.value, action, value)
  ElMessage.success('处理状态已更新')
  await loadDetail()
}

function ratioText(value?: number | string | null) {
  return value == null || value === '' ? '—' : formatPercent(normalizeRatio(value))
}

function actionText(value?: string) {
  const map: Record<string, string> = {
    acknowledge: '确认',
    process: '开始处理',
    resolve: '标记解决',
    ignore: '忽略',
    close: '关闭',
    handle: '处理',
  }
  return map[String(value || '')] || '处理'
}
</script>

<style scoped>
.warning-detail-page {
  display: grid;
  gap: 16px;
}

.header-actions,
.action-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.header-card :deep(.el-card__body) {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px 20px;
  flex-wrap: wrap;
}

.header-info { min-width: 0; }
.header-info h2 { margin: 0; font-size: 21px; line-height: 32px; color: var(--zh-text); }
.header-info p { margin: 8px 0 0; line-height: 22px; color: var(--zh-muted); overflow-wrap: anywhere; }
.header-actions { min-height: 32px; justify-content: flex-end; margin-left: auto; }

.action-row {
  justify-content: flex-start;
}
</style>
