<template>
  <div class="operation-page" v-loading="loading">
    <div class="page-back-heading">
      <PageBack @click="returnToErrors" />
      <h1 class="record-heading">差错详情：{{ detail?.errorNo || '-' }}</h1>
    </div>

    <el-descriptions :column="3" border>
      <el-descriptions-item label="处理状态">{{ errorHandleStatusText(detail?.handleStatus) }}</el-descriptions-item>
      <el-descriptions-item label="差错类型">{{ issueErrorTypeText(detail?.errorType) }}</el-descriptions-item>
      <el-descriptions-item label="失败金额">{{ money(detail?.failedAmount) }}</el-descriptions-item>
      <el-descriptions-item label="产品">{{ detail?.productName || '-' }}</el-descriptions-item>
      <el-descriptions-item label="账户">{{ detail?.accountNo || '-' }}</el-descriptions-item>
      <el-descriptions-item label="客户">{{ detail?.customerName || '-' }}</el-descriptions-item>
      <el-descriptions-item label="原交易单号">
        <el-button v-if="detail?.orderId" link type="primary" @click="goTradeOrder(detail.orderId)">{{ detail.orderNo }}</el-button>
        <template v-else>{{ detail?.orderNo || '—' }}</template>
      </el-descriptions-item>
      <el-descriptions-item label="原交割单号">
        <el-button v-if="detail?.settlementId" link type="primary" @click="goSettlement(detail.settlementId)">{{ detail.settlementNo }}</el-button>
        <template v-else>{{ detail?.settlementNo || '—' }}</template>
      </el-descriptions-item>
      <el-descriptions-item label="原基金">{{ detail?.originalFundCode }} {{ detail?.originalFundName || '-' }}</el-descriptions-item>
      <el-descriptions-item label="原基金类型">{{ fundTypeText(detail?.originalFundType) }}</el-descriptions-item>
      <el-descriptions-item label="原基金风险等级">{{ riskText(detail?.originalFundRiskLevel) }}</el-descriptions-item>
      <el-descriptions-item label="替代基金">{{ detail?.replacementFundCode }} {{ detail?.replacementFundName || '未选择' }}</el-descriptions-item>
      <el-descriptions-item v-if="summary" label="原交割结果">{{ settlementStates[summary.originalResult] || '—' }}</el-descriptions-item>
      <el-descriptions-item label="处理意见" :span="summary ? 2 : 3">{{ toChineseBusinessText(detail?.handleOpinion) }}</el-descriptions-item>
      <el-descriptions-item label="失败原因" :span="3">{{ toChineseBusinessText(detail?.errorReason) }}</el-descriptions-item>
    </el-descriptions>
    <div v-if="detail?.settlementId" class="actions trace-actions">
      <el-button class="showcase-action-button" type="primary" @click="goReconciliation">查看对账追踪</el-button>
    </div>

    <section class="panel">
      <div class="section-title">补单额度与处理</div>
      <el-alert v-if="summary?.blockedReason" type="warning" :title="summary.blockedReason" :closable="false" />
      <template v-else-if="summary">
        <div class="operation-ledger-table limits" data-testid="retry-limits">
          <table aria-label="补单额度">
            <thead><tr>
              <th scope="col">补单口径</th><th scope="col">原失败</th><th scope="col">已补成</th>
              <th scope="col">在途占用</th><th scope="col">当前可补</th>
            </tr></thead>
            <tbody>
              <tr>
                <th scope="row">金额（元）</th>
                <td>{{ quantity(summary.failedAmount) }}</td><td>{{ quantity(summary.filledAmount) }}</td>
                <td>{{ quantity(summary.reservedAmount) }}</td><td>{{ quantity(summary.remainingAmount) }}</td>
              </tr>
              <tr v-if="summary.shareBased">
                <th scope="row">原基金份额（份）</th>
                <td>{{ quantity(summary.failedShare) }}</td><td>{{ quantity(summary.filledShare) }}</td>
                <td>{{ quantity(summary.reservedShare) }}</td><td>{{ quantity(summary.remainingShare) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
        <p v-if="summary.active" class="hint">已有{{ canResubmit ? '待下单' : '待交割' }}补单，暂不能再次制单、关闭或标记解决。</p>
        <p v-else-if="canResolve" class="hint">已全部补足。核对下方成交合计，填写处理意见后标记解决。</p>
        <p v-else-if="canCreateRetry" class="hint">尚有未补差额，不能结案。生成补单后仍需复核下发。</p>
        <p v-if="detail?.replacementFundId">替代基金：{{ detail.replacementFundCode }} {{ detail.replacementFundName }} · {{ fundTypeText(detail.replacementFundType) }} · {{ riskText(detail.replacementRiskLevel) }}</p>
      </template>
      <el-alert v-if="canSelectReplacement && detail?.replacementFundId && !detail.replacementEligible" type="warning" :closable="false"
                title="已选基金不再符合替代条件，请重新选择同类基金。" />
      <div v-if="canRefreshCandidates" class="section-title">替代基金推荐</div>
      <el-table v-if="canRefreshCandidates" :data="detail?.candidates || []" border data-testid="replacement-candidates"
                :empty-text="candidateHint">
        <el-table-column prop="fundCode" label="基金代码" width="120" />
        <el-table-column prop="fundName" label="基金名称" min-width="170" />
        <el-table-column label="基金类型" width="150">
          <template #default="{ row }">{{ fundTypeText(row.fundType) }}</template>
        </el-table-column>
        <el-table-column label="风险等级" width="100">
          <template #default="{ row }">{{ riskText(row.riskLevel) }}</template>
        </el-table-column>
        <el-table-column prop="companyName" label="基金公司" min-width="150" />
        <el-table-column label="相似度评分" width="110">
          <template #default="{ row }">{{ formatDecimal(row.similarityScore) }}</template>
        </el-table-column>
        <el-table-column label="推荐理由" min-width="240" show-overflow-tooltip>
          <template #default="{ row }">{{ toChineseBusinessText(row.selectionReason, '基金类型与风险等级匹配，适合作为替代基金。') }}</template>
        </el-table-column>
        <el-table-column label="交易状态" width="96"><template #default><el-tag type="success">可交易</el-tag></template></el-table-column>
        <el-table-column label="操作" fixed="right" width="100">
          <template #default="{ row }">
            <el-tag v-if="detail?.replacementFundId === row.fundId" type="success">已选择</el-tag>
            <el-button v-else link type="primary" :disabled="!canSelectReplacement || !!operating" @click="selectFund(row.fundId)">选择</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="canCreateRetry" class="retry-input">
        <label for="retry-size">{{ summary?.shareBased ? '本次补单份额（份）' : '本次补单金额（元）' }}</label>
        <el-input id="retry-size" v-model="requested" inputmode="decimal" maxlength="23" style="width: 182px" />
        <el-button link type="primary" @click="requested=String(limit)">全部可补</el-button>
        <span v-if="inputError" role="alert">{{ inputError }}</span>
      </div>
      <div class="actions">
        <el-button v-if="canValidatePlan" type="primary" :loading="operating === 'validate'" :disabled="!detail?.replacementFundId" @click="validatePlan">风险校验</el-button>
        <el-button v-if="canCreateRetry && !summary?.shareBased" type="primary" :loading="operating === 'create'" :disabled="!detail?.replacementEligible || !!operating || !!inputError" @click="createOrder(false)">生成补单</el-button>
        <el-button v-if="canCreateRetry" :disabled="!!operating || !!inputError" @click="createOrder(true)">按原基金重试</el-button>
        <el-button v-if="canResubmit" type="success" :loading="operating === 'resubmit'" @click="resubmit">重新下发</el-button>
        <el-button v-if="canResolve" type="primary" :disabled="!!operating" @click="finish('resolve')">标记解决</el-button>
        <el-button v-if="canResolve" :disabled="!!operating" @click="finish('close')">关闭差错</el-button>
      </div>
    </section>

    <section class="panel">
      <div class="section-title">差错补单与二次交割</div>
      <el-alert v-if="detail?.retryOrderStatus === 'REJECTED'" type="warning" :closable="false" :title="`补单已驳回。请核对意见；如仍需原基金补单，请在上方点击“按原基金重试”。`" />
      <RetryHistory v-if="(summary && !summary.blockedReason) || unverifiedRetries.length" :summary="summary?.blockedReason ? undefined : summary"
        :unverified-orders="unverifiedRetries" />
      <div v-if="summary?.blockedReason && detail?.retrySettlements?.length" class="actions">
        <el-button v-for="row in detail.retrySettlements" :key="row.deliveryId" type="primary" link
          @click="goSettlement(row.deliveryId)">查看交割 {{ row.deliveryNo }}</el-button>
      </div>
    </section>

    <section class="panel">
      <div class="section-title">处理时间线</div>
      <p v-if="detail?.resolvedAt">处理人：{{ detail.handlerName }} · {{ detail.closedAt ? '关闭' : '解决' }}时间：{{ dateTime(detail.resolvedAt) }} · {{ detail.handleOpinion }}</p>
      <el-timeline>
        <el-timeline-item v-for="log in detail?.logs || []" :key="log.logId" :timestamp="dateTime(log.createTime)">
          {{ log.operatorName || '系统' }} · {{ operationText(log.operationType) }}：{{ displayOperationContent(log.operationContent) }}
        </el-timeline-item>
      </el-timeline>
    </section>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { getOperationTradeOrderDetail } from '@/api/operationTrade'
import RetryHistory from './RetryHistory.vue'
import { settlementStates } from './orderReview'
import { errorHandleStatusText, issueErrorTypeText, quantity, retryInput, type RetrySummary } from './retry'
import { confirmInstruction } from './orderDialogs'
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { formatDecimal, formatYuan, fundTypeText, riskText, toChineseBusinessText } from '@/utils/format'
import {
  closeErrorTrade,
  createRetryOrder,
  getTradeErrorDetail,
  refreshReplacementCandidates,
  resubmitErrorTask,
  resolveErrorTrade,
  selectReplacementFund,
  validateErrorPlan,
} from '@/api/tradeError'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const operating = ref('')
const detail = ref<any>(null)
const errorId = Number(route.params.id)
const currentStatus = computed(() => String(detail.value?.handleStatus || '').toUpperCase())
const summary = computed<RetrySummary | undefined>(() => detail.value?.retrySummary)
const unverifiedRetries = computed(() => {
  const latest = detail.value
  if (!latest?.retryOrderNo) return []
  const listed = !summary.value?.blockedReason && summary.value?.attempts.some(row =>
    row.orderId === latest.retryOrderId || row.orderNo === latest.retryOrderNo)
  return listed ? [] : [{ id: latest.retryOrderId, orderNo: latest.retryOrderNo, status: latest.retryOrderStatus }]
})
const requested = ref('')
const limit = computed(() => Number(summary.value?.shareBased ? summary.value.remainingShare : summary.value?.remainingAmount))
const inputError = computed(() => retryInput(requested.value, limit.value))
const canCreateRetry = computed(() => ['OPEN','ANALYZING','REPLACEMENT_SELECTED','PARTIAL_RESOLVED'].includes(currentStatus.value)
  && !!summary.value && !summary.value.active && !summary.value.blockedReason && limit.value > 0)
const canRefreshCandidates = computed(() => canCreateRetry.value && !summary.value?.shareBased)
const canSelectReplacement = canRefreshCandidates
const candidateHint = computed(() => {
  if (!canRefreshCandidates.value) return '暂无同类候选记录'
  if (!detail.value?.logs?.some((log: { operationType: string }) => log.operationType === 'REFRESH_CANDIDATES')) {
    return '暂未列出合格候选，请点击“刷新候选基金”核对最新可交易标的。'
  }
  return '暂无可用同类替代基金。差错状态未改变，不会自动补单。'
})
const canValidatePlan = canSelectReplacement
const canResubmit = computed(() => currentStatus.value === 'RETRY_ORDER_CREATED' && summary.value?.active && !summary.value.blockedReason)
const canResolve = computed(() => currentStatus.value === 'RESUBMITTED' && summary.value?.complete)

function operationText(value?: string) {
  const map: Record<string, string> = {
    CREATE: '创建差错',
    ANALYZE: '差错分析',
    REFRESH_CANDIDATES: '刷新候选',
    SELECT_REPLACEMENT: '选择替代基金',
    CREATE_RETRY_ORDER: '生成补单',
    REJECT_RETRY: '补单驳回',
    RESUBMIT: '重新下发',
    RETRY_SETTLED: '补单交割',
    RESOLVE: '标记解决',
    IGNORE: '忽略',
    CLOSE: '关闭',
  }
  return map[String(value || '')] || '处理'
}

function displayOperationContent(value?: string | null) {
  if (!value) return '已记录处理动作'
  return toChineseBusinessText(value, '已记录处理动作')
}

function money(value?: number | string | null) {
  if (value === null || value === undefined || value === '') return '-'
  return formatYuan(value)
}

function dateTime(value?: string | null) {
  return value ? value.replace('T', ' ').slice(0, 16) : '-'
}

async function loadDetail() {
  loading.value = true
  try {
    const res = await getTradeErrorDetail(errorId)
    const preserve = canCreateRetry.value && res.data?.retryOrderId === detail.value?.retryOrderId
    detail.value = res.data
    if (!preserve) requested.value = String(limit.value)
  } finally {
    loading.value = false
  }
}

async function refreshCandidates() {
  if (!canRefreshCandidates.value || operating.value) return
  operating.value = 'refresh'
  try {
    await refreshReplacementCandidates(errorId)
    await loadDetail()
    if (detail.value?.candidates?.length) ElMessage.success('同类候选基金已刷新')
    else ElMessage.warning('暂无可用同类替代基金，差错状态未改变')
  } finally {
    operating.value = ''
  }
}

async function selectFund(fundId: number) {
  if (!canSelectReplacement.value || operating.value) return
  operating.value = 'select'
  try {
    await selectReplacementFund(errorId, { replacementFundId: fundId, operatorName: '交易运营员', opinion: '选择该基金作为替代方案' })
    ElMessage.success('替代基金已选择')
    await loadDetail()
  } finally {
    operating.value = ''
  }
}

async function validatePlan() {
  if (!canValidatePlan.value || operating.value) return
  operating.value = 'validate'
  try {
    const res = await validateErrorPlan(errorId)
    const result = res.data
    if (result?.status === 'PASS') ElMessage.success('校验结果：通过')
    else if (result?.status === 'WARNING') ElMessage.warning(result.warnings.join('；'))
    else ElMessage.error(result?.reasons?.join('；') || '校验未通过')
  } finally {
    operating.value = ''
  }
}

async function createOrder(original: boolean) {
  if (!canCreateRetry.value || operating.value || inputError.value) return
  const value = Number(requested.value)
  const byShare = summary.value?.shareBased
  const fund = original ? detail.value.originalFundName : detail.value.replacementFundName
  const chosen = original ? undefined : detail.value.replacementFundId
  operating.value = 'create'
  try {
    const confirmed = await ElMessageBox.confirm(`${detail.value.accountNo} · ${fund} · ${value} ${byShare ? '份' : '元'}。生成后请复核下发。`, original ? '确认原基金重试' : '确认替代补单', {
      confirmButtonText:'确认生成', cancelButtonText:'取消', closeOnClickModal:false,
    }).catch(() => false)
    if (!confirmed || Number(route.params.id) !== errorId) return
    await createRetryOrder(errorId, {
      handleMethod: original ? 'RETRY_ORIGINAL' : 'REPLACE_FUND', replacementFundId: chosen,
      ...(byShare ? {adjustedShare: value} : {adjustedAmount: value}), opinion: '生成差错补单',
    })
    await loadDetail()
    ElMessage.success(`补单 ${detail.value.retryOrderNo} 已生成，请查看补单交易单并复核下单`)
  } finally {
    operating.value = ''
  }
}

function goSettlement(id: number) {
  router.push({ path: `/operation/settlements/${id}`, query: { back: route.fullPath } })
}

function goTradeOrder(id?: number) {
  if (id) router.push({ path: `/operation/trades/${id}`, query:{back:route.fullPath} })
}

function returnToErrors() {
  const back = String(route.query.back || '')
  router.push(/^\/operation\/(reconciliation|settlements\/\d+|trades\/\d+)(?:\?|$)/.test(back) ? back : '/operation/trade-errors')
}

function goReconciliation() {
  if (!detail.value?.settlementId) return
  router.push({ path: '/operation/reconciliation', query: { deliveryId: detail.value.settlementId } })
}

async function resubmit() {
  if (!canResubmit.value || operating.value) return
  operating.value = 'resubmit'
  try {
    const { data } = await getOperationTradeOrderDetail(detail.value.retryOrderId)
    if (!await confirmInstruction(data) || Number(route.params.id) !== errorId) return
    await resubmitErrorTask(errorId)
    ElMessage.success('补单已重新下发')
    await loadDetail()
  } finally {
    operating.value = ''
  }
}

async function finish(action: 'resolve' | 'close') {
  if (!canResolve.value || operating.value) return
  operating.value = action
  const close = action === 'close'
  const verb = close ? '关闭' : '解决'
  try {
    const result = await ElMessageBox.prompt(`请核对 ${detail.value.errorNo} 的原单与补单，并填写${verb}意见。`, close ? '关闭差错' : '标记解决', {
      confirmButtonText:`确认${verb}`, cancelButtonText:'取消', closeOnClickModal:false, autofocus:false,
      inputValidator: value => !!value?.trim() && value.trim().length <= 500 || `请填写 1–500 字${verb}意见`,
    }).catch(() => null)
    if (!result || Number(route.params.id) !== errorId) return
    const submit = close ? closeErrorTrade : resolveErrorTrade
    await submit(errorId, result.value.trim())
    ElMessage.success(`差错已${verb}`)
    await loadDetail()
  } finally {
    operating.value = ''
  }
}

onMounted(loadDetail)
</script>

<style scoped>
.operation-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.limits :is(td, th:not(:first-child)) { text-align: right; }
.limits td:last-child { color: var(--zh-primary, #472398); font-weight: 600; }
.hint { color: var(--zh-muted, #52637f); font-size: 14px; }
.retry-input { display:flex; flex-wrap:wrap; align-items:center; gap:12px; margin-top:16px; }
.retry-input [role=alert] { color:#b42318; }
.panel {
  min-width:0;
  background: #fff;
  border: 1px solid #e6edf5;
  border-radius: 8px;
  padding: 16px;
}

.section-title {
  font-size: 16px;
  font-weight: 700;
  margin-bottom: 12px;
}

.actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 12px;
}

.sub-table {
  margin-top: 12px;
}

.trace-actions :deep(.el-button) {
  box-shadow: none;
}

.trace-actions :deep(.showcase-action-button),
.trace-actions :deep(.showcase-action-button:visited) {
  color: #fff;
  background-color: #5931b5;
  border-color: #5931b5;
}

.trace-actions :deep(.showcase-action-button:hover),
.trace-actions :deep(.showcase-action-button:focus) {
  color: #fff;
  background-color: #472398;
  border-color: #472398;
}

.trace-actions :deep(.showcase-action-button:active) {
  color: #fff;
  background-color: #1e40af;
  border-color: #1e40af;
}
</style>
