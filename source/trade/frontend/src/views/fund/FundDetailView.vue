<template>
  <div class="client-page fund-detail-page" v-loading="loading">
    <div class="breadcrumb-row page-back-heading">
      <PageBack v-if="isOperator" @click="$router.back()" />
      <PageBack v-else @click="$router.push(route.path.startsWith('/client/') ? '/client/funds' : '/funds')" />
      <strong>基金详情</strong>
      <SourceTag source="/api/funds/{id}/analytics + /charts + /nav" />
    </div>

    <el-card class="detail-hero" shadow="never">
      <div class="hero-top">
        <div class="hero-main">
          <div class="hero-info">
            <el-tooltip :content="fundName" placement="top" :disabled="fundName.length <= 18">
              <h1 class="fund-title">{{ fundName }}</h1>
            </el-tooltip>
            <div class="title-line">
              <span>{{ fundCode }}</span>
              <ProductRiskBadge :value="fund?.riskLevel" />
              <el-tag effect="plain">{{ categoryDetail(fund?.fundType) || '基金' }}</el-tag>
            </div>
            <div class="tag-line">
              <el-tag v-for="tag in tags" :key="tag.tagCode || tag.tagName" effect="light" round>
                {{ cleanText(tag.tagName || tag.tagCode) }}
              </el-tag>
              <SourceTag v-if="dataSourceText" :source="dataSourceText" />
            </div>
          </div>
        </div>

        <div class="hero-actions" v-if="!isOperator">
          <el-button v-if="isClient" type="primary" size="large" @click="router.push('/portfolios')">查看投顾组合</el-button>
          <el-button size="large" plain :disabled="!fund || saving" @click="toggleFavorite">{{ favorite ? '取消关注' : '加入关注' }}</el-button>
          <el-button size="large" link type="primary" @click="addCompare">加入对比</el-button>
        </div>
      </div>

      <div class="hero-metrics">
        <div class="metric-block metric-block--primary">
          <span>最新净值（{{ latestNavDate }}）</span>
          <strong>{{ latestNavValue }}</strong>
          <em :class="returnClass(latestNav?.dailyGrowthRate)">日涨跌 {{ formatPercent(latestNav?.dailyGrowthRate) }}</em>
        </div>
        <div class="metric-block">
          <span>累计净值</span>
          <strong>{{ latestNav?.accumulatedNav ? formatDecimal(latestNav.accumulatedNav) : '-' }}</strong>
        </div>
        <div class="metric-block">
          <span>近 1 月</span>
          <strong :class="returnClass(returnMetrics?.return1m)">{{ formatPercent(returnMetrics?.return1m) }}</strong>
        </div>
        <div class="metric-block">
          <span>近 3 月</span>
          <strong :class="returnClass(returnMetrics?.return3m)">{{ formatPercent(returnMetrics?.return3m) }}</strong>
        </div>
        <div class="metric-block">
          <span>近 1 年</span>
          <strong :class="returnClass(returnMetrics?.return1y)">{{ formatPercent(returnMetrics?.return1y) }}</strong>
        </div>
        <div class="metric-block">
          <span>成立以来</span>
          <strong :class="returnClass(returnMetrics?.returnSinceInception)">{{ formatPercent(returnMetrics?.returnSinceInception) }}</strong>
        </div>
      </div>
    </el-card>

    <el-tabs v-model="activeTab" class="detail-tabs">
      <el-tab-pane label="基金概览" name="overview" />
      <el-tab-pane label="风格画像" name="style" />
      <el-tab-pane label="净值走势" name="nav" />
      <el-tab-pane label="收益表现" name="return" />
      <el-tab-pane label="风险指标" name="risk" />
      <el-tab-pane label="持仓分析" name="holding" />
      <el-tab-pane label="行业配置" name="industry" />
      <el-tab-pane label="基金经理" name="manager" />
    </el-tabs>

    <el-row :gutter="16">
      <el-col :xl="17" :lg="24" :md="24" :sm="24" :xs="24">
        <template v-if="['overview', 'nav'].includes(activeTab)">
          <ChartCard title="净值走势" description="单位净值与累计净值" source="/api/funds/{id}/nav" :option="navChartOption" :empty="navSeries.length === 0" height="360" />
        </template>

        <template v-if="['overview', 'return', 'risk'].includes(activeTab)">
          <el-row :gutter="16" class="section-row">
            <el-col :xl="12" :lg="12" :md="24" :sm="24" :xs="24">
              <el-card class="client-card" shadow="never">
                <template #header><div class="client-card__header"><span>收益表现</span><SourceTag source="/api/funds/{id}/analytics.returnMetrics" /></div></template>
                <div class="metric-grid">
                  <div v-for="item in returnMetricCards" :key="item.label">
                    <span>{{ item.label }}</span>
                    <strong :class="returnClass(item.value)">{{ formatPercent(item.value) }}</strong>
                  </div>
                </div>
              </el-card>
            </el-col>
            <el-col :xl="12" :lg="12" :md="24" :sm="24" :xs="24">
              <el-card class="client-card" shadow="never">
                <template #header><div class="client-card__header"><span>风险收益指标</span><SourceTag source="/api/funds/{id}/analytics.riskMetrics" /></div></template>
                <div class="metric-grid">
                  <div>
                    <span>波动率</span>
                    <strong>{{ formatPercent(riskMetrics?.volatility) }}</strong>
                  </div>
                  <div>
                    <span>最大回撤</span>
                    <strong class="return-down">{{ riskMetrics?.maxDrawdown == null ? '—' : formatDecimal(Math.abs(riskMetrics.maxDrawdown)) + '%' }}</strong>
                  </div>
                  <div>
                    <span>夏普比率</span>
                    <strong>{{ riskMetrics?.sharpeRatio ?? '-' }}</strong>
                  </div>
                  <div>
                    <span>Beta</span>
                    <strong>{{ riskMetrics?.beta ?? '-' }}</strong>
                  </div>
                </div>
              </el-card>
            </el-col>
          </el-row>
        </template>

        <template v-if="['overview', 'style'].includes(activeTab)">
          <el-row :gutter="16" class="section-row">
            <el-col :xl="12" :lg="12" :md="24" :sm="24" :xs="24">
              <ChartCard
                title="风格画像"
                description="动量、均衡与稳健评分，当前未计算价值及进取维度"
                source="/api/funds/{id}/style-profile"
                :option="styleRadarOption"
                :empty="!hasStyleScores"
                height="320"
              />
            </el-col>
            <el-col :xl="12" :lg="12" :md="24" :sm="24" :xs="24">
              <el-card class="client-card style-profile-card" shadow="never">
                <template #header><div class="client-card__header"><span>均衡评分与同类排名</span><SourceTag source="/api/funds/{id}/style-profile" /></div></template>
                <div class="style-summary">
                  <div>
                    <span>主要风格</span>
                    <strong>{{ styleData.primaryStyle ? styleNameText(styleData.primaryStyle) : '—' }}</strong>
                  </div>
                  <div>
                    <span>次要风格</span>
                    <strong>{{ styleData.secondaryStyle ? styleNameText(styleData.secondaryStyle) : '—' }}</strong>
                  </div>
                  <div>
                    <span>均衡得分</span>
                    <strong>{{ formatProfileScore(styleData.comprehensiveScore) }}</strong>
                  </div>
                  <div>
                    <span>同类排名</span>
                    <strong>{{ styleData.peerRanking ?? '—' }}</strong>
                  </div>
                </div>
                <div class="style-notes">
                  <p v-if="styleData.strengthText"><b>主要优势</b>{{ cleanText(styleData.strengthText) }}</p>
                  <p v-if="styleData.riskText"><b>主要风险</b>{{ cleanText(styleData.riskText) }}</p>
                </div>
              </el-card>
            </el-col>
          </el-row>
        </template>

        <template v-if="['overview', 'holding', 'industry'].includes(activeTab)">
          <el-row :gutter="16" class="section-row">
            <el-col :xl="12" :lg="12" :md="24" :sm="24" :xs="24">
              <ChartCard
                title="持仓分析"
                description="前十大持仓占比"
                :source="holdingSource"
                :option="holdingChartOption"
                :empty="holdingPieData.length === 0"
                height="320"
              />
              <SourceTag v-if="isMockSource(holdingSource)" :source="holdingSource" mock class="source-inline" />
            </el-col>
            <el-col :xl="12" :lg="12" :md="24" :sm="24" :xs="24">
              <ChartCard
                title="行业配置"
                description="行业占净值比"
                :source="industrySource"
                :option="industryChartOption"
                :empty="industryPieData.length === 0"
                height="320"
              />
              <SourceTag v-if="isMockSource(industrySource)" :source="industrySource" mock class="source-inline" />
            </el-col>
          </el-row>
        </template>

        <template v-if="activeTab === 'manager' || activeTab === 'overview'">
          <el-row :gutter="16" class="section-row">
            <el-col :xl="10" :lg="12" :md="24" :sm="24" :xs="24">
              <el-card class="client-card manager-card" shadow="never">
                <template #header><div class="client-card__header"><span>基金经理</span><SourceTag source="/api/funds/{id}/analytics.managers" /></div></template>
                <p v-if="!managers.length">暂无基金经理资料</p>
                <div v-for="manager in managers" :key="manager.managerId" class="manager-row">
                  <div>
                    <strong>{{ cleanText(manager.managerName) || '-' }}</strong>
                    <span v-if="manager.experienceYears != null || manager.education">{{ [manager.experienceYears != null ? '从业 ' + manager.experienceYears + ' 年' : '', cleanText(manager.education)].filter(Boolean).join(' · ') }}</span>
                    <p>{{ cleanText(manager.description || manager.profile || manager.introduction) }}</p>
                  </div>
                </div>
              </el-card>
            </el-col>
            <el-col :xl="14" :lg="12" :md="24" :sm="24" :xs="24">
              <el-card class="client-card" shadow="never">
                <template #header><div class="client-card__header"><span>最新公告</span><SourceTag source="/api/funds/{id}/analytics.announcements" /></div></template>
                <div class="notice-list">
                  <p v-if="!announcements.length">暂无公告</p>
                  <div v-for="item in announcements" :key="item.announcementId ?? ('id' in item ? item.id : undefined) ?? item.title" class="notice-row">
                    <span>{{ cleanText(item.title) || '-' }}</span>
                    <em>{{ item.publishTime?.slice(0, 10) || '-' }}</em>
                  </div>
                </div>
              </el-card>
            </el-col>
          </el-row>
        </template>
      </el-col>

      <el-col :xl="7" :lg="24" :md="24" :sm="24" :xs="24">
        <el-card class="client-card side-card" shadow="never">
          <template #header><div class="client-card__header"><span>基金标签</span></div></template>
          <div class="tag-cloud">
            <el-tag v-for="tag in tags" :key="tag.tagCode || tag.tagName" effect="light">{{ cleanText(tag.tagName || tag.tagCode) }}</el-tag>
            <span v-if="!tags.length">暂无标签</span>
          </div>
          <h3>风险匹配</h3>
          <p>{{ riskMatch(fund?.riskLevel) }}</p>
          <p v-if="isClient">交易按投顾组合办理，实际适当性以组合测评结果为准。</p>
        </el-card>

        <el-card class="client-card side-card" shadow="never">
          <template #header><div class="client-card__header"><span>基金公司</span><SourceTag source="/api/funds/{id}/analytics.company" /></div></template>
          <strong>{{ cleanText(company?.companyName || fund?.companyName) || '—' }}</strong>
          <p>{{ cleanText(company?.description) }}</p>
          <div class="company-meta">
            <span>成立日期：{{ company?.establishDate || '—' }}</span>
            <span>样本基金合计规模：{{ company?.manageScale == null ? '—' : formatMoney(company.manageScale) + ' 亿' }}</span>
          </div>
        </el-card>

        <el-card class="client-card side-card" shadow="never">
          <template #header><div class="client-card__header"><span>相似基金推荐</span><SourceTag source="/api/funds" /></div></template>
          <div class="similar-list">
            <div v-for="item in similarFunds" :key="item.fundId" class="similar-row" @click="$router.push(`${route.path.startsWith('/client') ? '/client' : isOperator ? '/operation' : ''}/funds/${item.fundId}`)">
              <span>{{ cleanText(item.fundName) }}</span>
              <em>{{ item.fundCode }}</em>
            </div>
          </div>
          <EmptyState v-if="similarFunds.length === 0" description="暂无相似基金" />
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { categoryDetail, category, rememberFund, riskMatch } from './fundDisplay'
import ChartCard from '@/components/chart/ChartCard.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import ProductRiskBadge from '@/components/product/ProductRiskBadge.vue'
import { getFundStyleProfile } from '@/api/factor'
import { getFundAnalytics, getFunds } from '@/api/fund'
import { isWatched, toggleWatchItem } from '@/api/watchlist'
import { createPieOption } from '@/utils/chartOptions'
import { formatDate, formatDecimal, cleanText, formatMoney, formatPercent, normalizeRatio, styleNameText, toNumber } from '@/utils/format'
import type { FundAnalytics, FundListItem } from '@/types/fund'
import type { FundStyleProfile } from '@/types/operation'
import type { EChartsOption } from 'echarts'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const activeTab = ref('overview')
const favorite = ref(false)
const analytics = ref<FundAnalytics | null>(null)
const user = useUserStore()
const isOperator = computed(() => route.path.startsWith('/operation/'))
const isClient = computed(() => route.path.startsWith('/client/'))
const saving = ref(false)
const similarFunds = ref<FundListItem[]>([])
const styleProfile = ref<FundStyleProfile | null>(null)

