<template>
  <div class="client-page portfolio-detail-page" v-loading="loading">
    <div class="breadcrumb-row page-back-heading">
      <PageBack @click="$router.push('/portfolios')" />
      <strong>组合详情</strong>
      <SourceTag source="/api/portfolio-products/{id} + performance/charts/rule/disclosures/holdings" />
    </div>

    <el-card class="detail-hero" shadow="never">
      <div class="hero-top">
        <div class="hero-main">
          <div>
            <div class="title-line">
              <h1>{{ productName }}</h1>
              <span>{{ product?.productCode || '-' }}</span>
              <ProductRiskBadge :value="product?.riskLevel" />
              <StatusTag :value="product?.status" />
              <el-tag v-if="canBuy" type="success" effect="plain">开放申购</el-tag>
              <span v-else-if="product && !loading">{{ buyBlock }}</span>
            </div>
            <p>{{ cleanText(product?.description) || '组合说明待产品披露补充。' }}</p>
          </div>
        </div>
        <div class="hero-actions">
          <el-button type="primary" size="large" :disabled="!canBuy" @click="goBuyConfirm">立即购买</el-button>
          <el-button size="large" plain @click="toggleFavorite">{{ favorite ? '已加入自选' : '加入自选' }}</el-button>
          <el-button size="large" link type="primary" @click="addCompare">加入对比</el-button>
        </div>
      </div>

      <div class="hero-metrics">
        <div class="metric-block metric-block--primary">
          <span>成立以来收益</span>
          <strong :class="returnClass(summary?.returnSinceInception)">{{ summaryPercent(summary?.returnSinceInception) }}</strong>
          <em>最新净值 {{ hasPerformance ? formatDecimal(summary?.latestNav) : '暂无业绩' }}</em>
        </div>
        <div class="metric-block">
          <span>近 1 月</span>
          <strong :class="returnClass(summary?.return1m)">{{ summaryPercent(summary?.return1m) }}</strong>
        </div>
        <div class="metric-block">
          <span>近 3 月</span>
          <strong :class="returnClass(summary?.return3m)">{{ summaryPercent(summary?.return3m) }}</strong>
        </div>
        <div class="metric-block">
          <span>近 1 年</span>
          <strong :class="returnClass(summary?.return1y)">{{ summaryPercent(summary?.return1y) }}</strong>
        </div>
        <div class="metric-block">
          <span>最大回撤</span>
          <strong class="return-down">{{ summary?.maxDrawdown == null ? '—' : formatDecimal(Math.abs(summary.maxDrawdown * 100)) + '%' }}</strong>
        </div>
        <div class="metric-block">
          <span>年化波动</span>
          <strong>{{ summaryPercent(summary?.volatility) }}</strong>
        </div>
      </div>

      <div class="hero-meta">
        <span>上架日期：{{ product?.listedTime?.slice(0, 10) || '-' }}</span>
        <span>投资期限：{{ horizon(product) }}</span>
        <span>适合人群：{{ product?.suitableCustomer || '以风险匹配结果为准' }}</span>
        <span>起购金额：{{ rule?.minBuyAmount ? `${formatMoney(rule.minBuyAmount)} 元` : '-' }}</span>
      </div>
    </el-card>

    <el-tabs v-model="activeTab" class="detail-tabs">
      <el-tab-pane label="组合概览" name="overview" />
      <el-tab-pane label="净值走势" name="nav" />
      <el-tab-pane label="收益表现" name="return" />
      <el-tab-pane label="持仓结构" name="holding" />
      <el-tab-pane label="调仓记录" name="rebalance" />
      <el-tab-pane label="策略说明" name="strategy" />
    </el-tabs>

    <el-row :gutter="16">
      <el-col :xl="17" :lg="24" :md="24" :sm="24" :xs="24">
        <template v-if="['overview', 'nav'].includes(activeTab)">
          <ChartCard title="组合净值走势" empty-text="暂无已披露的产品净值" description="产品净值曲线" source="/api/portfolio-products/{id}/charts.navLine" :option="navChartOption" :empty="navLine.length === 0" height="360" />
        </template>

        <template v-if="['overview', 'return'].includes(activeTab)">
          <el-row :gutter="16" class="section-row">
            <el-col :xl="12" :lg="12" :md="24" :sm="24" :xs="24">
              <ChartCard title="收益曲线" description="产品收益表现" source="/api/portfolio-products/{id}/charts.returnLine" :option="returnChartOption" :empty="returnLine.length === 0" height="320" />
            </el-col>
            <el-col :xl="12" :lg="12" :md="24" :sm="24" :xs="24">
              <el-card class="client-card" shadow="never">
                <template #header><div class="client-card__header"><span>风险收益指标</span><SourceTag source="/performance-summary" /></div></template>
                <div class="metric-grid">
                  <div>
                    <span>夏普比率</span>
                    <strong>{{ hasPerformance ? (formatDecimal(summary?.sharpeRatio)) : '暂无业绩' }}</strong>
                  </div>
                  <div>
                    <span>最大回撤</span>
                    <strong class="return-down">{{ summary?.maxDrawdown == null ? '—' : formatDecimal(Math.abs(summary.maxDrawdown * 100)) + '%' }}</strong>
                  </div>
                  <div>
                    <span>波动率</span>
                    <strong>{{ summaryPercent(summary?.volatility) }}</strong>
                  </div>
                  <div>
                    <span>近 6 月</span>
                    <strong :class="returnClass(summary?.return6m)">{{ summaryPercent(summary?.return6m) }}</strong>
                  </div>
                </div>
              </el-card>
            </el-col>
          </el-row>
        </template>

        <template v-if="['overview', 'holding'].includes(activeTab)">
          <el-row :gutter="16" class="section-row">
            <el-col :xl="12" :lg="12" :md="24" :sm="24" :xs="24">
              <ChartCard title="成分基金权重" description="组合成分基金目标权重" source="/api/portfolio-holdings" :option="holdingChartOption" :empty="holdingPie.length === 0" height="320" />
            </el-col>
            <el-col :xl="12" :lg="12" :md="24" :sm="24" :xs="24">
              <el-card class="client-card" shadow="never">
                <template #header><div class="client-card__header"><span>成分基金明细</span><SourceTag source="/api/portfolio-holdings" /></div></template>
                <el-table :data="holdings" stripe>
                  <el-table-column label="基金名称" min-width="150">
                    <template #default="{ row }">{{ cleanText(row.fundName) || row.fundCode || '-' }}</template>
                  </el-table-column>
                  <el-table-column label="基金类型" width="110">
                    <template #default="{ row }">{{ categoryDetail(row.fundType) || '-' }}</template>
                  </el-table-column>
                  <el-table-column label="目标权重" width="110">
                    <template #default="{ row }">{{ formatPercent(normalizeRatio(row.targetWeight)) }}</template>
                  </el-table-column>
                </el-table>
                <EmptyState v-if="holdings.length === 0" description="暂无成分基金" />
              </el-card>
            </el-col>
          </el-row>
        </template>

        <template v-if="['overview', 'strategy', 'rebalance'].includes(activeTab)">
          <el-row :gutter="16" class="section-row">
            <el-col :xl="12" :lg="12" :md="24" :sm="24" :xs="24">
              <el-card class="client-card" shadow="never">
                <template #header><div class="client-card__header"><span>策略说明与调仓摘要</span><SourceTag source="产品描述 + 组合图表聚合，调仓摘要为业务口径" mock /></div></template>
                <div class="strategy-text">
                  <p>{{ cleanText(product?.description) || '暂无策略说明。' }}</p>
                  <dl>
                    <dt>适合人群</dt>
                    <dd>{{ product?.suitableCustomer || '以风险匹配结果为准' }}</dd>
                    <dt>投资期限</dt>
                    <dd>{{ horizon(product) }}</dd>
                    <dt>最近调仓方向</dt>
                    <dd>{{ disclosures.find(d => d.disclosureType === 'REBALANCE_NOTICE')?.title || '暂无已披露的调仓通知' }}</dd>
                  </dl>
                </div>
              </el-card>
            </el-col>
            <el-col :xl="12" :lg="12" :md="24" :sm="24" :xs="24">
              <el-card class="client-card" shadow="never">
                <template #header>
                  <div class="client-card__header">
                    <span>最新披露</span>
                    <router-link to="/client/disclosures">查看全部</router-link>
                  </div>
                </template>
                <div class="notice-list">
                  <div v-for="item in disclosures" :key="item.disclosureId" class="notice-row" @click="router.push(`/client/disclosures/${item.disclosureId}`)">
                    <span>{{ cleanText(item.title) || '-' }}<small>{{ item.disclosureTypeLabel || '-' }}</small></span>
                    <em>{{ item.publishTime?.slice(0, 10) || item.createdAt?.slice(0, 10) || '-' }}</em>
                  </div>
                </div>
                <EmptyState v-if="disclosures.length === 0" description="暂无披露或调仓动态" />
              </el-card>
            </el-col>
          </el-row>
        </template>
      </el-col>

      <el-col :xl="7" :lg="24" :md="24" :sm="24" :xs="24">
        <el-card class="client-card side-card" shadow="never">
          <template #header><div class="client-card__header"><span>组合标签</span></div></template>
          <div class="tag-cloud">
            <el-tag v-for="tag in productTags" :key="tag" effect="light">{{ tag }}</el-tag>
            <span v-if="!productTags.length">暂无组合标签</span>
          </div>
        </el-card>

        <el-card class="client-card side-card" shadow="never">
          <template #header><div class="client-card__header"><span>购买信息</span><SourceTag source="/api/portfolio-products/{id}/rule" /></div></template>
          <div class="rule-list">
            <div><span>起购金额</span><strong>{{ rule?.minBuyAmount ? `${formatMoney(rule.minBuyAmount)} 元` : '-' }}</strong></div>
            <div><span>追加金额</span><strong>{{ rule?.minAppendAmount ? `${formatMoney(rule.minAppendAmount)} 元起` : '-' }}</strong></div>
            <div><span>最低赎回</span><strong>{{ rule?.minRedeemAmount ? `${formatMoney(rule.minRedeemAmount)} 元` : '-' }}</strong></div>
            <div><span>锁定期</span><strong>{{ rule?.lockPeriodDays ?? '-' }} 天</strong></div>
            <div><span>交易费率</span><strong>{{ rule?.feeRule || '-' }}</strong></div>
            <div><span>规则状态</span><StatusTag :value="rule?.status" /></div>
          </div>
        </el-card>

        <ChartCard
          title="大类资产配置"
          :description="product?.assetAllocations?.length ? '产品目标配置' : '由成分基金类型近似聚合'"
          source="产品配置与成分基金"
          :option="assetClassOption"
          :empty="assetClassData.length === 0"
          height="300"
        />
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { categoryDetail } from '../fund/fundDisplay'
import PageBack from '@/components/common/PageBack.vue'
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { horizon, portfolioPoints, portfolioPercent } from './productDisplay'
import ChartCard from '@/components/chart/ChartCard.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import StatusTag from '@/components/common/StatusTag.vue'
import ProductRiskBadge from '@/components/product/ProductRiskBadge.vue'
import {
  getPortfolioCharts,
  getClientProductDetail,
  getClientProductDisclosures,
  getClientProductRule,
  getPortfolioHoldings,
  getPortfolioPerformanceSummary,
} from '@/api/portfolio'
import { isWatched, toggleWatchItem } from '@/api/watchlist'
import { createPieOption } from '@/utils/chartOptions'
import { formatDecimal, assetClassText, assetTypeText, cleanText, formatMoney, formatPercent, normalizeRatio, toNumber } from '@/utils/format'
import type { DateValueItem, NameValueItem, PortfolioCharts, PortfolioHolding, PortfolioPerformanceSummary, PortfolioProductDetail, PortfolioProductRule, ProductDisclosure } from '@/types/portfolio'
import type { EChartsOption } from 'echarts'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const activeTab = ref('overview')
const favorite = ref(false)
const product = ref<PortfolioProductDetail | null>(null)
const summary = ref<PortfolioPerformanceSummary | null>(null)
const charts = ref<PortfolioCharts | null>(null)
const rule = ref<PortfolioProductRule | null>(null)
const disclosures = ref<ProductDisclosure[]>([])
const holdings = ref<PortfolioHolding[]>([])

