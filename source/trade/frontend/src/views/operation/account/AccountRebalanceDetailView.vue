<template>
  <div class="operation-page" v-loading="loading">
    <div class="page-back-heading">
      <PageBack @click="$router.push({path:'/operation/account-rebalance',query:route.query})" />
      <h1 class="record-heading">账户调仓详情：{{ detail?.rebalanceNo || '-' }}</h1>
    </div>

    <el-empty v-if="!loading && !detail" description="未能读取账户调仓方案，请核对编号后重试。">
      <el-button @click="loadDetail">重新加载</el-button>
    </el-empty>
    <template v-if="detail">
    <el-alert v-if="pendingApproval" type="warning" show-icon :closable="false"
      :title="`审批中：${detail.approvalTaskNo} 尚未通过独立审批`"
      description="资金和份额校验不能代替审批。请由另一名审批人在「调仓审批」按此任务号复核，通过后再点「重新校验与预览」。" />
    <el-alert v-else-if="reviewStopped" type="warning" show-icon :closable="false"
      :title="`审批${rebalanceTaskStatusText(detail.approvalStatus)}，未生成交易单`"
      description="这不是交易单驳回。如仍需调仓，点“重新制定方案”并用新的审批任务号送审。" />
    <el-alert v-else-if="canReview && detail?.approvalStatus!=='APPROVED'" type="info" :closable="false" title="须先通过独立审批，再确认方案。无关联审批的方案请重新发起。" />
    <el-alert v-else-if="canConfirm" type="info" :closable="false" title="审批已通过。核对明细后点“确认调仓”，再生成交易单。" />
    <el-alert v-else-if="currentStatus==='CONFIRMED' && !detail?.tradeOrderId && preview?.validation.status==='PASS'" type="info" :closable="false" title="方案已确认，尚未制单。点“生成交易单”后可查看原单。" />
    <div v-if="detail?.tradeOrderId && detail.tradeOrderNo" class="order-entry">
      <div><strong>{{ detail.tradeOrderNo }} · {{ tradeStatusText(detail.tradeOrderStatus) }}</strong>
        <div v-if="detail.tradeOrderStatus==='CREATED'" class="operation-muted">要取消或驳回这笔交易，请进入交易单详情，在右上角操作。</div>
      </div>
      <el-button type="primary" plain @click="openOrder(detail.tradeOrderId)">查看交易单</el-button>
    </div>
    <el-alert v-if="preview" :type="preview.validation.status !== 'PASS' ? 'warning' : pendingApproval ? 'info' : 'success'" :closable="false" :title="preview.validation.reasons.join('；')" />
    <el-alert v-if="detail?.tradeOrderId && ['REJECTED','CANCELLED'].includes(detail.tradeOrderStatus || currentStatus)" title="原单已失效，请重新创建账户调仓方案。" type="warning" :closable="false" />
    <el-descriptions :column="3" border>
      <el-descriptions-item label="审批任务"><el-button v-if="detail?.approvalTaskId" plain type="primary" @click="$router.push(`/operation/rebalance/${detail.approvalTaskId}`)">{{detail.approvalTaskNo}}</el-button><span v-else>未关联</span></el-descriptions-item>
      <el-descriptions-item :label="detail?.tradeOrderId ? '任务进度' : '审批进度'">
        <el-tag :type="pendingApproval ? 'warning' : rebalanceTaskStatusType(detail?.approvalStatus)">{{ rebalanceTaskStatusText(detail?.approvalStatus) }}</el-tag>
      </el-descriptions-item>
      <el-descriptions-item label="发起人">{{detail?.creatorName}}</el-descriptions-item>
      <el-descriptions-item label="确认人">{{detail?.confirmerName || '—'}}</el-descriptions-item>
      <el-descriptions-item label="确认时间">{{detail?.confirmedAt?.replace('T',' ') || '—'}}</el-descriptions-item>
      <el-descriptions-item label="偏离风险">{{Number(detail?.maxDeviation)>0.1?'需关注':'正常'}}</el-descriptions-item>
      <el-descriptions-item label="账户">{{ detail?.accountNo || '-' }}</el-descriptions-item>
      <el-descriptions-item label="客户">{{ detail?.customerName || '-' }}</el-descriptions-item>
      <el-descriptions-item label="状态">{{ planLabels[currentStatus] || '—' }}</el-descriptions-item>
      <el-descriptions-item label="组合产品">{{ detail?.productName || '-' }}</el-descriptions-item>
      <el-descriptions-item label="最大偏离">{{ percent(detail?.maxDeviation) }}</el-descriptions-item>
      <el-descriptions-item label="预计费用">{{ money(detail?.estimatedFee) }}</el-descriptions-item>
      <el-descriptions-item label="预计买入">{{ money(detail?.estimatedBuyAmount) }}</el-descriptions-item>
      <el-descriptions-item label="预计卖出">{{ money(detail?.estimatedSellAmount) }}</el-descriptions-item>
      <el-descriptions-item label="确认意见">{{ detail?.confirmOpinion || '-' }}</el-descriptions-item>
    </el-descriptions>

    <section class="panel">
      <div class="section-title">调仓明细</div>
      <el-table :data="detail?.details || []" border>
        <el-table-column label="基金" min-width="170">
          <template #default="{row}"><div>{{ row.fundName }}</div><small class="operation-muted">{{ row.fundCode }}</small></template>
        </el-table-column>
        <el-table-column label="标准权重"><template #default="{ row }">{{ percent(row.standardWeight) }}</template></el-table-column>
        <el-table-column label="当前权重"><template #default="{ row }">{{ percent(row.currentWeight) }}</template></el-table-column>
        <el-table-column label="偏离（百分点）" width="136"><template #default="{ row }">{{ formatDecimal(Number(row.weightDeviation)*100) }}</template></el-table-column>
        <el-table-column label="方向"><template #default="{ row }">{{ directionText(row.adjustmentDirection) }}</template></el-table-column>
        <el-table-column label="金额" align="right"><template #default="{ row }">{{ money(row.adjustmentAmount) }}</template></el-table-column>
        <el-table-column label="预计卖出（份）" width="145" align="right"><template #default="{row}">{{row.adjustmentDirection==='SELL'?formatMoney(row.estimatedShare):'—'}}</template></el-table-column>
        <el-table-column label="原因" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">{{ reasonText(row.adjustmentReason) }}</template>
        </el-table-column>
      </el-table>
    </section>

    <section class="panel">
      <div class="section-title">交易与交割追溯</div>
      <el-table :data="detail?.orders || []" border>
        <el-table-column label="交易单号" min-width="240"><template #default="{row}"><el-button link type="primary" @click="openOrder(row.orderId)">{{row.orderNo}}</el-button></template></el-table-column>
        <el-table-column label="类型" min-width="330"><template #default>账户调仓</template></el-table-column>
        <el-table-column label="状态" min-width="150"><template #default="{ row }">{{ tradeStatusText(row.status) }}</template></el-table-column>
      </el-table>
      <el-table :data="detail?.settlements || []" border class="sub-table">
        <el-table-column prop="deliveryNo" label="交割单号" min-width="240" />
        <el-table-column prop="fundName" label="基金" min-width="180" />
        <el-table-column label="确认金额" min-width="150" align="right"><template #default="{ row }">{{ money(row.confirmedAmount) }}</template></el-table-column>
        <el-table-column label="交割结果" min-width="150"><template #default="{ row }">{{ settlementText(row.result) }}</template></el-table-column>
      </el-table>
    </section>

    <div class="actions">
      <el-button v-if="detail" @click="$router.push(`/operation/account-rebalance/create?accountId=${detail.accountId}`)">重新制定方案</el-button>
      <el-button v-if="canReview" :disabled="!canConfirm" type="primary" :loading="operating === 'confirm'" @click="confirm">确认调仓</el-button>
      <el-button v-if="canGenerate" type="primary" :loading="operating === 'generate'" @click="generate">{{ detail?.tradeOrderId ? '核对原单' : '生成交易单' }}</el-button>
    </div>
    </template>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { computed, ref } from 'vue'
