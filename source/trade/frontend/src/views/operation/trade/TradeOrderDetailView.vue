<template>
  <div class="operation-page" v-loading="loading">
    <div class="operation-card-header detail-head">
      <div>
        <div class="page-back-heading"><PageBack @click="goBack" /><div class="operation-card-title">交易单详情</div></div>
        <div class="operation-card-subtitle">{{ detail?.orderNo || '-' }}</div>
      </div>
      <div class="detail-actions">
        <el-button v-if="detail?.orderId && ['REDEEM','REBALANCE','ACCOUNT_REBALANCE','ERROR_RETRY'].includes(detail.orderType || '')" @click="router.push({path:'/operation/funding',query:{keyword:detail.orderNo}})">资金与预检</el-button>
        <el-button v-if="detail?.orderId" @click="router.push({path: '/operation/reconciliation', query: {tradeId: detail.orderId}})">追踪凭证</el-button>
        <el-button type="primary" :disabled="!canSubmit || operating || !detail?.items?.length" @click="submitOrder">下单</el-button>
        <el-button v-if="canCancelSingle" :disabled="operating" @click="cancelSingle">取消原单</el-button>
        <el-button type="danger" :disabled="!canSubmit || operating" @click="rejectOrder">驳回</el-button>
      </div>
    </div>

    <el-empty v-if="!loading && !detail" description="未能读取交易单，请核对编号后重试。">
      <el-button @click="loadDetail">重新加载</el-button>
    </el-empty>
    <template v-if="detail">
    <el-card class="operation-card" shadow="never">
      <div class="operation-detail-grid">
        <div class="operation-detail-item"><span>交易单号</span><strong>{{ detail?.orderNo || '-' }}</strong></div>
        <template v-if="detail.schedule">
          <div class="operation-detail-item"><span>交易日</span><strong>{{ detail.schedule.tradeDate }}</strong></div>
          <div v-if="detail.schedule.actualConfirmDate" class="operation-detail-item"><span>实际份额确认日</span><strong>{{ detail.schedule.actualConfirmDate }}</strong></div>
          <div class="operation-detail-item"><span>预计确认日</span><strong>{{ detail.schedule.confirmDate || '待补充日历' }}</strong></div>
          <div class="operation-detail-item"><span>受理规则</span><strong>{{ detail.schedule.reason }}</strong>
            <el-button type="primary" link @click="router.push({ path: '/operation/trade-channel', query: {keyword: detail?.orderNo}})">查看通道</el-button>
          </div>
        </template>
        <div class="operation-detail-item"><span>交易类型</span><strong>{{ typeName(detail?.orderType) }}</strong></div>
        <div class="operation-detail-item"><span>状态</span><strong>{{ stateName(detail?.status) }}</strong></div>
        <div class="operation-detail-item"><span>账户名称</span><strong>{{ accountName }}</strong></div>
        <div class="operation-detail-item"><span>账户编号</span><strong>{{ detail?.accountNo || '-' }}</strong></div>
        <div class="operation-detail-item">
          <span>来源调仓任务</span>
          <router-link v-if="detail?.taskId" class="source-link" :to="`/operation/rebalance/${detail.taskId}`">
            查看 {{ detail.taskNo || '任务 #' + detail.taskId }} <el-icon aria-hidden="true"><ArrowRight /></el-icon>
          </router-link>
          <strong v-else>—</strong>
        </div>
        <div v-if="detail?.accountRebalanceId" class="operation-detail-item">
          <span>单户方案</span>
          <router-link class="source-link" :to="`/operation/account-rebalance/${detail.accountRebalanceId}`">
            查看 {{ detail.rebalanceNo || '单户方案' }} <el-icon aria-hidden="true"><ArrowRight /></el-icon>
          </router-link>
        </div>
        <div class="operation-detail-item"><span>组合产品</span><strong>{{ cleanText(detail?.productName) || detail?.productId || '-' }}</strong></div>
      </div>
    </el-card>

    <el-alert v-if="detail?.rejectReason" type="error" :closable="false" :title="`驳回原因：${detail.rejectReason}`" />
    <el-alert v-if="detail.status === 'REJECTED' && detail.orderType === 'ERROR_RETRY'" type="warning" :closable="false">
      本张补单已驳回，未生成交割，不能再次下单。请核对差错当前的补单编号和状态。
      <el-button v-if="detail.errorRecordId" link type="primary" @click="router.push(`/operation/trade-errors/${detail.errorRecordId}`)">查看差错</el-button>
    </el-alert>
    <el-alert v-if="detail?.status === 'CREATED' && !detail?.items?.length" type="warning" :closable="false" title="交易单没有明细，不能下单。" />
    <el-alert v-if="detail?.status === 'SUBMITTED'" type="info" :closable="false" title="已下单，等待交割确认。" />
    <el-card v-if="detail?.errorLinks?.length" class="operation-card" shadow="never">
      <template #header><div class="operation-card-title">差错与补单</div></template>
      <div class="trace-line" v-for="link in detail.errorLinks" :key="`${link.errorId}-${link.retryOrderId}`">
        <router-link class="source-link" :to="`/operation/trade-errors/${link.errorId}`">差错 {{ link.errorNo }}</router-link>
        <span>{{ errorStage(link.handleStatus) }}</span>
        <router-link class="source-link" :to="`/operation/trades/${link.originalOrderId}`">原单 {{ link.originalOrderNo }}</router-link>
        <router-link v-if="link.retryOrderId" class="source-link" :to="`/operation/trades/${link.retryOrderId}`">补单 {{ link.retryOrderNo }}</router-link>
        <span v-else>尚未生成补单</span>
      </div>
    </el-card>

    <el-card class="operation-card" shadow="never">
      <template #header>
        <div class="operation-card-header">
          <div class="operation-card-title">交易明细</div>
        </div>
      </template>
      <el-table :data="detail?.items || []" stripe>
        <el-table-column label="明细号" prop="orderItemId" width="96" />
        <el-table-column label="基金代码" prop="fundCode" width="120" />
        <el-table-column label="基金名称" min-width="180">
          <template #default="{ row }">{{ cleanText(row.fundName) || '-' }}</template>
        </el-table-column>
        <el-table-column label="方向" width="100">
          <template #default="{ row }">{{ rebalanceDirectionText(row.direction) }}</template>
        </el-table-column>
        <el-table-column label="金额（元）" width="140" align="right">
          <template #default="{ row }">{{ formatMoney(row.amount) }}</template>
        </el-table-column>
        <el-table-column label="份额（份）" width="140" align="right">
          <template #default="{ row }">{{ row.shareAmount == null ? '—' : formatMoney(row.shareAmount) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="120">
          <template #default="{ row }">{{ stateName(row.status) }}</template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card class="operation-card" shadow="never">
      <template #header>
        <div class="operation-card-header">
          <div class="operation-card-title">关联交割单</div>
          <el-button link type="primary" @click="router.push(`/operation/settlements?orderId=${detail?.orderId || ''}`)">查看交割列表</el-button>
        </div>
      </template>
      <el-table :data="detail?.deliveries || []" stripe>
        <el-table-column label="明细号" prop="orderItemId" width="96" />
        <el-table-column label="交割单号" prop="deliveryNo" min-width="184" />
        <el-table-column label="基金" min-width="180">
          <template #default="{ row }">{{ cleanText(row.fundName) || '-' }}</template>
        </el-table-column>
        <el-table-column label="方向" width="100">
          <template #default="{ row }">{{ rebalanceDirectionText(row.direction) }}</template>
        </el-table-column>
        <el-table-column label="确认金额" width="140">
          <template #default="{ row }">{{ row.result === 'PENDING' ? '—' : formatMoney(row.confirmedAmount) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="120">
          <template #default="{ row }">{{ settlementStates[row.result] || statusText(row.result) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100">
          <template #default="{ row }"><el-button link type="primary" @click="router.push({path:`/operation/settlements/${row.deliveryId}`,query:{back:route.fullPath}})">详情</el-button></template>
        </el-table-column>
      </el-table>
    </el-card>
    <el-card class="operation-card" shadow="never">
      <template #header>
        <div class="operation-card-header">
          <div class="operation-card-title">交易费用</div>
          <SourceTag source="/api/trade-orders/{id}.fees" />
        </div>
      </template>
      <div v-if="fees" class="fee-summary" data-testid="subscription-fees">
        <strong>{{ detail.orderType === 'ERROR_RETRY' ? '补单' : '原单' }}申购费</strong>
        <el-tag :type="fees.net == null ? 'warning' : 'info'">{{ fees.status }}</el-tag>
        <span>已扣收 {{ formatMoney(fees.charged) }} 元</span>
        <span v-if="fees.refunded">已退还 {{ formatMoney(fees.refunded) }} 元</span>
        <strong v-if="fees.net != null">本单净收 {{ formatMoney(fees.net) }} 元</strong>
        <router-link v-if="detail.wealthAccountId" :to="`/operation/wealth-accounts/${detail.wealthAccountId}`">查看账户申购资金与退费</router-link>
      </div>
      <el-table :data="detail?.fees || []" stripe>
        <el-table-column label="费用类型" min-width="140">
          <template #default="{ row }">{{ feeTypeText(row.feeType) }}</template>
        </el-table-column>
        <el-table-column label="计费基数" width="130" align="right">
          <template #default="{ row }">{{ formatMoney(row.calculationBase) }}</template>
        </el-table-column>
        <el-table-column label="费率" width="100" align="right">
          <template #default="{ row }">{{ feeRateText(row.feeRate) }}</template>
        </el-table-column>
        <el-table-column label="费用金额" width="130" align="right">
          <template #default="{ row }">{{ formatMoney(row.feeAmount) }}</template>
        </el-table-column>
        <el-table-column label="凭证状态" width="120">
          <template #default="{ row }"><StatusTag :value="row.status" /></template>
        </el-table-column>
        <el-table-column label="说明" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">{{ toChineseBusinessText(row.feeDescription || row.remark, '-') }}</template>
        </el-table-column>
      </el-table>
    </el-card>

    </template>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { computed, ref } from 'vue'