const fundId = computed(() => Number(route.params.id))
const fund = computed(() => analytics.value?.fund || null)
const company = computed(() => analytics.value?.company)
const managers = computed(() => analytics.value?.managers || [])
const tags = computed(() => (analytics.value?.tags || []).filter(tag =>
  cleanText(tag.tagName || tag.tagCode) !== categoryDetail(fund.value?.fundType)))
const latestNav = computed(() => analytics.value?.latestNav || null)
const returnMetrics = computed(() => analytics.value?.returnMetrics || null)
const riskMetrics = computed(() => analytics.value?.riskMetrics || null)
const announcements = computed(() => analytics.value?.announcements || [])
const navSeries = computed(() => analytics.value?.navSeries || [])
const fundName = computed(() => cleanText(fund.value?.fundName) || `基金 ${fundId.value}`)
const fundCode = computed(() => fund.value?.fundCode || '-')
const latestNavDate = computed(() => formatDate(latestNav.value?.navDate))
const latestNavValue = computed(() => (latestNav.value?.nav ? formatDecimal(latestNav.value.nav) : '-'))
const dataSourceText = computed(() => analytics.value?.dataSource?.nav || analytics.value?.dataSource?.fund || '')
const holdingSource = computed(() => analytics.value?.dataSource?.holdings)
const industrySource = computed(() => analytics.value?.dataSource?.industryAllocation)
const holdingPieData = computed(() => (analytics.value?.holdings || [])
  .filter(item => item.ratio != null)
  .map(item => ({ name: cleanText(item.holdingName) || item.holdingCode || '未命名', value: normalizeRatio(item.ratio) }))
  .sort((a, b) => b.value - a.value).slice(0, 10))