import { useRecordDetail } from '../rebalance/useRecordDetail'
import { planLabels, tradeStatusText } from './planProgress'
import { useRoute, useRouter } from 'vue-router'
import { formatDecimal, formatYuan, formatMoney, rebalanceTaskStatusText, rebalanceTaskStatusType } from '@/utils/format'
import { ElMessage, ElMessageBox } from 'element-plus'
import { previewAccountRebalance, confirmAccountRebalance, generateAccountRebalanceOrders, getAccountRebalanceDetail } from '@/api/accountRebalance'

const route = useRoute()
const router = useRouter()
const operating = ref('')
const { record, loading, refresh: loadDetail, capture } = useRecordDetail(async id => {
  const { data: plan } = await getAccountRebalanceDetail(id)
  const stopped = ['REJECTED', 'CANCELLED'].includes(plan.approvalStatus) || plan.status === 'CANCELLED'
  const preview = !plan.tradeOrderId && plan.approvalTaskId && !stopped ? (await previewAccountRebalance(id)).data : undefined
  return { plan, preview }
})
const detail = computed(() => record.value?.plan)
const preview = computed(() => record.value?.preview)
const currentStatus = computed(() => String(detail.value?.status || '').toUpperCase())
const reviewStopped = computed(() => !detail.value?.tradeOrderId && ['REJECTED', 'CANCELLED'].includes(detail.value?.approvalStatus))
const canReview = computed(() => !reviewStopped.value && !detail.value?.tradeOrderId && ['DRAFT', 'ANALYZED', 'VALIDATED'].includes(currentStatus.value))
const pendingApproval = computed(() => canReview.value && ['PENDING_APPROVAL', 'SUBMITTED', 'UNDER_REVIEW'].includes(detail.value?.approvalStatus))
const canConfirm = computed(() => canReview.value && detail.value?.approvalStatus === 'APPROVED' && preview.value?.validation.status === 'PASS')
const canGenerate = computed(() => !!detail.value?.tradeOrderId || (currentStatus.value === 'CONFIRMED' && detail.value?.approvalStatus === 'APPROVED'))