const buyBlock = computed(() => {
  if (product.value?.status !== 'LISTED') return '产品未上架'
  if (product.value.formMetadata?.supportBuy === false) return '产品当前未开放申购'
  if (rule.value?.status !== 'ACTIVE') return '暂无生效的交易规则'
  return ''
})
const canBuy = computed(() => !loading.value && !buyBlock.value)
const productId = computed(() => Number(route.params.id))
const productName = computed(() => cleanText(product.value?.productName) || `组合 ${productId.value}`)
const navLine = computed<DateValueItem[]>(() => charts.value?.navLine || product.value?.performanceList?.map((item) => ({ date: item.performanceDate || '', value: item.nav })) || [])
const returnLine = computed<DateValueItem[]>(() => charts.value?.returnLine || product.value?.performanceList?.map((item) => ({ date: item.performanceDate || '', value: item.cumulativeReturn })) || [])
const hasPerformance = computed(() => Boolean(summary.value?.latestDate || summary.value?.latestNav || navLine.value.length))
const holdingPie = computed<NameValueItem[]>(() => {
  if (charts.value?.holdingWeightPie?.length) {
    return charts.value.holdingWeightPie.map((item) => ({
      name: cleanText(item.name) || '未命名',
      value: normalizeRatio(item.value),
    }))
  }
  return holdings.value.map((item) => ({ name: cleanText(item.fundName) || item.fundCode || '未命名', value: normalizeRatio(item.targetWeight) }))
})
const productTags = computed(() => (product.value?.productTags || '').split(/[,，、]/).filter(Boolean))
const assetClassData = computed<NameValueItem[]>(() => {
  if (product.value?.assetAllocations?.length) {
    return product.value.assetAllocations.map(a => ({name:assetTypeText(a.assetType),value:normalizeRatio(a.targetRatio)}))
  }
  const bucket = new Map<string, number>()
  holdings.value.forEach((item) => {
    const name = assetClassText(item.fundType)
    bucket.set(name, (bucket.get(name) || 0) + normalizeRatio(item.targetWeight))
  })
  return Array.from(bucket.entries()).map(([name, value]) => ({ name, value }))
})

const navChartOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 48, right: 24, top: 34, bottom: 42 },
  xAxis: { type: 'category', data: navLine.value.map((item) => item.date) },
  yAxis: { type: 'value', scale: true },
  color: ['#5931b5'],
  series: [{ name: '组合净值', type: 'line', smooth: true, areaStyle: { opacity: 0.1 }, data: navLine.value.map((item) => item.value ?? null) }],
}))

const returnChartOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 48, right: 24, top: 34, bottom: 42 },
  xAxis: { type: 'category', data: returnLine.value.map((item) => item.date) },
  yAxis: { type: 'value' },
  color: ['#10b981'],
  series: [{ name: '累计收益（%）', type: 'line', smooth: true, areaStyle: { opacity: 0.1 }, data: returnLine.value.map((item) => portfolioPoints(item.value)) }],
}))

const holdingChartOption = computed<EChartsOption>(() =>
  createPieOption(
    '成分基金权重',
    holdingPie.value.map((item) => ({ name: item.name, value: toNumber(item.value) })),
  ),
)

const assetClassOption = computed<EChartsOption>(() =>
  createPieOption(
    '大类资产',
    assetClassData.value.map((item) => ({ name: item.name, value: toNumber(item.value) })),
  ),
)

function returnClass(value?: number | null) {
  return !value ? '' : value > 0 ? 'return-up' : 'return-down'
}

