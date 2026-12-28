<template>
  <div class="operation-page" v-loading="loading">
    <div class="operation-card-header detail-head">
      <div>
        <div class="page-back-heading"><PageBack @click="goBack" /><div class="operation-card-title">交割单详情</div></div>
        <div class="operation-card-subtitle">{{ detail?.deliveryNo || '-' }}</div>
      </div>
      <div class="detail-actions">
        <el-button v-if="detail?.result === 'PENDING' && detail.orderStatus === 'SUBMITTED'" type="primary" @click="editor?.open(detail)">登记交割结果</el-button>
        <el-button v-if="detail?.errorId" type="primary" plain @click="router.push(`/operation/trade-errors/${detail.errorId}`)">查看差错</el-button>
      </div>
    </div>

    <el-card class="operation-card" shadow="never">
      <div class="operation-detail-grid">
        <div class="operation-detail-item"><span>交割单号</span><strong>{{ detail?.deliveryNo || '-' }}</strong></div>
        <div class="operation-detail-item"><span>来源交易单</span><strong>{{ detail?.orderNo || detail?.orderId || '-' }}</strong></div>
        <div class="operation-detail-item"><span>来源调仓任务</span><strong>{{ detail?.taskId || '-' }}</strong></div>
        <div class="operation-detail-item"><span>组合产品</span><strong>{{ cleanText(detail?.productName) || '-' }}</strong></div>
        <div class="operation-detail-item"><span>基金</span><strong>{{ cleanText(detail?.fundName) || detail?.fundCode || '-' }}</strong></div>
        <div class="operation-detail-item"><span>账户</span><strong>{{ detail?.accountNo || '-' }}</strong></div>
        <div class="operation-detail-item"><span>交易方向</span><strong>{{ rebalanceDirectionText(detail?.direction) }}</strong></div>
        <div class="operation-detail-item"><span>财富账户</span><strong>{{ detail?.accountNo }}</strong></div>
        <div class="operation-detail-item"><span>交易单状态</span><strong>{{ statusText(detail?.orderStatus) }}</strong></div>
        <div class="operation-detail-item"><span>申请金额（元）</span><strong>{{ formatMoney(detail?.applyAmount) }}</strong></div>
        <div class="operation-detail-item"><span>申请份额（份）</span><strong>{{ formatMoney(detail?.applyShare) }}</strong></div>
        <div class="operation-detail-item"><span>确认金额（元）</span><strong>{{ formatMoney(detail?.confirmedAmount) }}</strong></div>
        <div class="operation-detail-item"><span>确认份额（份）</span><strong>{{ formatMoney(detail?.confirmedShare) }}</strong></div>
        <div class="operation-detail-item"><span>交易日</span><strong>{{ detail?.tradeDate || '—' }}</strong></div>
        <div class="operation-detail-item"><span>参考净值（元）</span><strong>{{ detail?.referenceNav == null ? '—' : formatMoney(detail.referenceNav) }}</strong></div>
        <div class="operation-detail-item"><span>成交净值（元）</span><strong>{{ formatMoney(detail?.executionNav ?? (detail?.confirmedShare && detail.confirmedAmount != null ? detail.confirmedAmount / detail.confirmedShare : null)) }}</strong></div>
        <div class="operation-detail-item"><span>最新净值（元）</span><strong>{{ detail?.latestNav == null ? '—' : formatMoney(detail.latestNav) }}</strong></div>
        <el-alert v-if="detail?.executionNav && detail.publishedNav !== detail.executionNav" title="公布净值与原交割凭证不一致，请复核。原账已保留。" type="warning" :closable="false" />
        <div class="operation-detail-item"><span>交割费用（元）</span><strong>{{ detail?.result === 'PENDING' ? '待确认' : formatMoney(detail?.feeAmount) }}</strong></div>
        <div class="operation-detail-item"><span>状态</span><strong>{{ statusText(detail?.result) }}</strong></div>
        <div class="operation-detail-item"><span>失败原因</span><strong>{{ failureReasonText(detail?.errorReason, '—') }}</strong></div>
        <div class="operation-detail-item"><span>确认时间</span><strong>{{ formatDateTimeMinute(detail?.confirmedAt) }}</strong></div>
      </div>
    </el-card>

    <SettlementReportDialog ref="editor" @saved="loadDetail" />
    <el-card v-if="detail" class="operation-card posting" shadow="never">
      <template #header><div class="operation-card-title">持仓变动与入账核对</div></template>
      <div v-if="detail.errorId" class="exception">差错单 {{ detail.errorNo }} · 未成交 {{ formatMoney(detail.failedAmount) }} 元 · {{ failureReasonText(detail.errorReason) }}</div>
      <p v-if="detail.changeQuantity != null" class="equation">
        变更前 {{ formatMoney(detail.beforeQuantity) }} 份
        {{ detail.changeQuantity >= 0 ? '+' : '−' }} {{ formatMoney(Math.abs(detail.changeQuantity)) }} 份
        = 变更后 {{ formatMoney(detail.afterQuantity) }} 份
      </p>
      <p v-else>{{ detail.result === 'PENDING' ? '尚未交割，未计入成交。' : '未查到本笔持仓变更。' }}</p>
      <p v-if="detail.flowNo">成交流水 {{ detail.flowNo }} · 可用资金变动 {{ formatMoney(detail.cashChange) }} 元</p>
      <el-table :data="balances" size="small">
        <el-table-column prop="label" label="核对口径" min-width="200"/>
        <el-table-column v-for="column in balanceColumns" :key="column.key" :label="column.label" min-width="150" align="right">
          <template #default="{row}">{{ formatMoney(row[column.key]) }}</template>
        </el-table-column>
      </el-table>
      <div v-if="!detail.snapshotDate" class="snapshot-note" role="status">暂无交割日快照</div>
    </el-card>

    <el-card class="operation-card" shadow="never">
      <template #header>
        <div class="operation-card-header">
          <div class="operation-card-title">追溯链路</div>
          <SourceTag source="/api/settlements/{id}/trace" />
        </div>
      </template>
      <el-timeline>
        <el-timeline-item timestamp="调仓任务" placement="top">{{ traceTaskText }}</el-timeline-item>
        <el-timeline-item timestamp="交易单" placement="top">{{ traceOrderText }}</el-timeline-item>
        <el-timeline-item timestamp="交割确认" placement="top">{{ statusText(detail?.result) }}</el-timeline-item>
      </el-timeline>
      <div class="detail-actions">
        <el-button plain @click="router.push({path: '/operation/reconciliation', query: {deliveryId: settlementId}})">追踪凭证</el-button>
        <el-button type="primary" plain :disabled="!detail?.orderId" @click="goTradeOrder">查看交易单</el-button>
        <el-button plain :disabled="!detail?.taskId" @click="router.push(`/operation/rebalance/${detail?.taskId}`)">查看调仓任务</el-button>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import SettlementReportDialog from './SettlementReportDialog.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import { getOperationSettlementDetail, getOperationSettlementTrace } from '@/api/operationTrade'
