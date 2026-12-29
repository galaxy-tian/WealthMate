<template>
  <div class="client-flow-page" v-loading="loading">
    <div class="flow-title-row">
      <div>
        <div class="page-back-heading">
          <PageBack @click="$router.push('/client/trades')" />
          <h1>订单详情</h1>
        </div>
        <p>查看订单状态、交易明细、交割与费用流水。</p>
      </div>
      <SourceTag source="/api/trade-orders/{id} + deliveries + fees + flows" />
    </div>

    <el-card class="order-hero" shadow="never">
      <div class="order-status-icon">✓</div>
      <div>
        <h2>{{ statusTitle }}</h2>
        <p>订单 {{ detail?.orderNo || orderId }} · {{ orderTypeText(detail?.orderType) }}</p>
      </div>
      <StatusTag :value="detail?.status" />
    </el-card>

    <div class="flow-grid-2">
      <div class="client-flow-page">
        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>订单信息</span></div></template>
          <div class="detail-grid">
            <div><span>订单类型</span><strong>{{ orderTypeText(detail?.orderType) }}</strong></div>
            <div><span>产品名称</span><strong>{{ productName }}</strong></div>
            <div><span>订单金额</span><strong>{{ formatMoney(orderAmount) }} 元</strong></div>
            <div><span>成交份额</span><strong>{{ formatMoney(orderShare) }} 份</strong></div>
            <div><span>订单编号</span><strong>{{ detail?.orderNo || '-' }}</strong></div>
            <div><span>账户编号</span><strong>{{ detail?.accountNo || '-' }}</strong></div>
          </div>
        </el-card>

        <TimelineCard title="交易流程" :items="timelineItems" />

        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>交易明细</span></div></template>
          <el-table :data="detail?.items || []" stripe>
            <el-table-column label="基金名称" prop="fundName" min-width="180" />
            <el-table-column label="方向" prop="direction" width="100" />
            <el-table-column label="金额" width="140"><template #default="{ row }">{{ formatMoney(row.amount) }} 元</template></el-table-column>
            <el-table-column label="份额" width="140"><template #default="{ row }">{{ formatMoney(row.shareAmount) }}</template></el-table-column>
            <el-table-column label="状态" width="120"><template #default="{ row }"><StatusTag :value="row.status" /></template></el-table-column>
          </el-table>
          <EmptyState v-if="!(detail?.items || []).length" description="暂无交易明细" />
        </el-card>

        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>交割信息</span></div></template>
          <el-table :data="deliveries" stripe>
            <el-table-column label="交割单号" prop="deliveryNo" min-width="190" />
            <el-table-column label="基金" prop="fundName" min-width="160" />
            <el-table-column label="确认金额" width="130"><template #default="{ row }">{{ formatMoney(row.confirmedAmount) }}</template></el-table-column>
            <el-table-column label="确认份额" width="130"><template #default="{ row }">{{ formatMoney(row.confirmedShare) }}</template></el-table-column>
            <el-table-column label="结果" width="120"><template #default="{ row }"><StatusTag :value="row.result" /></template></el-table-column>
          </el-table>
          <EmptyState v-if="!deliveries.length" description="暂无交割信息" />
        </el-card>
      </div>

      <div class="flow-side">
        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>订单费用</span></div></template>
          <div class="summary-row"><span>申购 / 赎回费</span><strong>{{ formatMoney(feeTotal) }} 元</strong></div>
          <div class="summary-row"><span>服务费</span><strong>以产品规则为准</strong></div>
          <div class="summary-row"><span>其他费用</span><strong>0.00 元</strong></div>
        </el-card>
        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>关联信息</span></div></template>
          <el-button type="primary" plain @click="$router.push(`/portfolios/${detail?.productId || 1}`)">查看产品详情</el-button>
          <el-button v-if="detail?.orderType === 'BUY'" plain @click="$router.push({ path: '/client/buy-confirm', query: { productId: detail?.productId } })">再买一笔</el-button>
          <el-button v-else plain @click="$router.push({ path: '/client/redeem-confirm', query: { productId: detail?.productId } })">再赎回一笔</el-button>
        </el-card>
        <el-card class="flow-card" shadow="never">
        <template #header><div class="flow-card__header"><span>为您推荐</span><SourceTag source="规则推荐" mock /></div></template>
          <p class="flow-muted">可查看组合详情页中的相似产品推荐。</p>
        </el-card>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import EmptyState from '@/components/common/EmptyState.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import StatusTag from '@/components/common/StatusTag.vue'
