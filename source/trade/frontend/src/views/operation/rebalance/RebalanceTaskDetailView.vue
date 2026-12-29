<template>
  <div class="task-detail-page" v-loading="loading" data-testid="rebalance-task-detail-page">
    <el-card class="operation-card operation-summary-card header-card" shadow="never">
      <div class="operation-summary-card__main">
        <div class="page-back-heading">
          <PageBack @click="$router.push({ path: route.path.includes('/rebalance-tasks/') ? '/operation/rebalance-tasks' : '/operation/rebalance', query: route.query })" />
          <h2>{{ cleanText(detail?.taskName) || '再平衡任务详情' }}</h2>
        </div>
        <p>{{ detail?.taskNo }}<template v-if="detail?.productName || detail?.strategyName"> / {{ cleanText(detail.productName || detail.strategyName) }}</template></p>
      </div>
      <div class="operation-summary-card__actions header-actions">
        <el-tag :type="rebalanceTaskStatusType(detail?.taskStatus || detail?.status)">{{ rebalanceTaskStatusText(detail?.taskStatus || detail?.status) }}</el-tag>
        <el-button v-if="editable" @click="$router.push({path:`/operation/rebalance/${taskId}/edit`,query:route.query})">编辑计划</el-button>
        <el-button v-if="editable && currentStatus !== 'REJECTED'" @click="validate">校验权重</el-button>
        <el-button v-if="editable && currentStatus !== 'REJECTED'" type="primary" :loading="operating==='submit'" @click="submit">提交审批</el-button>
        <el-button v-if="canConfirmTask" @click="$router.push({path:'/operation/rebalance/approval',query:{taskNo:detail?.taskNo}})">查看审批</el-button>
        <el-button v-if="!single && ['APPROVED','ORDER_GENERATED'].includes(currentStatus)" type="primary" :disabled="!canGenerateOrders" :loading="operating === 'generate'" @click="generateOrders">{{ currentStatus==='ORDER_GENERATED' ? '核对原单' : '生成交易单' }}</el-button>
        <el-button v-if="canCancelTask && !single" @click="cancelTask">取消计划</el-button>
      </div>
    </el-card>

    <el-empty v-if="!loading && !detail" description="未能读取调仓任务，请核对编号后重试。">
      <el-button @click="loadDetail">重新加载</el-button>
    </el-empty>
    <template v-if="detail">
    <el-card class="operation-card" shadow="never">
      <el-descriptions :column="4" border>
        <el-descriptions-item label="关联策略" :span="2">{{ detail?.strategyName || '—' }}</el-descriptions-item>
        <el-descriptions-item label="最近送审">{{ detail?.revision ? `第 ${detail.revision} 版` : '暂无版本' }}</el-descriptions-item>
        <el-descriptions-item label="触发来源">{{ rebalanceModeText(detail?.sourceType) }}</el-descriptions-item>
        <el-descriptions-item :label="single ? '总资产' : '可调资产'">¥{{ formatMoney(detail?.totalAsset) }}</el-descriptions-item>
        <el-descriptions-item label="预计买入">¥{{ formatMoney(detail?.estimatedBuyAmount) }}</el-descriptions-item>
        <el-descriptions-item label="预计卖出">¥{{ formatMoney(detail?.estimatedSellAmount) }}</el-descriptions-item>
        <el-descriptions-item label="预计费用">¥{{ formatMoney(detail?.estimatedFee) }}</el-descriptions-item>
        <el-descriptions-item label="创建时间">{{ formatDateTimeMinute(detail?.createdAt) }}</el-descriptions-item>
        <el-descriptions-item label="送审时间">{{ formatDateTimeMinute(detail?.confirmTime) }}</el-descriptions-item>
        <el-descriptions-item label="操作人">{{ detail?.operatorName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="触发原因" :span="4">{{ rebalanceReasonText(detail.triggerReason) }}</el-descriptions-item>
      </el-descriptions>
    </el-card>

    <el-alert v-if="detail?.rejectReason" type="warning" :closable="false"
      :title="`${rebalanceTaskStatusText(currentStatus)}：${detail.rejectReason}`"
      :description="single ? '请返回单户方案核对进度。审批未通过不会生成交易单。' : editable ? '请先修订并保存草稿。' : ''" />
    <el-alert v-if="canConfirmTask" title="审批中，请由另一名具备复核权限的人员在调仓审批页处理。" :closable="false" />
    <el-alert v-if="!single && currentStatus==='APPROVED' && !detail.orders?.length" type="info" :closable="false"
      :title="canGenerateOrders ? '审批已通过，待手动制单。请核对下方入选账户和权重后点击“生成交易单”。' : '审批已通过，暂无可制单账户。请检查下方筛选结果。'" />
    <el-alert v-if="single && currentStatus === 'APPROVED'" type="info" :closable="false"
      :title="detail.executionStatus === 'CONFIRMED' ? '已确认，尚未制单。请到下方单户方案核对资金和份额后制单。' : '审批已通过。点下方“查看单户方案”，在方案内确认调仓、生成交易单。'" />
    <el-alert v-if="detail.approvalStatus === 'APPROVED' && detail.executionStatus === 'TERMINATED'"
      type="warning" :closable="false" title="该任务审批已通过，后续执行已终止。请核对关联交易单和审批记录，不要重复审批。" />
    <div v-if="detail.accountRebalances?.length" class="plan-links">
      <el-button v-for="plan in detail.accountRebalances" :key="plan.accountRebalanceId" type="primary" plain
        @click="$router.push(`/operation/account-rebalance/${plan.accountRebalanceId}`)">
        查看单户方案 {{ plan.rebalanceNo }}<el-icon class="el-icon--right"><ArrowRight /></el-icon>
      </el-button>
    </div>
    <el-card v-if="logs.length" shadow="never" class="operation-card">
      <template #header>审批记录</template>
      <el-table :data="logs" stripe>
        <el-table-column label="版本" width="128">
          <template #default="{ row }">{{ row.approvalRole?.replace(/V(\d+)/i, '第 $1 版') || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作人" prop="approverName" width="110" />
        <el-table-column label="时间" width="180"><template #default="{row}">{{formatDateTimeMinute(row.approvalTime)}}</template></el-table-column>
        <el-table-column label="结果" width="105"><template #default="{row}">{{row.approvalResult==='SUBMIT'?'已送审':rebalanceTaskStatusText(row.approvalResult)}}</template></el-table-column>
        <el-table-column label="意见" prop="approvalOpinion" min-width="180" />
      </el-table>
    </el-card>
    <AccountScreeningPanel v-if="detail?.accountScreening && !detail.orders?.length" :screening="detail.accountScreening" />
    <el-card v-if="detail?.orders?.length" class="operation-card" shadow="never" data-testid="task-orders">
      <template #header>
        <div class="operation-card-header">
          <div class="operation-card-title">关联交易单（{{ detail.orders.length }}）</div>
        </div>
        <div class="operation-card-subtitle">制单时入选 {{ detail.accounts?.length || counts.accounts }} 户 · 待确认 {{ counts.pending }} 笔 · 未解决差错 {{ counts.open }} 笔 · 在途补单 {{ counts.retry }} 张</div>
      </template>
      <p class="operation-muted">
        待提交 {{ orderStages.created }} 张　待交割 {{ orderStages.pending }} 张　已确认 {{ orderStages.confirmed }} 张　部分确认 {{ orderStages.partial }} 张　其他 {{ orderStages.other }} 张
      </p>
      <el-table :data="detail.orders" stripe max-height="340">
        <el-table-column label="交易单号" min-width="180">
          <template #default="{ row }"><el-button link type="primary" @click="$router.push({ path: `/operation/trades/${row.orderId}`, query: { back: route.fullPath } })">{{ row.orderNo }}</el-button></template>
        </el-table-column>
        <el-table-column prop="accountNo" label="财富账号" min-width="108" />
        <el-table-column prop="customerName" label="客户" />
        <el-table-column label="指令" min-width="106"><template #default="{ row }">{{ typeName(row.orderType) }}</template></el-table-column>
        <el-table-column label="状态" min-width="104"><template #default="{ row }">{{ stateName(row.status) }}</template></el-table-column>
        <el-table-column label="待确认 / 明细" width="122"><template #default="{ row }">{{ row.pendingCount }} / {{ row.itemCount }}</template></el-table-column>
        <el-table-column label="未解决差错" width="112" prop="openErrorCount" />
        <el-table-column label="来源原单" min-width="172"><template #default="{ row }">{{ row.originalOrderNo || '—' }}</template></el-table-column>
      </el-table>
    </el-card>

    <div class="chart-grid">
      <el-card class="operation-card" shadow="never">
        <template #header><div class="operation-card-title">{{ hasSnapshot ? '调整前后权重' : '当前与目标权重' }}</div></template>
        <BaseChart title="调仓前后权重" :option="comparisonOption" height="320" />
      </el-card>
      <el-card class="operation-card" shadow="never">
        <template #header><div class="operation-card-title">建议交易金额</div></template>
        <BaseChart title="建议交易金额" :option="amountOption" height="320" />
      </el-card>
    </div>

    <el-card class="operation-card" shadow="never" data-testid="rebalance-task-items">
      <template #header><div class="operation-card-title">建议交易明细</div></template>
      <el-table :data="detail?.details || []" stripe>
        <el-table-column label="基金" min-width="220"><template #default="{ row }">{{ cleanText(row.fundName) }}</template></el-table-column>
        <el-table-column label="方向" width="90"><template #default="{ row }">{{ rebalanceDirectionText(row.adjustmentDirection || row.tradeDirection) }}</template></el-table-column>
        <el-table-column :label="detail?.sourceType === 'PRODUCT_REBALANCE' ? '产品标准权重' : '当前权重'"><template #default="{ row }">{{ ratioText(row.currentWeight ?? row.oldWeight) }}</template></el-table-column>
        <el-table-column label="目标权重"><template #default="{ row }">{{ ratioText(row.targetWeight ?? row.newWeight) }}</template></el-table-column>
        <el-table-column label="差额（百分点）" width="140" align="right"><template #default="{ row }">{{ row.diffWeight == null ? '—' : formatDecimal(Number(row.diffWeight) * 100, true) }}</template></el-table-column>
        <el-table-column label="调整金额（元）" align="right" min-width="138"><template #default="{ row }">{{ suggestedAmount(row) == null ? '—' : `¥${formatMoney(suggestedAmount(row))}` }}</template></el-table-column>
        <el-table-column label="原因" min-width="180"><template #default="{ row }">{{ toChineseBusinessText(row.reason) }}</template></el-table-column>
      </el-table>
    </el-card>

    <el-card class="operation-card" shadow="never" data-testid="rebalance-task-comparison">
      <template #header><div class="operation-card-title">{{ hasSnapshot ? '调仓前后持仓' : '当前与目标持仓' }}</div></template>
      <el-table :data="comparisonRows" stripe>
        <el-table-column label="基金" min-width="200"><template #default="{ row }">{{ cleanText(row.fundName || row.fundCode) }}</template></el-table-column>
        <el-table-column :label="hasSnapshot ? '调仓前权重' : '当前权重'" align="right" min-width="120"><template #default="{ row }">{{ ratioText(row.beforeWeight) }}</template></el-table-column>
        <el-table-column v-if="hasSnapshot" label="调仓后权重" align="right" min-width="120"><template #default="{ row }">{{ ratioText(row.afterWeight) }}</template></el-table-column>
        <el-table-column label="目标权重" align="right" min-width="120"><template #default="{ row }">{{ ratioText(row.targetWeight) }}</template></el-table-column>
        <el-table-column :label="hasSnapshot ? '调仓前市值（元）' : '当前市值（元）'" align="right" min-width="150"><template #default="{ row }">{{ formatMoney(row.beforeMarketValue) }}</template></el-table-column>
        <el-table-column :label="hasSnapshot ? '调仓后市值（元）' : '目标市值（元）'" align="right" min-width="150"><template #default="{ row }">{{ formatMoney(hasSnapshot ? row.afterMarketValue : row.targetMarketValue) }}</template></el-table-column>
      </el-table>
    </el-card>
    </template>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { progress, stateName, typeName } from '../trade/orderReview'
import { computed, ref } from 'vue'
import { useRecordDetail } from './useRecordDetail'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { EChartsOption } from 'echarts'
import BaseChart from '@/components/chart/BaseChart.vue'
import { ArrowRight } from '@element-plus/icons-vue'
import { suggestedAmount, tradeAmountChart, weightComparisonRows } from './tradeAmountChart'
import AccountScreeningPanel from './AccountScreeningPanel.vue'
import { generateRebalanceOrders, validateRebalanceTask, submitRebalanceTask, getRebalanceApprovalLogs } from '@/api/rebalance'
import { cancelRebalanceTask, getStrategyRebalanceTaskDetail } from '@/api/strategyRebalanceMonitor'
import {
  cleanText,
  formatDateTimeMinute,
  formatMoney,
  formatDecimal,
  normalizeRatio,
  rebalanceDirectionText,
  rebalanceModeText,
  rebalanceTaskStatusText,
  rebalanceTaskStatusType,
  rebalanceReasonText,
  toChineseBusinessText,
} from '@/utils/format'

const route = useRoute()
const operating = ref('')
const { id: taskId, loading, record, refresh: loadDetail, capture } = useRecordDetail(async id => {
  const [task, history] = await Promise.all([
    getStrategyRebalanceTaskDetail(id), getRebalanceApprovalLogs({ taskId: id, pageSize: 200 }),
  ])
  return { task: task.data, logs: history.data.records }
})
const detail = computed(() => record.value?.task)
const orderStages=computed(()=>{
  const rows=detail.value?.orders||[]
  const count=(...states:string[])=>rows.filter(row=>states.includes(row.status||'')).length
  const created=count('CREATED','PENDING_APPROVAL'),pending=count('SUBMITTED','PROCESSING','EXECUTING')
  const confirmed=count('CONFIRMED','SUCCESS'),partial=count('PARTIAL_CONFIRMED')
  return {created,pending,confirmed,partial,other:rows.length-created-pending-confirmed-partial}
})
const counts = computed(() => progress(detail.value?.orders || []))
const logs = computed(() => record.value?.logs || [])
const currentStatus = computed(() => String(detail.value?.taskStatus || detail.value?.status || '').toUpperCase())
const canConfirmTask = computed(() => ['SUBMITTED', 'UNDER_REVIEW', 'PENDING_APPROVAL'].includes(currentStatus.value))
const single = computed(() => detail.value?.sourceType === 'ACCOUNT_REBALANCE')
const editable = computed(() => !single.value && !detail.value?.orders?.length && ['DRAFT','REJECTED','PENDING','CREATED'].includes(currentStatus.value))
const canCancelTask = computed(() => ['DRAFT', 'PENDING', 'SUBMITTED', 'UNDER_REVIEW', 'CREATED', 'PENDING_APPROVAL'].includes(currentStatus.value))
const canGenerateOrders = computed(() => currentStatus.value === 'ORDER_GENERATED' || currentStatus.value === 'APPROVED' && !!detail.value?.accountScreening?.matched.length)

const hasSnapshot = computed(() => !!detail.value?.comparisons?.length)
const comparisonRows = computed(() => weightComparisonRows(detail.value))
const comparisonOption = computed<EChartsOption>(() => {
  const rows = comparisonRows.value
  const weightLabel = (value: unknown) => typeof value === 'number' && Number.isFinite(value) ? `${formatDecimal(value)}%` : '—'
  const weights = (key: 'beforeWeight' | 'afterWeight' | 'targetWeight') =>
    rows.map(row => row[key] == null || row[key] === '' ? '-' : normalizeRatio(row[key]))
  const bar = (name: string, key: Parameters<typeof weights>[0], color: string) => ({
    name, type: 'bar' as const, data: weights(key), barMaxWidth: 40, itemStyle: { color, borderRadius: [5, 5, 0, 0] },
    label: { show: rows.length <= 2, position: 'top' as const, formatter: ({ value }: { value: unknown }) => weightLabel(value) },
  })
  return {
    tooltip: { trigger: 'axis', confine: true, valueFormatter: weightLabel },
    legend: { top: 0, itemHeight: 10, itemWidth: 16 },
    grid: { left: 8, right: 22, top: 54, bottom: 8, containLabel: true },
    xAxis: { type: 'category', axisLabel: { rotate: rows.length > 3 ? 28 : 0, width: 116, overflow: 'truncate' },
      data: rows.map(row => cleanText(row.fundName || row.fundCode)) },
    yAxis: { type: 'value', axisLabel: { formatter: '{value}%' } },
    series: hasSnapshot.value ? [
      bar('调仓前', 'beforeWeight', '#417cef'), bar('调仓后', 'afterWeight', '#14a492'),
      { name: '目标', type: 'line', data: weights('targetWeight'), itemStyle: { color: '#e69732' } },
    ] : [bar('当前', 'beforeWeight', '#417cef'), bar('目标', 'targetWeight', '#14a492')],
  }
})

const amountOption = computed(() => tradeAmountChart(detail.value))

async function validate() {
  const action = capture()
  if (!action.current()) return false
  const {data} = await validateRebalanceTask(action.key)
  if (!action.current()) return false
  const pass = data.status === 'PASS'
  ElMessage({type:pass?'success':'warning', message:String(data.reasons)})
  return pass
}
async function submit() {
  if (operating.value) return
  operating.value = 'submit'
  try {
    const action = capture()
    if (!await validate() || !action.current()) return
    if (!await ElMessageBox.confirm('送审后当前版本不可修改，请核对权重和预计金额。','提交审批',{autofocus:false}).catch(()=>false)) return
    if (!action.current()) return
    await submitRebalanceTask(action.key)
    if (action.current()) await loadDetail()
  } finally { operating.value = '' }
}

async function generateOrders() {
  if (!canGenerateOrders.value || operating.value) return
  const action = capture()
  operating.value = 'generate'
  try {
    if (currentStatus.value==='APPROVED') {
      const ok=await ElMessageBox.confirm('将按当前有效账户逐户生成交易单，提交交易和交割确认需另行处理。','确认生成交易单',{autofocus:false}).catch(()=>false)
      if(!ok || !action.current()) return
    }
    const result = await generateRebalanceOrders(action.key)
    if (!action.current()) return
    ElMessage.success(`关联交易单共 ${result.data.length} 笔`)
  } finally {
    operating.value = ''
    if (action.current()) await loadDetail()
  }
}

async function cancelTask() {
  if (!canCancelTask.value || operating.value) return
  const action = capture()
  operating.value = 'cancel'
  try {
    const input = await ElMessageBox.prompt('请输入取消原因','取消计划',{inputPattern:/\S/,inputErrorMessage:'请填写原因',autofocus:false}).catch(()=>null)
    if (!input || !action.current()) return
    await cancelRebalanceTask(action.key, input.value)
    if (!action.current()) return
    ElMessage.success('任务已取消')
    await loadDetail()
  } finally {
    operating.value = ''
  }
}

function ratioText(value?: number | string | null) {
  return value == null || value === '' ? '—' : `${formatDecimal(normalizeRatio(value))}%`
}
</script>

<style scoped>
.plan-links { display: flex; align-items: center; justify-content: flex-end; flex-wrap: wrap; gap: 12px; }
.plan-links .el-button { margin: 0; height: 36px; padding: 0 16px; border-radius: 8px; font-variant-numeric: tabular-nums; }
.header-actions { display:flex; flex-wrap:wrap; gap:8px; }
.task-detail-page {
  grid-template-columns:minmax(0,1fr);
  display: grid;
  gap: 16px;
}

.chart-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

@media (max-width: 1180px) {
  .chart-grid {
    grid-template-columns: 1fr;
  }
}
</style>