import { subscriptionFees } from './purchaseFees'
import { useRecordDetail } from '../rebalance/useRecordDetail'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowRight } from '@element-plus/icons-vue'
import { stateName, typeName, reviewable, settlementStates } from './orderReview'
import { confirmInstruction, rejectionReason } from './orderDialogs'
import SourceTag from '@/components/common/SourceTag.vue'
import StatusTag from '@/components/common/StatusTag.vue'
import { cancelOperationTradeOrder, getOperationTradeOrderDetail, rejectOperationTradeOrder, submitOperationTradeOrder } from '@/api/operationTrade'
import { formatDecimal, cleanText, feeTypeText, formatMoney, rebalanceDirectionText, statusText, toChineseBusinessText, toNumber } from '@/utils/format'

const route = useRoute()
const router = useRouter()
const operating = ref(false)
const { record: detail, loading, refresh: loadDetail, capture } = useRecordDetail(async id => (await getOperationTradeOrderDetail(id)).data)
const fees = computed(() => subscriptionFees(detail.value?.fees))
function errorStage(value: string) {
  const labels: Record<string,string> = {OPEN:'待处理', RETRY_ORDER_CREATED:'已生成补单', RESUBMITTED:'已重新下发', RESOLVED:'已解决'}
  return labels[value] || statusText(value)
}
const canCancelSingle = computed(() => detail.value?.status === 'CREATED' && detail.value.orderType === 'ACCOUNT_REBALANCE')
const canSubmit = computed(() => reviewable(detail.value))
const accountName = computed(() => {
  const displayName = cleanText(detail.value?.accountDisplayName)
  if (displayName) return displayName.replace(/（.*$/, '')
  const customerName = cleanText(detail.value?.customerName)
  if (customerName) return `${customerName}-财富账户`
  return detail.value?.accountNo || '-'
})
const backPath = computed(() => {
  const raw = Array.isArray(route.query.back) ? route.query.back[0] : route.query.back
  // Vue Router has already decoded this parameter. Keep the nested list query intact.
  const value = raw || ''
  return value.startsWith('/operation/') ? value : '/operation/trades'
})

