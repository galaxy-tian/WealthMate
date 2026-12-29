<template>
  <div class="client-flow-page" v-loading="loading">
    <div class="flow-title-row">
      <div>
        <div class="page-back-heading">
          <PageBack @click="$router.push('/client/home')" />
          <h1>风险测评结果</h1>
        </div>
        <p>根据你的风险承受能力和投资偏好，生成以下参考结果。</p>
      </div>
      <SourceTag source="/api/customers + /api/portfolio-products" />
    </div>

    <StepProcess :steps="assessmentSteps" :active="valid ? assessmentSteps.length : 0" />

    <el-card class="result-hero" shadow="never">
      <div>
        <h2>{{ valid ? '风险测评已完成' : customer.assessmentStatus==='EXPIRED' ? '风险测评已过期' : '尚未完成风险测评' }}</h2>
        <p v-if="valid">您的风险等级为 {{ riskLabel(customer.riskLevel) }}，请在有效期内根据该结果进行产品匹配。</p>
        <span>风险等级由最近一次问卷结果确定。</span>
      </div>
      <el-button type="primary" size="large" @click="$router.push('/client/risk-assessment')">重新测评</el-button>
    </el-card>

    <div class="flow-grid-2">
      <div class="client-flow-page">
        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>您的风险测评结果</span><SourceTag source="/api/customers" /></div></template>
          <div class="risk-result-main">
            <div>
              <span>风险等级</span>
              <h2>{{ valid ? riskLabel(customer.riskLevel) : '待测评' }}</h2>
              <p v-if="valid">{{ customer.customerName }}，本次测评属于 C{{ riskOrder(customer.riskLevel) }}。风险等级反映波动承受能力，不是收益目标。</p>
              <RiskLevelScale v-if="valid" :value="customer.riskLevel" />
            </div>
            <ChartCard title="持仓风险分布" :option="exposureOption" :empty="!positions.length" height="280" source="持仓市值按组合风险等级汇总" />
          </div>
        </el-card>

        <el-card class="flow-card" shadow="never">
          <template #header>
            <div class="flow-card__header">
              <span>持仓与可用资金</span>
              <span v-if="assets?.assetDate" class="allocation-date">截至 {{ assets.assetDate }}</span>
            </div>
          </template>
          <BaseChart :option="allocationOption" height="250" />
          <dl class="allocation-summary">
            <div><dt>持有组合（个）</dt><dd>{{ positions.length }}</dd></div>
            <div><dt>持仓市值（元）</dt><dd>{{ formatMoney(assets?.portfolioAsset) }}</dd></div>
            <div><dt>可用资金（元）</dt><dd>{{ formatMoney(assets?.availableCash) }}</dd></div>
          </dl>
        </el-card>

        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>风险等级匹配的投顾组合</span><SourceTag source="/api/portfolio-products，按风险等级规则筛选" /></div></template>
          <div class="recommend-cards">
            <ProductMiniCard
              v-for="item in suitableProducts"
              :key="item.productId"
              :title="cleanText(item.productName)"
              :code="item.productCode"
              :risk="item.riskLevel"
              :return-value="100 * Number(item.summary?.returnSinceInception || 0)"
              meta="成立以来收益"
              @detail="$router.push(`/portfolios/${item.productId}`)"
            />
          </div>
          <EmptyState v-if="!suitableProducts.length" description="暂无匹配组合" />
        </el-card>

        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>高于当前风险等级的产品</span><SourceTag source="风险等级规则筛选" mock /></div></template>
          <el-table v-if="unsuitableProducts.length" :data="unsuitableProducts" stripe>
            <el-table-column label="产品名称" min-width="180">
              <template #default="{ row }">{{ cleanText(row.productName) || '-' }}</template>
            </el-table-column>
            <el-table-column label="风险等级" width="120">
              <template #default="{ row }"><ProductRiskBadge :value="row.riskLevel" /></template>
            </el-table-column>
            <el-table-column label="说明" min-width="260">
              <template #default="{ row }">产品风险等级高于当前风险承受能力：{{ riskLabel(row.riskLevel) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="130">
              <template #default="{ row }"><el-button link type="primary" @click="$router.push(`/portfolios/${row.productId}`)">查看详情</el-button></template>
            </el-table-column>
          </el-table>
          <EmptyState v-if="!unsuitableProducts.length" description="目前上架的组合均未超过您的测评等级。" />
        </el-card>
      </div>

      <div class="flow-side">
        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>测评摘要</span></div></template>
          <div class="summary-row"><span>客户</span><strong>{{ customer.customerName || '-' }}</strong></div>
          <div class="summary-row"><span>风险等级</span><strong>{{ riskLabel(customer.riskLevel) }}</strong></div>
          <div class="summary-row"><span>状态</span><strong>{{ statusText(customer.status) }}</strong></div>
          <div class="summary-row"><span>有效期</span><strong>以最新测评为准</strong></div>
        </el-card>
        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>风险等级说明</span></div></template>
          <p class="flow-muted">C1 谨慎型、C2 稳健型、C3 平衡型、C4 进取型、C5 激进型。等级越高，可承受的净值波动越大。</p>
        </el-card>
      </div>
    </div>

    <div class="flow-actions">
      <el-button size="large" type="primary" @click="$router.push('/portfolios')">查看推荐组合</el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { currentCustomerList } from '@/api/currentClient'