function openOrder(orderId: number) {
  router.push({ path: `/operation/trades/${orderId}`, query: { back: route.fullPath } })
}

function settlementText(value?: string) {
  return { SUCCESS: '成功', FAILED: '失败', PENDING: '待确认', PARTIAL_SUCCESS: '部分成功' }[String(value || '')] || '-'
}

function directionText(value?: string) {
  return { BUY: '买入', SELL: '卖出', HOLD: '保持' }[String(value || '')] || '-'
}

function reasonText(value?: string | null) {
  const source = String(value || '').trim()
  if (!source) return '账户持仓与目标权重存在偏离'
  if (source.toUpperCase().includes('ACCOUNT HOLDING DEVIATION GENERATED REBALANCE SUGGESTION')) {
    return '账户持仓与目标组合存在偏离，系统已根据目标权重生成调仓建议。'
  }
  return source
}

function money(value?: number | string | null) {
  if (value === null || value === undefined || value === '') return '-'
  return formatYuan(value)
}

function percent(value?: number | string | null) {
  if (value === null || value === undefined || value === '') return '-'
  return `${formatDecimal(Number(value) * 100)}%`
}

async function confirm() {
  if (!canConfirm.value || operating.value) return
  const action = capture()
  operating.value = 'confirm'
  try {
    const input=await ElMessageBox.prompt('请输入确认意见',`确认 ${detail.value.accountNo} 的单户调仓`,{inputPattern:/\S/,inputErrorMessage:'请填写确认意见',autofocus:false}).catch(()=>null)
    if (!input || !action.current()) return
    await confirmAccountRebalance(action.key, input.value)
    if (!action.current()) return
    ElMessage.success('账户调仓已确认')
    await loadDetail()
  } finally {
    operating.value = ''
  }
}

async function generate() {
  if (!canGenerate.value || operating.value) return
  const action = capture()
  operating.value = 'generate'
  try {
    const result = await generateAccountRebalanceOrders(action.key)
    if (!action.current()) return
    ElMessage.success(`关联交易单：${result.data[0].orderNo}`)
    await loadDetail()
  } finally {
    operating.value = ''
  }
}
</script>

<style scoped>
.operation-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.panel {
  background: #fff;
  border: 1px solid #e6edf5;
  border-radius: 10px;
  padding: 16px;
}

.section-title {
  font-size: 16px;
  font-weight: 700;
  margin-bottom: 12px;
}

.sub-table {
  margin-top: 12px;
}

.order-entry {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  padding: 16px 16px;
  background: #fff;
  border: 1px solid #e6edf5;
  border-radius: 8px;
  line-height: 22px;
}

.actions {
  flex-wrap: wrap;
  display: flex;
  gap: 8px;
  justify-content: flex-end;
}
</style>
