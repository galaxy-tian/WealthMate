<template>
  <el-dialog v-model="visible" width="min(840px, 94vw)" :title="review ? '复核整单交割' : '登记交割结果'"
    destroy-on-close append-to-body :before-close="dismiss" :close-on-click-modal="false" class="settlement-dialog">
    <div class="report-content">
      <dl class="report-grid scope">
        <div><dt>交易单号</dt><dd>{{ first?.orderNo || '—' }}</dd></div>
        <div><dt>财富账号</dt><dd>{{ first?.accountNo || '—' }}</dd></div>
        <div><dt>组合产品</dt><dd>{{ first?.productName || '—' }}</dd></div>
        <div><dt>基金明细</dt><dd>{{ rows.length }} 笔</dd></div>
      </dl>
      <div v-if="dated && rows.some(row => row.result && row.result !== 'FAILED')" class="confirm-date">
        <label for="actual-confirm-date">实际份额确认日<span v-if="!review">（必填）</span></label>
        <span v-if="estimated && !review">预计 {{ estimated }}</span>
        <strong v-if="review">{{ actual }}</strong>
        <el-date-picker v-else id="actual-confirm-date" v-model="actual" type="date" value-format="YYYY-MM-DD" placeholder="按渠道凭证填写" @change="problem = ''" />
      </div>
      <div class="legs">
        <article v-for="(row, i) in rows" :key="row.source.deliveryId" class="leg">
          <header>
            <div class="fund-title">
              <strong>{{ i + 1 }}. {{ row.source.fundName }}</strong>
              <span>{{ row.source.fundCode }}</span>
              <el-tag size="small" effect="plain">{{ rebalanceDirectionText(row.source.direction) }}</el-tag>
            </div>
            <span>交割单号　{{ row.source.deliveryNo }}</span>
          </header>
          <dl class="report-grid facts">
            <div><dt>申请金额（元）</dt><dd>{{ formatMoney(row.source.applyAmount) }}</dd></div>
            <div><dt>申请份额（份）</dt><dd>{{ row.source.applyShare ? formatMoney(row.source.applyShare) : '未指定' }}</dd></div>
            <div><dt>交易日</dt><dd>{{ row.source.tradeDate || '—' }}</dd></div>
            <template v-if="row.source.tradeDate">
              <div><dt>参考净值</dt><dd>{{ formatMoney(row.source.referenceNav) }}</dd></div>
              <div><dt>成交净值</dt><dd>{{ row.source.publishedNav == null ? '未公布' : formatMoney(row.source.publishedNav) }}</dd></div>
              <div><dt>最新净值</dt><dd>{{ formatMoney(row.source.latestNav) }}</dd></div>
            </template>
          </dl>
          <div v-if="!review" class="inputs">
            <div><label>交割结果</label><el-select :model-value="row.result" :aria-label="`第${i+1}笔交割结果`" placeholder="请选择" @change="chooseResult(row, $event); problem = ''">
              <el-option label="成功" value="SUCCESS"/><el-option label="部分成功" value="PARTIAL_SUCCESS"/><el-option label="失败" value="FAILED"/>
            </el-select></div>
            <div><label>确认金额（元）</label><el-input v-model.trim="row.amount" :aria-label="`第${i+1}笔确认金额`" inputmode="decimal" :disabled="row.result !== 'PARTIAL_SUCCESS' || byShares(row.source)" @input="row.share = calculateUnits(row); problem = ''" /></div>
            <div><label>确认份额（份）</label><el-input v-model.trim="row.share" :aria-label="`第${i+1}笔确认份额`" inputmode="decimal" :disabled="row.source.tradeDate ? !byShares(row.source) || row.result !== 'PARTIAL_SUCCESS' : !row.result || row.result === 'FAILED' || (row.result === 'SUCCESS' && !!row.source.applyShare)" @input="if (byShares(row.source)) row.amount = calculateCash(row); problem = ''" /></div>
            <div v-if="row.result && row.result !== 'SUCCESS'" class="reason"><label>未成交原因（必填）</label><el-input v-model="row.reason" :aria-label="`第${i+1}笔未成交原因`" maxlength="500" placeholder="请填写实际原因" @input="problem = ''" /></div>
          </div>
          <dl v-else class="report-grid review">
            <div><dt>交割结果</dt><dd><StatusTag :value="row.result" /></dd></div>
            <div><dt>确认金额（元）</dt><dd>{{ formatMoney(row.amount) }}</dd></div>
            <div><dt>确认份额（份）</dt><dd>{{ formatMoney(row.share) }}</dd></div>
            <div v-if="row.reason" class="reason"><dt>未成交原因</dt><dd>{{ failureReasonText(row.reason) }}</dd></div>
          </dl>
        </article>
      </div>
    </div>
    <el-alert v-if="review" title="提交后整单一次入账，不可覆盖。请核对各笔交割结果。" type="warning" :closable="false" show-icon />
    <el-alert v-if="problem" :title="problem" type="error" :closable="false" show-icon />
    <template #footer>
      <div class="buttons">
        <el-button :disabled="submitting" @click="dismiss()">取消</el-button>
        <el-button v-if="!review" :disabled="dirty" @click="fillAll">填充全额成功</el-button>
        <el-button v-else :disabled="submitting" @click="edit">返回修改</el-button>
        <el-button v-if="!review" type="primary" @click="preview">复核交割</el-button>
        <el-button v-else type="primary" :loading="submitting" @click="submit">确认整单交割</el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { onBeforeRouteLeave } from 'vue-router'