function summaryPercent(value?: number | null) {
  return hasPerformance.value ? portfolioPercent(value) : '暂无业绩'
}

function goBuyConfirm() {
  if (!canBuy.value) return
  router.push({ path: '/client/suitability', query: { productId: String(productId.value) } })
}

async function toggleFavorite() {
  favorite.value = await toggleWatchItem('PORTFOLIO', productId.value)
  ElMessage.info(favorite.value ? '已加入关注' : '已取消关注')
}

function addCompare() {
  router.push({ path: '/client/product-compare', query: { productIds: String(productId.value) } })
}

let generation = 0
async function loadDetail() {
  if (!productId.value) return
  loading.value = true
  const id = productId.value
  const current = ++generation
  product.value = null
  holdings.value = []
  disclosures.value = []
  rule.value = charts.value = summary.value = null
  try {
    const watched = await isWatched('PORTFOLIO', id).catch(() => false)
    if (current !== generation) return
    favorite.value = watched
    const [detailRes, summaryRes, chartsRes, ruleRes, disclosureRes, holdingRes] = await Promise.all([
      getClientProductDetail(productId.value),
      getPortfolioPerformanceSummary(productId.value).catch(() => null),
      getPortfolioCharts(productId.value).catch(() => null),
      getClientProductRule(productId.value).catch(() => null),
      getClientProductDisclosures(productId.value, { pageNo: 1, pageSize: 5 }).catch(() => null),
      getPortfolioHoldings(productId.value).catch(() => null),
    ])
    if (current !== generation) return
    product.value = detailRes.data
    summary.value = summaryRes?.data || null
    charts.value = chartsRes?.data || null
    rule.value = ruleRes?.data || product.value?.rule || charts.value?.tradeRuleSummary || null
    disclosures.value = disclosureRes?.data?.records || []
    holdings.value = holdingRes?.data || product.value?.holdings || []
  } finally {
    if (current === generation) loading.value = false
  }
}