const industryPieData = computed(() => (analytics.value?.industryAllocation || [])
  .filter(item => item.ratio != null)
  .map(item => ({ name: cleanText(item.industryName) || '未分类', value: normalizeRatio(item.ratio) })))

const returnMetricCards = computed(() => [
  { label: '近 1 周', value: returnMetrics.value?.return1w },
  { label: '近 1 月', value: returnMetrics.value?.return1m },
  { label: '近 3 月', value: returnMetrics.value?.return3m },
  { label: '近 6 月', value: returnMetrics.value?.return6m },
  { label: '近 1 年', value: returnMetrics.value?.return1y },
  { label: '成立以来', value: returnMetrics.value?.returnSinceInception },
])

const styleData = computed<FundStyleProfile>(() => styleProfile.value ?? {})
const hasStyleScores = computed(() => {
  const s = styleData.value
  return [s.growthScore, s.balancedScore, s.defensiveScore].every(value => value != null)
})

const styleLabels = ['动量', '均衡', '稳健']
const styleScores = computed(() => [
  toNumber(styleData.value.growthScore),
  toNumber(styleData.value.balancedScore),
  toNumber(styleData.value.defensiveScore),
])

const styleRadarOption = computed<EChartsOption>(() => ({
  tooltip: {
    trigger: 'item',
    formatter: (params: any) => {
      const values = params.value || []
      return [`<strong>${params.name || '风格画像'}</strong>`, ...styleLabels.map((label, index) => `${label}：${toNumber(values[index])} 分`)].join('<br/>')
    },
  },
  radar: {
    center: ['50%', '52%'],
    radius: '72%',
    shape: 'polygon',
    splitNumber: 5,
    indicator: styleLabels.map((name) => ({ name, max: 100 })),
    axisName: { color: '#334155', fontSize: 13, fontWeight: 700 },
    axisLine: { lineStyle: { color: 'rgba(37, 99, 235, 0.28)' } },
    splitLine: { lineStyle: { color: 'rgba(148, 163, 184, 0.35)' } },
    splitArea: { areaStyle: { color: ['rgba(248, 250, 252, 0.82)', 'rgba(239, 246, 255, 0.72)'] } },
  },
  color: ['#5931b5'],
  series: [
    {
      type: 'radar',
      symbol: 'circle',
      symbolSize: 8,
      lineStyle: { width: 3, color: '#5931b5' },
      itemStyle: { color: '#472398', borderColor: '#fff', borderWidth: 2 },
      areaStyle: { color: 'rgba(37, 99, 235, 0.28)' },
      data: [{ value: styleScores.value, name: styleData.value.fundName || '风格画像' }],
    },
  ],
}))

const navChartOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  legend: { top: 0, data: ['单位净值', '累计净值'] },
  grid: { left: 46, right: 22, top: 42, bottom: 42 },
  xAxis: { type: 'category', data: navSeries.value.map((item) => item.navDate) },
  yAxis: { type: 'value', scale: true },
  color: ['#5931b5', '#10b981'],
  series: [
    { name: '单位净值', type: 'line', smooth: false, data: navSeries.value.map((item) => item.nav ?? null), areaStyle: { opacity: 0.08 } },
    { name: '累计净值', type: 'line', smooth: false, data: navSeries.value.map((item) => item.accumulatedNav ?? null) },
  ],
}))

const holdingChartOption = computed<EChartsOption>(() => createPieOption('前十大持仓', holdingPieData.value))

const industryChartOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 80, right: 24, top: 20, bottom: 24 },
  xAxis: { type: 'value' },
  yAxis: { type: 'category', data: industryPieData.value.map((item) => item.name) },
  series: [{ type: 'bar', data: industryPieData.value.map((item) => item.value), itemStyle: { color: '#5931b5' } }],
}))

function returnClass(value?: number | null) {
  return !value ? '' : value > 0 ? 'return-up' : 'return-down'
}

function formatProfileScore(value?: number | string | null) {
  return value === null || value === undefined ? '-' : formatDecimal(value)
}