import { computed, onMounted, ref } from 'vue'
import { assessmentSteps } from '@/utils/assessmentPages'
import { createPieOption } from '@/utils/chartOptions'
import BaseChart from '@/components/chart/BaseChart.vue'
import ChartCard from '@/components/chart/ChartCard.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import RiskLevelScale from '@/components/common/RiskLevelScale.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import StepProcess from '@/components/common/StepProcess.vue'
import ProductMiniCard from '@/components/product/ProductMiniCard.vue'
import ProductRiskBadge from '@/components/product/ProductRiskBadge.vue'
import { getClientProducts } from '@/api/portfolio'
import { getClientPositions, getClientHomeSummary } from '@/api/clientC2'
import type { ClientPositionListItem, ClientAssetSummary } from '@/types/clientC2'
import { cleanText, statusText, formatMoney } from '@/utils/format'
import { pieChartOption, resolveCustomer, riskLabel, riskOrder } from '@/utils/clientFlow'
import type { Customer } from '@/types/customer'
import type { PortfolioProduct } from '@/types/portfolio'
import type { EChartsOption } from 'echarts'

const loading = ref(false)
const customer = ref<Customer>(resolveCustomer())
const products = ref<PortfolioProduct[]>([])

const valid = computed(()=>customer.value.assessmentStatus==='VALID' && riskOrder(customer.value.riskLevel)>0)
const suitableProducts = computed(() => products.value.filter((item) => valid.value && riskOrder(item.riskLevel)>0 && riskOrder(item.riskLevel) <= riskOrder(customer.value.riskLevel)).slice(0, 3))
const unsuitableProducts = computed(() => products.value.filter((item) => valid.value && riskOrder(item.riskLevel) > riskOrder(customer.value.riskLevel)).slice(0, 5))

const positions = ref<ClientPositionListItem[]>([])
const assets = ref<ClientAssetSummary>()
const exposureOption = computed<EChartsOption>(() => {
  const totals = new Map<string, number>()
  for (const row of positions.value) {
    const name = row.riskLevelLabel || riskLabel(row.riskLevel)
    totals.set(name, (totals.get(name) || 0) + Number(row.marketValue))
  }
  return pieChartOption(Array.from(totals, ([name, value]) => ({ name, value })), '持仓市值')
})
const allocationOption = computed(() => createPieOption('金额（元）', [
  { name: '持仓市值', value: Number(assets.value?.portfolioAsset || 0) },
  { name: '可用资金', value: Number(assets.value?.availableCash || 0) },
], '资产配置', { radius: ['51%', '76%'] }))

async function loadData() {
  loading.value = true
  try {
    const [customerRes, productRes, positionRes, homeRes] = await Promise.all([
      currentCustomerList().catch(() => null),
      getClientProducts({ pageNo: 1, pageSize: 100, status: 'LISTED' }),
      getClientPositions({ pageNo: 1, pageSize: 100 }),
      getClientHomeSummary(),
    ])
    positions.value = positionRes.data.records
    assets.value = homeRes.data.assetSummary
    customer.value = resolveCustomer(customerRes?.data?.records)
    products.value = productRes.data?.records || []
  } finally {
    loading.value = false
  }
}

onMounted(loadData)
</script>

<style scoped>
.result-hero :deep(.el-card__body) {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 24px;
  align-items: center;
}

.result-hero h2 {
  margin: 0;
  color: #211d32;
}

.result-hero p,
.result-hero span {
  color: #64748b;
}

.allocation-date {
  color: #64748b;
  font-size: 13px;
  font-weight: 500;
}

.allocation-summary {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  padding: 16px 0;
  margin: 8px 0 0;

  text-align: center;
}

.allocation-summary > div + div { border-left: 1px solid #dbe6f4; }
.allocation-summary dt { font-size: 13px; color: #52657d; }
.allocation-summary dd {
  margin: 8px 0 0;
  color: #10243e;
  font-size: 18px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  overflow-wrap: anywhere;
}

.risk-result-main {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 20px;
  align-items: center;
}

.risk-result-main h2 {
  color: #211d32;
  font-size: 32px;
}

.recommend-cards {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

@media (max-width: 1180px) {
  .result-hero :deep(.el-card__body),
  .risk-result-main,
  .recommend-cards {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 720px) {
  .allocation-summary { grid-template-columns: 1fr; gap: 12px; padding: 16px; }
  .allocation-summary > div { display: flex; align-items: center; justify-content: space-between; }
  .allocation-summary > div + div { border-left: 0; }
  .allocation-summary dd { margin: 0; }
}
</style>