function goBack() {
  router.push(backPath.value)
}

function feeRateText(value?: number | string | null) {
  if (value === null || value === undefined || value === '') return '-'
  const numeric = toNumber(value)
  const percent = Math.abs(numeric) <= 1 ? numeric * 100 : numeric
  return `${formatDecimal(percent)}%`
}

async function perform(action: ReturnType<typeof capture>, send: (id: number) => Promise<unknown>, message: string) {
  if (!action.current() || operating.value || !canSubmit.value) return
  operating.value = true
  try {
    await send(action.key)
    if (action.current()) ElMessage.success(message)
  } finally {
    try {
      if (action.current()) await loadDetail()
    } finally {
      operating.value = false
    }
  }
}

async function submitOrder() {
  if (!detail.value) return
  const action = capture()
  if (await confirmInstruction(detail.value)) await perform(action, submitOperationTradeOrder, '交易单已提交')
}

async function rejectOrder() {
  if (!detail.value) return
  const action = capture()
  const reason = await rejectionReason(detail.value)
  if (reason) await perform(action, id => rejectOperationTradeOrder(id, reason), '交易单已驳回')
}

async function cancelSingle() {
  if (!canCancelSingle.value) return
  const action = capture()
  const message = `确认取消 ${detail.value?.accountNo} 的交易单 ${detail.value?.orderNo}？取消后不能从原方案重发。`
  if (await ElMessageBox.confirm(message, '取消原单', { autofocus: false }).catch(() => false)) {
    await perform(action, cancelOperationTradeOrder, '原交易单已取消')
  }
}
</script>

<style scoped>
.fee-summary { display: flex; gap: 8px 20px; flex-wrap: wrap; align-items: center; margin-bottom: 12px; padding: 12px 16px; background: var(--zh-page); border-radius: 8px; color: var(--zh-text); font-size: 14px; line-height: 22px; font-variant-numeric: tabular-nums; }
.fee-summary p { margin: 0; color: var(--zh-muted); }
.fee-summary a, .fee-summary a:visited { color: var(--zh-primary); }
.trace-line { display: flex; flex-wrap: wrap; gap: 8px 16px; align-items: center; padding: 4px 0; font-size: 14px; line-height: 20px; }
.trace-line > .source-link { margin: 0; }
.trace-line > span { display: inline-flex; align-items: center; min-height: 34px; }
.operation-page > * { min-width:0; overflow-wrap:anywhere; }
.detail-head,
.detail-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 12px;
}

.source-link,
.source-link:visited {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin-top: 8px;
  padding: 8px 8px;
  border: 1px solid #acc9fb;
  border-radius: 6px;
  background: #f0f6ff;
  color: #164fc5;
  font-size: 14px;
  font-weight: 600;
  line-height: 20px;
  text-decoration: none;
}
.source-link:hover {
  background: #e0edff;
  border-color: #5931b5;
}
.source-link:focus-visible {
  outline: 2px solid #5931b5;
  outline-offset: 2px;
}
@media (min-width: 761px) and (max-width: 1240px) {
  .operation-detail-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
</style>