import StatusTag from '@/components/common/StatusTag.vue'
import { confirmSettlement, getOperationTradeOrderDetail } from '@/api/operationTrade'
import { failureReasonText, formatMoney, rebalanceDirectionText } from '@/utils/format'
import { byShares, calculateCash, calculateUnits, chooseResult, drafts, reportFor, type SettlementDraft } from '@/utils/settlement'
import type { DeliveryOrder } from '@/types/trade'

const emit = defineEmits<{ saved: [] }>()
const rows = ref<SettlementDraft[]>([])
const first = computed(() => rows.value[0]?.source)
const visible = ref(false), review = ref(false), submitting = ref(false), opening = ref(false)
const problem = ref('')
const dirty = computed(() => rows.value.some(r => r.result !== ''))
const shortcut = ref(false)
const dated = ref(false), actual = ref(''), estimated = ref('')
async function open(row: DeliveryOrder, quick = false) {
  if (opening.value || visible.value || !row.orderId) return
  opening.value = true
  try {
    const order = (await getOperationTradeOrderDetail(row.orderId)).data
    if (order.schedule?.state && ['RECEIVED','WAIT_NAV','WAIT_DATE','REVIEW'].includes(order.schedule.state)) {
      ElMessage.warning('该单已有渠道回报，请在交易通道中核对，不能重复登记。')
      return
    }
    dated.value = !!order.schedule
    estimated.value = order.schedule?.confirmDate || ''
    actual.value = ''
    rows.value = drafts(order, row)
    shortcut.value = quick
    problem.value = ''
    review.value = false
    visible.value = true
    if (quick) { fillAll(); if (!dated.value) preview() }
  } catch (e) { ElMessage.error((e as Error).message) }
  finally { opening.value = false }
}
function fillAll() { rows.value.forEach(row => chooseResult(row, 'SUCCESS')); problem.value = '' }
function preview() {
  try {
    const report = reportFor(rows.value)
    if (dated.value && report.result !== 'FAILED' && !actual.value) throw new Error('请按渠道凭证填写实际份额确认日')
    problem.value = ''; review.value = true
  }
  catch (e) { problem.value = (e as Error).message }
}
function edit() { review.value = false; shortcut.value = false; problem.value = '' }
async function discard() {
  if (submitting.value) return false
  if (!visible.value || !dirty.value || (shortcut.value && review.value)) return true
  return ElMessageBox.confirm('尚未提交，放弃本次回报？', '放弃修改', {confirmButtonText:'放弃', cancelButtonText:'继续编辑'})
    .then(() => true).catch(() => false)
}
async function dismiss(done?: () => void) {
  if (await discard()) { if (done) done(); else visible.value = false }
}
onBeforeRouteLeave(discard)
async function submit() {
  if (submitting.value || !review.value) return
  submitting.value = true
  try {
    const report = reportFor(rows.value)
    if (dated.value && report.result !== 'FAILED') report.actualConfirmDate = actual.value
    await confirmSettlement(report)
    visible.value = false
    ElMessage.success(`${first.value?.orderNo} 已登记 ${rows.value.length} 笔交割结果`)
    emit('saved')
  } catch (e) { problem.value = `${(e as Error).message}。如连接中断，请先按交易单号查回结果。` }
  finally { submitting.value = false }
}
defineExpose({open})
</script>

<style scoped>
.report-content {
  display: grid;
  gap: 16px;
  max-height: min(58vh, 660px);
  overflow: auto;
  color: var(--zh-text);
  font-variant-numeric: tabular-nums;
}
.report-grid, .inputs { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); margin: 0; }
.report-grid > div { min-width: 0; padding: 12px 16px; }
.report-grid dt, .inputs label { display: block; color: var(--zh-muted); font-size: 13px; line-height: 20px; margin-bottom: 4px; }
.report-grid dd { margin: 0; line-height: 22px; font-weight: 600; overflow-wrap: anywhere; }
.scope { grid-template-columns: 1.2fr 1fr 1.25fr .7fr; background: #f2f6fd; border-radius: 8px; }
.leg header, .fund-title, .confirm-date, .buttons { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; }
.leg, .legs { min-width: 0; }
.leg { border: 1px solid var(--zh-line); border-radius: 10px; overflow: hidden; }
.leg + .leg { margin-top: 16px; }
.leg header { justify-content: space-between; padding: 12px 16px; background: #f7f9fc; border-bottom: 1px solid var(--zh-line); overflow-wrap: anywhere; }
.leg header > span, .fund-title > span:not(.el-tag) { color: var(--zh-muted); font-size: 13px; }
.fund-title strong { font-size: 15px; }
.facts > div { box-shadow: 1px 0 var(--zh-line), 0 1px var(--zh-line); }
.facts dd { font-weight: 500; }
.inputs, .review { border-top: 1px solid var(--zh-line); }
.inputs { padding: 16px 16px 16px; gap: 12px; }
.inputs > div { min-width: 0; }
.inputs :deep(.el-select) { width: 100%; }
.inputs :deep(.el-input__inner) { font-variant-numeric: tabular-nums; }
.review { background: #f5f9ff; }
.reason { grid-column: 1 / -1; overflow-wrap: anywhere; }
.review .reason dd { color: var(--zh-danger); font-weight: 400; }
.buttons { justify-content: flex-end; }
.buttons .el-button { margin: 0; }
.el-alert { margin-top: 12px; }
@media (max-width: 650px) {
  .report-grid, .inputs { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .inputs > div:first-child, .review > div:first-child { grid-column: 1 / -1; }
  .report-grid > div { padding: 8px 12px; }
}
</style>
