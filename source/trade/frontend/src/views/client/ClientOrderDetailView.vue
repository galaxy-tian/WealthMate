<template>
  <div class="client-flow-page" v-loading="loading">
    <div class="flow-title-row">
      <div>
        <div class="page-back-heading">
          <PageBack @click="$router.push({ path: '/client/orders', query: route.query })" />
          <h1>委托详情</h1>
        </div>
        <p>{{ detail?.overview.productName || '投顾组合' }} · {{ detail?.overview.orderNo || orderId }}</p>
      </div>
      <div class="detail-actions">
        <el-button v-if="detail?.cancellable" :loading="cancelling" @click="cancelMine">申请撤单</el-button>
        <el-button v-if="detail" type="primary" :icon="Box" @click="$router.push(`/portfolios/${detail?.product.productId}`)">查看产品</el-button>
      </div>
    </div>

    <el-empty v-if="!detail && !loading" description="未找到可查看的本人委托" />
    <template v-if="detail">
    <el-card class="flow-card order-hero" shadow="never">
      <div>
        <span class="hero-label">{{ detail?.overview.orderTypeLabel }}</span>
        <h2>{{ detail?.overview.statusLabel }}</h2>
        <p>{{ formatDateTimeMinute(detail?.overview.applyTime) }} 发起</p>
      </div>
      <div class="hero-amount">
        <span>{{ detail.overview.orderType === 'REDEEM' ? '申请估算金额' : '申请金额' }}</span>
        <strong>{{ money(detail?.overview.applyAmount) }}</strong>
      </div>
      <div class="hero-amount">
        <span>确认金额</span>
        <strong>{{ confirmedMoney(detail?.overview.confirmedAmount, detail?.overview.status) }}</strong>
      </div>
      <div class="hero-amount">
        <span>实收费用</span>
        <strong>{{ feeMoney(detail?.overview.feeAmount, detail?.overview.status) }}</strong>
      </div>
    </el-card>

    <el-card v-if="detail.schedule" class="flow-card" shadow="never">
      <div class="flow-card__header"><strong>受理与确认</strong><span>北京时间 · 截点 {{ detail.schedule.cutoff }}</span></div>
      <div class="detail-grid">
        <div><span>交易日</span><strong>{{ detail.schedule.tradeDate }}</strong></div>
        <div><span>预计确认日（T+{{ detail.schedule.confirmDays }}）</span><strong>{{ detail.schedule.confirmDate || '待补充日历' }}</strong></div>
        <div><span>实际份额确认日</span><strong>{{ detail.schedule.actualConfirmDate || '—' }}</strong></div>
      </div>
      <p>{{ detail.schedule.reason }}。份额确认日以渠道回报为准，系统处理时间取自交割记录。</p>
      <el-alert v-if="detail.schedule.state === 'WAIT_NAV'" type="info" :closable="false" title="交易日净值尚未公布，回报已保留。" />
      <el-alert v-if="detail.schedule.state === 'REVIEW'" type="warning" :closable="false" title="回报正在核对中，暂未入账。" />
    </el-card>
    <el-card v-if="detail.funding" class="flow-card" shadow="never">
      <template #header><strong>卖出款到账进度 · {{ detail.funding.accountNo }}</strong></template>
      <FundingBreakdown :summary="detail.funding" />
    </el-card>
    <div class="flow-grid-2">
      <div class="client-flow-page">
        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>委托概览</span><el-tag effect="light">{{ detail?.overview.statusLabel }}</el-tag></div></template>
          <div class="detail-grid">
            <div><span>委托编号</span><strong>{{ detail?.overview.orderNo || '-' }}</strong></div>
            <div><span>委托类型</span><strong>{{ detail?.overview.orderTypeLabel || '-' }}</strong></div>
            <div><span>申请份额</span><strong>{{ shares(detail?.overview.applyShare) }}</strong></div>
            <div><span>确认份额</span><strong>{{ confirmedShares(detail?.overview.confirmedShare, detail?.overview.status) }}</strong></div>
            <div><span>账户</span><strong>{{ detail.overview.accountId || '—' }}</strong></div>
            <div><span>申请时预计费用</span><strong>{{ money(detail.overview.estimatedFee) }}</strong></div>
            <template v-if="detail.overview.orderType === 'REDEEM'">
              <div><span>参考净值</span><strong>{{ units(detail.overview.referenceNav) }}</strong></div>
              <div v-if="detail.funding"><span>累计已到账</span><strong>{{ money(detail.funding.paid) }}</strong></div>
              <div v-else><span>实际净到账</span><strong>{{ detail.overview.confirmationPending ? '待确认，未到账' : money(detail.overview.netProceeds) }}</strong></div>
            </template>
            <div><span>申请时间</span><strong>{{ formatDateTimeMinute(detail?.overview.applyTime) }}</strong></div>
            <div><span>最近交割处理时间</span><strong>{{ formatDateTimeMinute(detail?.overview.completedTime) }}</strong></div>
          </div>
        </el-card>

        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>交易单</span></div></template>
          <div class="detail-grid">
            <div><span>交易单编号</span><strong>{{ detail?.tradeOrder.tradeOrderNo || '-' }}</strong></div>
            <div><span>交易类型</span><strong>{{ detail?.tradeOrder.tradeTypeLabel || '-' }}</strong></div>
            <div><span>总金额</span><strong>{{ money(detail?.tradeOrder.totalAmount) }}</strong></div>
            <div><span>状态</span><strong>{{ detail.overview.statusLabel || detail.tradeOrder.statusLabel || '—' }}</strong></div>
            <div><span>创建时间</span><strong>{{ formatDateTimeMinute(detail?.tradeOrder.createdTime) }}</strong></div>
            <div><span>下单时间</span><strong>{{ formatDateTimeMinute(detail?.tradeOrder.submittedTime) }}</strong></div>
          </div>
        </el-card>

        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>基金交易明细</span></div></template>
          <el-table :data="detail?.fundTrades || []" stripe>
            <el-table-column label="基金名称" min-width="190">
              <template #default="{ row }"><strong>{{ cleanText(row.fundName) }}</strong><p class="flow-muted">{{ row.fundCode }}</p></template>
            </el-table-column>
            <el-table-column label="类型" prop="fundTypeLabel" width="100" />
            <el-table-column label="方向" prop="directionLabel" width="90" />
            <el-table-column label="申请时份额" width="130" align="right"><template #default="{ row }">{{ row.applyShare ? shares(row.applyShare) : '—' }}</template></el-table-column>
            <el-table-column label="申请金额" align="right" width="130"><template #default="{ row }">{{ money(row.applyAmount) }}</template></el-table-column>
            <el-table-column label="确认金额" align="right" width="130"><template #default="{ row }">{{ confirmedMoney(row.confirmedAmount, row.status) }}</template></el-table-column>
            <el-table-column label="确认份额" align="right" width="130"><template #default="{ row }">{{ confirmedShares(row.confirmedShare, row.status) }}</template></el-table-column>
            <el-table-column prop="tradeDate" label="交易日" width="115" />
            <el-table-column label="参考净值" width="110"><template #default="{ row }">{{ units(row.referenceNav) }}</template></el-table-column>
            <el-table-column label="最新净值" width="110"><template #default="{ row }">{{ units(row.latestNav) }}</template></el-table-column>
            <el-table-column label="确认净值" width="110"><template #default="{ row }">{{ isProcessing(row.status) ? '待确认' : units(row.confirmedNav) }}</template></el-table-column>
            <el-table-column label="费用" align="right" width="110"><template #default="{ row }">{{ feeMoney(row.feeAmount, row.status) }}</template></el-table-column>
            <el-table-column label="状态" width="120"><template #default="{ row }"><el-tag effect="light">{{ row.statusLabel }}</el-tag></template></el-table-column>
          </el-table>
        </el-card>

        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>交割确认</span></div></template>
          <el-table :data="detail?.deliveries || []" stripe>
            <el-table-column label="交割单号" prop="settlementNo" min-width="190" />
            <el-table-column label="基金" prop="fundName" min-width="170" show-overflow-tooltip />
            <el-table-column label="系统处理时间" width="170"><template #default="{ row }">{{ row.settlementTime ? formatDateTimeMinute(row.settlementTime) : row.confirmDate || '—' }}</template></el-table-column>
            <el-table-column label="确认金额" align="right" width="130"><template #default="{ row }">{{ confirmedMoney(row.confirmedAmount, row.status) }}</template></el-table-column>
            <el-table-column label="确认份额" align="right" width="130"><template #default="{ row }">{{ confirmedShares(row.confirmedShare, row.status) }}</template></el-table-column>
            <el-table-column label="费用" align="right" width="110"><template #default="{ row }">{{ feeMoney(row.feeAmount, row.status) }}</template></el-table-column>
            <el-table-column label="状态" width="120"><template #default="{ row }"><el-tag effect="light">{{ row.statusLabel }}</el-tag></template></el-table-column>
          </el-table>
        </el-card>
      </div>

      <div class="flow-side">
        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>产品信息</span></div></template>
          <div class="summary-row"><span>产品编码</span><strong>{{ detail?.product.productCode || '-' }}</strong></div>
          <div class="summary-row"><span>产品名称</span><strong>{{ detail?.product.productName || '-' }}</strong></div>
          <div class="summary-row"><span>风险等级</span><strong>{{ detail?.product.riskLevelLabel || '-' }}</strong></div>
          <div class="summary-row"><span>产品状态</span><strong>{{ detail?.product.statusLabel || '-' }}</strong></div>
        </el-card>

        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>费用</span><router-link class="order-nav-link" :to="{ path:'/client/fees', query: { ...route.query, orderId } }">费用明细</router-link></div></template>
          <div class="summary-row">
            <router-link class="order-nav-link" :to="{ path:'/client/cash-flows', query: { ...route.query, orderId } }">资金流水</router-link>
            <router-link class="order-nav-link" v-if="detail.overview.accountId" :to="`/client/positions/${detail.overview.accountId}`">账户持仓</router-link>
          </div>
          <div v-for="fee in detail?.fees || []" :key="fee.feeId" class="fee-line">
            <strong>{{ fee.feeTypeLabel }}</strong>
            <span>{{ money(fee.feeAmount) }} · {{ fee.statusLabel }}</span>
          </div>
          <EmptyState v-if="!(detail?.fees || []).length" :description="feeEmptyDescription" />
        </el-card>

        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>时间线（系统处理时间）</span></div></template>
          <el-timeline>
            <el-timeline-item v-for="item in detail?.timeline || []" :key="`${item.time}-${item.title}`" :timestamp="formatDateTimeMinute(item.time)">
              <strong>{{ toChineseBusinessText(item.title, '交易进度') }}</strong>
              <p>{{ toChineseBusinessText(item.description, '交易进度已更新。') }}</p>
            </el-timeline-item>
          </el-timeline>
        </el-card>

        <el-alert v-if="detail?.failureReason" title="失败或异常说明" :description="toChineseBusinessText(detail.failureReason, '交易异常原因待复核。')" type="warning" show-icon :closable="false" />
        <el-card v-if="(detail?.relatedErrorOrders || []).length" class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>关联差错补单</span></div></template>
          <button v-for="item in detail?.relatedErrorOrders" :key="item.orderId" class="link-row" @click="$router.push(`/client/orders/${item.orderId}`)">
            <strong>{{ item.orderNo }}</strong>
            <span>{{ item.orderTypeLabel }} · {{ item.statusLabel }}</span>
          </button>
        </el-card>
      </div>
    </div>
    </template>
  </div>