watch(() => route.params.id, loadDetail)
onMounted(loadDetail)
</script>

<style scoped>
.portfolio-detail-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.breadcrumb-row {
  display: flex;
  align-items: center;
  gap: 12px;
  color: #64748b;
}


.detail-hero,
.client-card {
  border: 0;
  box-shadow: none;
  background: #fff;
}

.hero-top,
.hero-main,
.title-line,
.hero-meta,
.client-card__header {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.hero-top {
  justify-content: space-between;
}

.title-line h1 {
  margin: 0;
  color: #211d32;
  font-size: 28px;
}

.title-line span,
.hero-main p,
.hero-meta {
  color: #64748b;
}

.hero-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
}

.hero-metrics {
  display: grid;
  grid-template-columns: 1.4fr repeat(5, minmax(0, 1fr));
  gap: 0;
  margin-top: 28px;
}

.metric-block {
  padding: 12px 24px;
  border-left: 1px solid #e5eaf2;
}

.metric-block:first-child {
  border-left: none;
  padding-left: 0;
}

.metric-block span,
.metric-block em {
  display: block;
  color: #64748b;
  font-size: 13px;
  font-style: normal;
}

.metric-block strong {
  display: block;
  margin: 8px 0;
  color: #211d32;
  font-size: 22px;
}

.metric-block--primary strong {
  font-size: 30px;
}

.hero-meta {
  margin-top: 20px;
}

.detail-tabs {
  padding: 0 8px;
}

.section-row {
  margin-top: 16px;
}

.client-card__header {
  justify-content: space-between;
  color: #211d32;
  font-weight: 800;
}

.client-card__header a,
.client-card__header a:visited {
  color: #5931b5;
  text-decoration: none;
}

.client-card__header a:hover {
  color: #472398;
}

.metric-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  column-gap: 16px;
}

.metric-grid div {
  padding: 12px 0;
  border-bottom: 1px solid #eef2f7;
}

.metric-grid span,
.metric-grid strong {
  display: block;
}

.metric-grid span {
  color: #64748b;
}

.metric-grid strong {
  margin-top: 12px;
  color: #211d32;
  font-size: 22px;
}

.return-up {
  color: #ef4444 !important;
}

.return-down {
  color: #10b981 !important;
}

.strategy-text {
  color: #64748b;
  line-height: 1.8;
}

.strategy-text dl {
  display: grid;
  grid-template-columns: 100px 1fr;
  gap: 12px 16px;
}

.strategy-text dt {
  color: #211d32;
  font-weight: 800;
}

.strategy-text dd {
  margin: 0;
}

.notice-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.notice-row {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 12px;
  border-bottom: 1px solid #eef2f7;
  cursor: pointer;
}

.notice-row span small {
  display: block;
  margin-top: 4px;
  color: #94a3b8;
  font-size: 12px;
}

.notice-row em {
  color: #94a3b8;
  font-style: normal;
}

.side-card {
  margin-bottom: 16px;
}

.tag-cloud {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
}

.source-inline {
  margin-top: 12px;
}

.rule-list {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.rule-list div {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 12px;
  border-bottom: 1px solid #eef2f7;
}

.rule-list span {
  color: #64748b;
}

.rule-list strong {
  color: #211d32;
}

@media (max-width: 1400px) {
  .hero-metrics {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 768px) {
  .hero-metrics,
  .metric-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .metric-block {
    border: 0;
    padding: 8px 0;
  }

  .metric-block strong,
  .metric-grid strong {
    font-size: 16px;
    overflow-wrap: anywhere;
  }
}
</style>