function isMockSource(source?: string | null) {
  return /mock|模拟|MOCK/i.test(source || '')
}

async function toggleFavorite() {
  if (!fund.value || saving.value) return
  const id = fundId.value
  saving.value = true
  try {
    const next = await toggleWatchItem('FUND', id)
    if (id !== fundId.value) return
    favorite.value = next
    ElMessage.info(next ? '已加入关注' : '已取消关注')
  } finally { saving.value = false }
}

function addCompare() {
  router.push({ path: isClient.value ? '/client/product-compare' : '/product-compare', query: { fundIds: String(fundId.value) } })
}

let version = 0
async function loadDetail() {
  const id = fundId.value
  const current = ++version
  loading.value = true
  favorite.value = false
  analytics.value = null
  styleProfile.value = null
  similarFunds.value = []
  try {
    if (!id) return
    const [result, style, watched] = await Promise.all([
      getFundAnalytics(id, { days: 365 }),
      getFundStyleProfile(id).catch(() => null),
      isOperator.value ? false : isWatched('FUND', id).catch(() => false),
    ])
    if (current !== version) return
    analytics.value = result.data
    favorite.value = watched
    styleProfile.value = style?.data ?? null
    if (!result.data.fund) return
    rememberFund(user.userId, result.data.fund)
    if (!result.data.fund.fundType) return
    const similar = await getFunds({ pageNo: 1, pageSize: 5, fundType: category(result.data.fund.fundType) }).catch(() => null)
    if (current === version) similarFunds.value = (similar?.data?.records || []).filter(item => item.fundId !== id).slice(0, 4)
  } finally {
    if (current === version) loading.value = false
  }
}