</template>

<script setup lang="ts">
import { ElMessageBox, ElMessage } from 'element-plus'
import http from '@/api/http'
import PageBack from '@/components/common/PageBack.vue'
import FundingBreakdown from '@/components/trade/FundingBreakdown.vue'
import { units } from '@/utils/clientTrade'
import { computed, watch, ref } from 'vue'
import { useRoute } from 'vue-router'
import { Box } from '@element-plus/icons-vue'
import EmptyState from '@/components/common/EmptyState.vue'
import { getClientOrderDetail } from '@/api/clientC2'
import { useClientRefresh } from './useClientRefresh'
import { cleanText, formatDateTimeMinute, formatMoney, toChineseBusinessText } from '@/utils/format'
import { getQueryNumber } from '@/utils/clientFlow'
import type { ClientOrderDetail } from '@/types/clientC2'

const route = useRoute()
const orderId = computed(() => getQueryNumber(route.params.id, 0))
const loading = ref(false)
const cancelling = ref(false)
async function cancelMine(){
  if (!detail.value?.cancellable || cancelling.value) return
  const id = orderId.value
  if (!await ElMessageBox.confirm('确认撤销这笔委托？已进入交割的委托不可撤销。','申请撤单').catch(()=>false)) return
  cancelling.value = true
  try {
    await http.post('/api/client/orders/'+id+'/cancel')
    ElMessage.success('已撤销委托')
  } finally { cancelling.value = false; await loadData() }
}
const detail = ref<ClientOrderDetail | null>(null)
const processingStatuses = new Set(['PENDING', 'CREATED', 'PENDING_APPROVAL', 'SUBMITTED', 'PROCESSING', 'EXECUTING'])
const feeEmptyDescription = computed(() => (isProcessing(detail.value?.overview.status) ? '待计费' : '暂无费用记录'))