import { failureReasonText, cleanText, formatDateTimeMinute, formatMoney, rebalanceDirectionText, statusText } from '@/utils/format'
import type { DeliveryOrder } from '@/types/trade'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const detail = ref<DeliveryOrder | null>(null)
const trace = ref<Record<string, any> | null>(null)
const settlementId = computed(() => Number(route.params.id))
const traceOrderText = computed(() => {
  const order = trace.value?.order as { orderNo?: string; status?: string } | undefined
  return order ? `${order.orderNo || ''} ${statusText(order.status)}`.trim() : '-'
})
const traceTaskText = computed(() => {
  const task = trace.value?.rebalanceTask as { taskNo?: string; status?: string } | undefined
  return task ? `${task.taskNo || ''} ${statusText(task.status)}`.trim() : '-'
})

async function loadDetail() {
  loading.value = true
  try {
    const [detailRes, traceRes] = await Promise.all([
      getOperationSettlementDetail(settlementId.value),
      getOperationSettlementTrace(settlementId.value).catch(() => null),
    ])
    detail.value = detailRes.data
    trace.value = traceRes?.data || null
  } finally {
    loading.value = false
  }
}

const editor = ref<InstanceType<typeof SettlementReportDialog>>()
const balanceColumns = [{key:'cash', label:'可用资金（元）'}, {key:'frozen', label:'冻结本金（元）'}, {key:'total', label:'总资产（元）'}]
const balances = computed(() => {
  const d = detail.value
  if (!d) return []
  const current = { label: '当前账户', cash: d.availableCash, frozen: d.frozenAmount, total: d.totalAsset }
  if (!d.snapshotDate) return [current]
  return [current, { label: `交割日快照 · ${d.snapshotDate}`, cash: d.snapshotCash, frozen: d.snapshotFrozen, total: d.snapshotTotal }]
})
function goBack() {
  const back = String(route.query.back || '')
  router.push(/^\/operation\/(settlements|reconciliation|(?:trades|trade-errors)\/\d+)(?:\?|$)/.test(back) ? back : '/operation/settlements')
}

function goTradeOrder() {
  if (!detail.value?.orderId) return
  router.push({
    path: `/operation/trades/${detail.value.orderId}`,
    query: { back: route.fullPath },
  })
}

onMounted(loadDetail)
</script>

<style scoped>
.posting { font-variant-numeric: tabular-nums; color: #43546e }
.snapshot-note { padding: 16px 0 2px; color: #63758c; font-size: 14px; text-align: center; }
.equation { font-weight: 600; color:#1c304c }
.exception { padding:12px; background:#fff7e8; color:#854608; border-radius:8px; overflow-wrap:anywhere }
.operation-detail-item strong { overflow-wrap:anywhere }

.detail-head,
.detail-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}
.detail-actions { justify-content: flex-end; gap: 12px; }
.detail-actions .el-button + .el-button { margin-left: 0; }
</style>