import TimelineCard from '@/components/common/TimelineCard.vue'
import { getDeliveryOrders, getFeeDetails, getTradeOrderDetail } from '@/api/trade'
import { getClientProductDetail } from '@/api/portfolio'
import { cleanText, formatMoney, orderTypeText, toNumber } from '@/utils/format'
import { getQueryNumber } from '@/utils/clientFlow'
import type { DeliveryOrder, FeeDetail, TradeOrderDetail } from '@/types/trade'

const route = useRoute()
const orderId = computed(() => getQueryNumber(route.params.id, 1))
const loading = ref(false)
const detail = ref<TradeOrderDetail | null>(null)
const deliveries = ref<DeliveryOrder[]>([])
const fees = ref<FeeDetail[]>([])
const productName = ref('-')

const orderAmount = computed(() => (detail.value?.items || []).reduce((sum, item) => sum + toNumber(item.amount), 0))
const orderShare = computed(() => (detail.value?.items || []).reduce((sum, item) => sum + toNumber(item.shareAmount), 0))
const feeTotal = computed(() => fees.value.reduce((sum, item) => sum + toNumber(item.feeAmount), 0))
const statusTitle = computed(() => {
  const status = String(detail.value?.status || '').toUpperCase()
  if (['CONFIRMED', 'SUCCESS'].includes(status)) return '交易完成'
  if (status === 'FAILED') return '交易失败'
  return '交易处理中'
})
const timelineItems = computed(() => [
  { title: '提交申请', description: '您的交易申请已提交', time: '', type: 'success' as const },
  { title: '份额确认', description: detail.value?.status === 'CONFIRMED' ? '份额确认成功' : '等待确认', time: '', type: detail.value?.status === 'CONFIRMED' ? ('success' as const) : ('info' as const) },
  { title: '交易完成', description: statusTitle.value, time: '', type: ['CONFIRMED', 'SUCCESS'].includes(String(detail.value?.status)) ? ('success' as const) : ('info' as const) },
])

async function loadData() {
  loading.value = true
  try {
    const detailRes = await getTradeOrderDetail(orderId.value)
    detail.value = detailRes.data
    const [deliveryRes, feeRes, productRes] = await Promise.all([
      getDeliveryOrders({ orderId: orderId.value, pageNo: 1, pageSize: 20 }).catch(() => null),
      getFeeDetails({ accountId: detail.value.wealthAccountId, productId: detail.value.productId, pageNo: 1, pageSize: 20 }).catch(() => null),
      detail.value.productId ? getClientProductDetail(detail.value.productId).catch(() => null) : Promise.resolve(null),
    ])
    deliveries.value = deliveryRes?.data?.records || detail.value.deliveries || []
    fees.value = feeRes?.data?.records || []
    productName.value = cleanText(productRes?.data?.productName) || '-'
  } finally {
    loading.value = false
  }
}

onMounted(loadData)
</script>

<style scoped>
.order-hero {
  border: 1px solid #e6edf6;
  border-radius: 18px;
  box-shadow: 0 12px 32px rgba(15, 23, 42, 0.05);
}

.order-hero :deep(.el-card__body) {
  display: grid;
  grid-template-columns: 72px 1fr auto;
  gap: 20px;
  align-items: center;
}

.order-status-icon {
  width: 56px;
  height: 56px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: #10b981;
  color: #fff;
  font-size: 26px;
  font-weight: 900;
}

.detail-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.detail-grid div {
  padding: 16px;
  border-radius: 14px;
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

@media (max-width: 1180px) {
  .order-hero :deep(.el-card__body),
  .detail-grid {
    grid-template-columns: 1fr;
  }
}
</style>