function normalizeStatus(status?: string | null) {
  return String(status || '').trim().toUpperCase()
}

function isProcessing(status?: string | null) {
  return processingStatuses.has(normalizeStatus(status))
}

function money(value?: number | null) {
  return value == null ? '—' : `${formatMoney(value)} 元`
}

function shares(value?: number | null) {
  return value == null ? '—' : `${units(value)} 份`
}

function confirmedMoney(value?: number | null, status?: string | null) {
  return isProcessing(status) ? '待确认' : money(value)
}

function confirmedShares(value?: number | null, status?: string | null) {
  return isProcessing(status) ? '待确认' : shares(value)
}

function feeMoney(value?: number | null, status?: string | null) {
  return isProcessing(status) && !value ? '待计费' : money(value)
}

let revision = 0
async function loadData(background = false) {
  const current = ++revision
  if (!background) detail.value = null
  loading.value = !background
  try {
    if (!orderId.value) return
    const { data } = await getClientOrderDetail(orderId.value)
    if (revision === current) detail.value = data
  } catch { /* The HTTP interceptor reports the cause. Never display a previous order. */ }
  finally { if (revision === current) loading.value = false }
}
watch(orderId, () => loadData(), { immediate: true })
useClientRefresh(() => {
  if (orderId.value) void loadData(Boolean(detail.value))
})
</script>

<style scoped>
.detail-actions {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.order-hero :deep(.el-card__body) {
  display: grid;
  grid-template-columns: minmax(220px, 1fr) repeat(3, minmax(130px, 180px));
  gap: 16px;
  align-items: center;
}

.hero-label {
  color: var(--zh-primary);
  font-weight: 800;
}

.order-hero h2 {
  margin: 8px 0;
  font-size: 28px;
}

.hero-amount span,
.hero-amount strong {
  display: block;
}

.hero-amount span {
  color: #64748b;
}

.hero-amount strong {
  margin-top: 8px;
  color: #211d32;
  font-size: 20px;
}

.detail-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.detail-grid div {
  padding: 12px;
  border-radius: 8px;
  background: #f8fbff;
}

.detail-grid span,
.detail-grid strong {
  display: block;
}

.detail-grid span {
  color: #64748b;
  font-size: 12px;
}

.fee-line,
.link-row {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px 0;
  border: none;
  border-bottom: 1px dashed #e2e8f0;
  background: transparent;
  text-align: left;
}

.fee-line span,
.link-row span {
  color: #64748b;
}

@media (max-width: 1180px) {
  .order-hero :deep(.el-card__body),
  .detail-grid {
    grid-template-columns: 1fr;
  }
}
</style>
