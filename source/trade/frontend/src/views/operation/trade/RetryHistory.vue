<template>
  <section class="retry-history" data-testid="retry-history">
    <dl v-if="showOrigin" class="ledger-grid origin" :class="{ standalone: record && !summary }" aria-label="差错来源">
      <div><dt>差错单号</dt><dd>
        <button v-if="errorId" type="button" @click="go('trade-errors', errorId)">{{ errorNo }}</button>
        <template v-else>{{ errorNo }}</template>
      </dd></div>
      <template v-if="record">
        <div><dt>差错类型</dt><dd>{{ issueErrorTypeText(record.errorType) }}</dd></div>
        <div><dt>失败金额（元）</dt><dd>{{ quantity(record.failedAmount ?? summary?.failedAmount) }}</dd></div>
        <div><dt>处理状态</dt><dd>{{ errorHandleStatusText(record.handleStatus) }}</dd></div>
      </template>
      <template v-if="summary">
        <div><dt>原交易单号</dt><dd>
          <button v-if="summary.orderId" type="button" @click="go('trades', summary.orderId)">{{ summary.orderNo }}</button>
          <template v-else>{{ summary.orderNo || '—' }}</template>
        </dd></div>
        <div><dt>原交割单号</dt><dd>
          <button v-if="summary.deliveryId" type="button" @click="go('settlements', summary.deliveryId)">{{ summary.deliveryNo }}</button>
          <template v-else>{{ summary.deliveryNo || '—' }}</template>
        </dd></div>
        <div><dt>原交割结果</dt><dd :class="{ failed: summary.originalResult === 'FAILED' }">{{ settlementStates[summary.originalResult] || '—' }}</dd></div>
      </template>
      <div v-if="record"><dt>创建时间</dt><dd>{{ formatDateTimeMinute(record.createTime) }}</dd></div>
    </dl>
    <el-alert v-if="summary?.blockedReason" :title="summary.blockedReason" type="warning" :closable="false" />
    <template v-else-if="summary">
      <dl class="ledger-grid totals" aria-label="成交金额">
        <div><dt>原明细申请（元）</dt><dd>{{ quantity(summary.originalAmount) }}</dd></div>
        <div><dt>首次成交（元）</dt><dd>{{ quantity(summary.firstAmount) }}</dd></div>
        <div><dt>补单成交（元）</dt><dd>{{ quantity(summary.filledAmount) }}</dd></div>
        <div><dt>有效成交合计（元）</dt><dd>{{ quantity(summary.totalConfirmed) }}</dd></div>
      </dl>
      <div v-for="row in summary.attempts" :key="row.orderId" class="attempt">
        <dl class="ledger-grid" aria-label="补单交易与交割">
          <div><dt>补单交易单号</dt><dd><button type="button" @click="go('trades', row.orderId)">{{ row.orderNo }}</button></dd></div>
          <div><dt>补单状态</dt><dd>{{ stateName(row.status) }}</dd></div>
          <div><dt>二次交割单号</dt><dd>
            <button v-if="row.deliveryId" type="button" @click="go('settlements', row.deliveryId)">{{ row.deliveryNo }}</button>
            <template v-else>{{ row.deliveryNo || '尚未生成' }}</template>
          </dd></div>
          <div><dt>交割状态</dt><dd>{{ row.result ? settlementStates[row.result] || '—' : '—' }}</dd></div>
          <div><dt>基金</dt><dd>{{ row.fundName }} <span>{{ row.fundCode }}</span></dd></div>
          <div><dt>申请金额（元）</dt><dd>{{ quantity(row.applyAmount) }}</dd></div>
          <div><dt>确认金额（元）</dt><dd>{{ quantity(row.confirmedAmount) }}</dd></div>
          <div><dt>确认份额（份）</dt><dd>{{ quantity(row.confirmedShare) }}</dd></div>
          <div v-if="row.errorReason" class="reason"><dt>异常原因</dt><dd class="failed">{{ failureReasonText(row.errorReason) }}</dd></div>
        </dl>
      </div>
      <p v-if="!showOrigin && !summary.attempts.length && !unverifiedOrders?.length">暂无补单</p>
    </template>
    <dl v-for="order in unverifiedOrders" :key="order.id ?? order.orderNo" class="ledger-grid unverified" aria-label="待核对补单">
      <div><dt>补单交易单号</dt><dd>
        <button v-if="order.id" type="button" @click="go('trades', order.id)">{{ order.orderNo || order.id }}</button>
        <template v-else>{{ order.orderNo || '—' }}</template>
      </dd></div>
      <div><dt>补单状态</dt><dd>{{ order.status ? stateName(order.status) : '—' }}</dd></div>
      <div><dt>关联状态</dt><dd>待核对，未计入有效成交</dd></div>
    </dl>
  </section>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { failureReasonText, formatDateTimeMinute } from '@/utils/format'
import type { TraceErrorRecord, TraceTradeOrder } from '@/types/reconciliation'
import { errorHandleStatusText, issueErrorTypeText, quantity, type RetrySummary } from './retry'
import { stateName, settlementStates } from './orderReview'

const props = defineProps<{
  summary?: RetrySummary
  record?: TraceErrorRecord
  showOrigin?: boolean
  unverifiedOrders?: TraceTradeOrder[]
}>()
const router = useRouter()
const route = useRoute()
const errorId = computed(() => props.summary?.errorId || props.record?.id)
const errorNo = computed(() => props.summary?.errorNo || props.record?.errorNo || '—')
function go(section: string, id: number) {
  router.push({ path: `/operation/${section}/${id}`, query: { back: route.fullPath } })
}
</script>

<style scoped>
.retry-history {
  container-type: inline-size;
  display: grid;
  gap: 12px;
  min-width: 0;
  color: var(--zh-text);
  font: 400 14px/22px var(--zh-font);
  font-variant-numeric: tabular-nums;
}
.retry-history + .retry-history { border-top: 1px solid var(--zh-line); padding-top: 20px; margin-top: 20px; }
.ledger-grid {
  margin: 0;
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  border-radius: 8px;
  border: 1px solid var(--zh-line);
  background: var(--zh-line);
  overflow: hidden;
  gap: 1px;
}
.standalone { grid-template-columns: 1.2fr 1fr 1fr 1fr 1.2fr; }
.unverified { grid-template-columns: 1fr 1fr 1.5fr; }
.ledger-grid > div { min-width: 0; background: white; }
.ledger-grid dt { padding: 8px 12px; color: var(--zh-muted); background: #f5f8fc; font-weight: 500; }
.ledger-grid dd { margin: 0; padding: 8px 12px; overflow-wrap: anywhere; }
.ledger-grid button { padding: 0; border: 0; background: none; font: inherit; color: var(--zh-primary); cursor: pointer; text-align: left; }
.ledger-grid button:hover { text-decoration: underline; }
.ledger-grid span, .retry-history p { color: var(--zh-muted); }
.retry-history p { margin: 0; }
.failed { color: var(--zh-danger); }
.reason { grid-column: 1 / -1; }
.totals { background: #f5f8fc; border-color: transparent; }
.totals > div { background: none; }
.totals dd { padding-top: 0; font-weight: 600; }
.totals > div:last-child dd { color: var(--zh-primary); }
@container (max-width: 790px) {
  .standalone { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .standalone > div:last-child { grid-column: 1 / -1; }
}
@container (max-width: 710px) {
  .ledger-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .unverified > div:last-child { grid-column: 1 / -1; }
}
@container (max-width: 360px) { .ledger-grid { grid-template-columns: 1fr; } }
</style>