watch(fundId, loadDetail, { immediate: true })
</script>

<style scoped>
.fund-detail-page {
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
.tag-line,
.client-card__header {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.hero-top {
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px 28px;
}

.hero-main {
  flex: 1 1 520px;
  align-items: flex-start;
  min-width: 0;
}

.hero-info {
  display: flex;
  flex: 1 1 360px;
  min-width: 0;
  flex-direction: column;
  gap: 8px;
}

.fund-title {
  margin: 0;
  max-width: 100%;
  overflow: hidden;
  color: #211d32;
  font-size: 28px;
  line-height: 1.25;
  text-overflow: ellipsis;
  word-break: break-word;
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.title-line span {
  color: #64748b;
  font-weight: 800;
}

.hero-actions {
  display: flex;
  flex: 0 1 auto;
  justify-content: flex-start;
  align-items: center;
  gap: 12px;
  max-width: 100%;
  flex-wrap: wrap;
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
  color: #ef4444;
  font-size: 30px;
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

.metric-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  column-gap: 16px;
}

.metric-grid div {
  padding: 12px 0;
  border-bottom: 1px solid #eef2f7;
}

.metric-grid span {
  display: block;
  color: #64748b;
}

.metric-grid strong {
  display: block;
  margin-top: 12px;
  color: #211d32;
  font-size: 20px;
}

.style-summary {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  column-gap: 16px;
}

.style-summary div {
  padding: 12px 0;
  border-bottom: 1px solid #eef2f7;
}

.style-summary span,
.style-notes b {
  display: block;
  color: #64748b;
  font-size: 13px;
}

.style-summary strong {
  display: block;
  margin-top: 12px;
  color: #211d32;
  font-size: 22px;
}

.style-notes {
  display: grid;
  gap: 12px;
  margin-top: 16px;
}

.style-notes p {
  margin: 0;
  color: #334155;
  line-height: 1.7;
}

.return-up {
  color: #ef4444 !important;
}

.return-down {
  color: #10b981 !important;
}

.source-inline {
  margin-top: 12px;
}

.manager-row {
  display: flex;
  gap: 16px;
}

.manager-row strong,
.manager-row span {
  display: block;
}

.manager-row span {
  margin-top: 4px;
  color: #64748b;
}

.manager-row p,
.side-card p {
  color: #64748b;
  line-height: 1.8;
}

.notice-list,
.similar-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.notice-row,
.similar-row {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 12px;
  border-bottom: 1px solid #eef2f7;
  color: #211d32;
}

.notice-row em,
.similar-row em {
  color: #94a3b8;
  font-style: normal;
  white-space: nowrap;
}

.tag-cloud {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
}

.fit-list {
  margin: 12px 0 16px;
  padding-left: 18px;
  color: #64748b;
  line-height: 1.9;
}

.company-meta {
  display: flex;
  flex-direction: column;
  gap: 8px;
  color: #64748b;
}

.side-card {
  margin-bottom: 16px;
}

.similar-row {
  cursor: pointer;
}

@media (max-width: 1400px) {
  .hero-main {
    flex-basis: 100%;
  }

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
