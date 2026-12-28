<template>
  <div class="client-flow-page" v-loading="loading">
    <div class="flow-title-row">
      <div>
        <div class="page-back-heading">
          <PageBack @click="$router.push('/client/positions')" />
          <h1>持仓详情</h1>
        </div>
        <p>{{ detail?.overview.productName || '投顾组合' }} · {{ detail?.overview.productCode || positionId }}</p>
      </div>
      <div class="detail-actions">
        <el-button type="primary" :icon="Plus" @click="goBuy">追加投资</el-button>
        <el-button :icon="Minus" @click="goRedeem">发起赎回</el-button>
      </div>
    </div>

    <el-card class="flow-card position-hero" shadow="never">
      <div>
        <span class="hero-label">{{ detail?.overview.riskLevelLabel }}</span>
        <h2>{{ cleanText(detail?.overview.productName) || '投顾组合' }}</h2>
        <p>{{ formatDateTimeMinute(detail?.overview.startTime) }} 起持有</p>
      </div>
      <div class="hero-metric">
        <span>当前市值</span>
        <strong>{{ money(detail?.overview.marketValue) }}</strong>
      </div>
      <div class="hero-metric">
        <span>累计收益</span>
        <strong :class="(detail?.overview.accumulatedIncome || 0) >= 0 ? 'return-up' : 'return-down'">{{ money(detail?.overview.accumulatedIncome) }}</strong>
      </div>
      <div class="hero-metric">
        <span>收益率</span>
        <strong :class="(detail?.overview.returnRate || 0) >= 0 ? 'return-up' : 'return-down'">{{ formatPercent(detail?.overview.returnRate) }}</strong>
      </div>
    </el-card>

    <el-row :gutter="16">
      <el-col :xl="4" :lg="8" :md="12" :sm="24">
        <MetricCard title="当前市值（元）" :value="formatMoney(detail?.overview.marketValue)" subtitle="最新资产快照" :icon="Wallet" />
      </el-col>
      <el-col :xl="4" :lg="8" :md="12" :sm="24">
        <MetricCard title="累计收益（元）" :value="formatMoney(detail?.overview.accumulatedIncome)" subtitle="持仓累计收益" :trend="(detail?.overview.accumulatedIncome || 0) >= 0 ? 'up' : 'down'" :icon="TrendCharts" icon-bg="rgba(16, 185, 129, 0.12)" icon-color="#10b981" />
      </el-col>
      <el-col :xl="4" :lg="8" :md="12" :sm="24">
        <MetricCard title="最近估值日收益（元）" :value="formatMoney(detail?.overview.todayIncome)" subtitle="按账户估值日期" :trend="(detail?.overview.todayIncome || 0) >= 0 ? 'up' : 'down'" :icon="Coin" icon-bg="rgba(245, 158, 11, 0.12)" icon-color="#d97706" />
      </el-col>
      <el-col :xl="4" :lg="8" :md="12" :sm="24">
        <MetricCard title="持有份额" :value="units(detail?.overview.holdingShare)" subtitle="按产品净值折算" :icon="Tickets" />
      </el-col>
      <el-col :xl="4" :lg="8" :md="12" :sm="24">
        <MetricCard title="成本金额（元）" :value="formatMoney(detail?.overview.costAmount)" subtitle="持仓成本口径" :icon="Money" />
      </el-col>
      <el-col :xl="4" :lg="8" :md="12" :sm="24">
        <MetricCard title="可用份额" :value="units(detail?.overview.availableShare)" subtitle="可发起赎回份额" :icon="CircleCheck" />
      </el-col>
    </el-row>

    <el-card shadow="never" class="flow-card">
      <div class="balance-line"><span>账户 {{ detail?.overview.accountId }}</span>
        <span>可用资金 <b>{{ money(detail?.overview.availableCash) }}</b></span>
        <span>冻结本金 <b>{{ money(detail?.overview.frozenAmount) }}</b></span>
        <span>在途赎回 <b>{{ units(detail?.overview.redeemingShare) }} 份</b></span>
      </div>
    </el-card>
    <section v-if="detail && curve.length < 2" class="snapshot-note">
      <strong>持仓收益走势</strong>
      <p v-if="curve.length">
        仅有 {{ curve[0].date }} 一条估值记录，日收益 {{ money(curve[0].dailyIncome) }}，积累两个估值日后展示走势。
      </p>
      <p v-else>暂无持仓估值记录，积累两个估值日后展示走势。</p>
    </section>
    <el-row v-else-if="curve.length >= 2" :gutter="16">
      <el-col :xl="15" :lg="15" :md="24">
        <ChartCard title="持仓收益走势" :description="`${curve[0].date} 至 ${curve[curve.length - 1].date}，共 ${curve.length} 个估值日`" :option="trendOption" height="360" />
      </el-col>
      <el-col :xl="9" :lg="9" :md="24">
        <ChartCard title="日收益变化" description="按账户估值日列示（元）" :option="dailyIncomeOption" height="360" />
      </el-col>
    </el-row>

    <div class="flow-grid-2">
      <div class="client-flow-page">
        <el-row :gutter="16">
          <el-col :xl="9" :lg="24" :md="24">
            <ChartCard title="成分基金占比" description="占已列成分基金市值合计的比例" :option="componentOption" :empty="!componentFunds.some(fund => fund.marketValue > 0)" empty-text="暂无成分基金持仓市值" height="330" />
          </el-col>
          <el-col :xl="15" :lg="24" :md="24">
            <el-card class="flow-card" shadow="never">
              <template #header><div class="flow-card__header"><span>成分基金</span></div></template>
              <el-table :data="componentFunds" stripe>
                <el-table-column label="基金名称" min-width="190">
                  <template #default="{ row }"><strong>{{ cleanText(row.fundName) }}</strong><p class="flow-muted">{{ row.fundCode }}</p></template>
                </el-table-column>
                <el-table-column label="类型" prop="fundTypeLabel" width="100" />
                <el-table-column label="当前权重" width="110"><template #default="{ row }">{{ formatPercent(row.currentWeight) }}</template></el-table-column>
                <el-table-column label="目标权重" width="110"><template #default="{ row }">{{ formatPercent(row.targetWeight) }}</template></el-table-column>
                <el-table-column label="持仓市值" width="130"><template #default="{ row }">{{ money(row.marketValue) }}</template></el-table-column>
                <el-table-column label="收益贡献" width="130"><template #default="{ row }"><strong :class="row.incomeContribution >= 0 ? 'return-up' : 'return-down'">{{ money(row.incomeContribution) }}</strong></template></el-table-column>
              </el-table>
            </el-card>
          </el-col>
        </el-row>

        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>历史交易</span><router-link to="/client/orders">查看全部委托</router-link></div></template>
          <el-table :data="historyTrades" stripe>
            <el-table-column label="委托编号" min-width="170">
              <template #default="{ row }"><el-button link type="primary" @click="$router.push(`/client/orders/${row.orderId}`)">{{ row.orderNo }}</el-button></template>
            </el-table-column>
            <el-table-column label="交易类型" prop="tradeTypeLabel" width="110" />
            <el-table-column label="申请金额" width="130"><template #default="{ row }">{{ money(row.amount) }}</template></el-table-column>
            <el-table-column label="确认金额" width="130"><template #default="{ row }">{{ money(row.confirmedAmount) }}</template></el-table-column>
            <el-table-column label="状态" width="120"><template #default="{ row }"><el-tag effect="light">{{ row.statusLabel }}</el-tag></template></el-table-column>
            <el-table-column label="交易时间" width="170"><template #default="{ row }">{{ formatDateTimeMinute(row.tradeTime) }}</template></el-table-column>
          </el-table>
        </el-card>

        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>相关费用</span><router-link to="/client/fees">费用明细</router-link></div></template>
          <el-table :data="fees" stripe>
            <el-table-column label="费用编号" prop="feeNo" min-width="160" show-overflow-tooltip />
            <el-table-column label="费用类型" prop="feeTypeLabel" width="120" />
            <el-table-column label="费用金额" width="130"><template #default="{ row }">{{ money(row.feeAmount) }}</template></el-table-column>
            <el-table-column label="状态" prop="statusLabel" width="110" />
            <el-table-column label="扣收日期" width="130"><template #default="{ row }">{{ formatDate(row.chargeDate) }}</template></el-table-column>
            <el-table-column label="说明" min-width="220" show-overflow-tooltip>
              <template #default="{ row }">{{ toChineseBusinessText(row.description, '-') }}</template>
            </el-table-column>
          </el-table>
          <div class="fee-total">费用合计：<strong>{{ money(feeTotal) }}</strong></div>
        </el-card>
      </div>

      <div class="flow-side">
        <ChartCard title="大类资产配置" description="按成分基金市值合计计算，不含账户现金" :option="allocationOption" :empty="!assetAllocation.some(asset => asset.amount > 0)" empty-text="暂无持仓市值" height="310" />

        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>配置明细</span></div></template>
          <div class="allocation-list">
            <div v-for="item in assetAllocation" :key="item.assetType">
              <span>{{ item.assetTypeLabel }}</span>
              <strong>{{ formatPercent(item.ratio) }}</strong>
              <em>{{ money(item.amount) }}</em>
            </div>
          </div>
        </el-card>

        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>披露与报告</span></div></template>
          <div class="link-list">
            <button v-if="disclosureReport.latestDisclosure" @click="openPath(disclosureReport.latestDisclosure.path)">
              <strong>最新产品公告</strong>
              <span>{{ cleanText(disclosureReport.latestDisclosure.title) }} · {{ formatDate(disclosureReport.latestDisclosure.publishTime) }}</span>
            </button>
            <button v-if="disclosureReport.latestMonthlyReport" @click="openPath(disclosureReport.latestMonthlyReport.path)">
              <strong>月度报告</strong>
              <span>{{ cleanText(disclosureReport.latestMonthlyReport.title) }} · {{ formatDate(disclosureReport.latestMonthlyReport.publishTime) }}</span>
            </button>
            <button v-if="disclosureReport.latestQuarterlyReport" @click="openPath(disclosureReport.latestQuarterlyReport.path)">
              <strong>季度报告</strong>
              <span>{{ cleanText(disclosureReport.latestQuarterlyReport.title) }} · {{ formatDate(disclosureReport.latestQuarterlyReport.publishTime) }}</span>
            </button>
          </div>
          <div v-if="disclosureReport.riskNotices.length" class="risk-notices">
            <strong>风险提示</strong>
            <p v-for="notice in disclosureReport.riskNotices" :key="notice">{{ toChineseBusinessText(notice, '风险提示待补充。') }}</p>
          </div>
          <EmptyState v-if="!hasDisclosureLinks" description="暂无披露或报告" />
        </el-card>

        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>风险信息</span></div></template>
          <div class="risk-grid">
            <div><span>产品风险等级</span><el-tag :type="riskType(risk.productRiskLevel)" effect="light">{{ risk.productRiskLevelLabel || '-' }}</el-tag></div>
            <div><span>客户风险等级</span><el-tag :type="riskType(risk.customerRiskLevel)" effect="light">{{ risk.customerRiskLevelLabel || '-' }}</el-tag></div>
            <div><span>最大回撤</span><strong>{{ formatPercent(risk.maxDrawdown) }}</strong></div>
            <div><span>波动率</span><strong>{{ formatPercent(risk.volatility) }}</strong></div>
            <div><span>集中度</span><strong>{{ formatPercent(risk.concentration) }}</strong></div>
          </div>
          <div class="risk-tips">
            <p v-for="tip in risk.riskTips" :key="tip">{{ toChineseBusinessText(tip, '风险说明待补充。') }}</p>
          </div>
        </el-card>

        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>持仓操作</span></div></template>
          <div class="action-grid">
            <el-button type="primary" :icon="Plus" @click="goBuy">追加投资</el-button>
            <el-button :icon="Minus" @click="goRedeem">发起赎回</el-button>
            <el-button :icon="Tickets" @click="$router.push('/client/orders')">查看委托</el-button>
            <el-button :icon="Document" @click="$router.push('/client/disclosures')">查看披露</el-button>
            <el-button :icon="Files" @click="$router.push('/client/reports')">查看投资报告</el-button>
          </div>
        </el-card>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { units } from '@/utils/clientTrade'
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { CircleCheck, Coin, Document, Files, Minus, Money, Plus, Tickets, TrendCharts, Wallet } from '@element-plus/icons-vue'
import ChartCard from '@/components/chart/ChartCard.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import MetricCard from '@/components/common/MetricCard.vue'
import { getClientPositionDetail } from '@/api/clientC2'
import { useClientRefresh } from './useClientRefresh'
import { positionCurve } from '@/utils/positionCurve'
import { createPieOption } from '@/utils/chartOptions'
import { cleanText, formatDate, formatDateTimeMinute, formatMoney, formatPercent, riskType, toChineseBusinessText, toNumber } from '@/utils/format'
import { getQueryNumber } from '@/utils/clientFlow'
import type { ClientPositionDetail } from '@/types/clientC2'
import type { EChartsOption } from 'echarts'

const route = useRoute()
const router = useRouter()
const positionId = computed(() => getQueryNumber(route.params.id, 1))
const loading = ref(false)
const detail = ref<ClientPositionDetail | null>(null)

const curve = computed(() => positionCurve(detail.value?.incomeTrend || []))
const curveDates = computed(() => curve.value.map(item => item.date))
const componentFunds = computed(() => detail.value?.componentFunds || [])
const assetAllocation = computed(() => detail.value?.assetAllocation || [])
const historyTrades = computed(() => detail.value?.historyTrades || [])
const fees = computed(() => detail.value?.fees || [])
const disclosureReport = computed(() => detail.value?.disclosureReport || { riskNotices: [] })
const risk = computed(
  () =>
    detail.value?.risk || {
      productRiskLevel: '',
      productRiskLevelLabel: '',
      customerRiskLevel: '',
      customerRiskLevelLabel: '',
      maxDrawdown: 0,
      volatility: 0,
      concentration: 0,
      riskTips: [],
    },
)
const feeTotal = computed(() => fees.value.reduce((sum, item) => sum + toNumber(item.feeAmount), 0))
const hasDisclosureLinks = computed(
  () =>
    Boolean(disclosureReport.value.latestDisclosure) ||
    Boolean(disclosureReport.value.latestMonthlyReport) ||
    Boolean(disclosureReport.value.latestQuarterlyReport) ||
    disclosureReport.value.riskNotices.length > 0,
)

const trendOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis', valueFormatter: value => formatMoney(Number(value)) },
  axisPointer: { link: [{ xAxisIndex: 'all' }] },
  legend: { top: 0, data: ['持仓市值', '累计收益', '产品净值'] },
  grid: [
    { left: 74, right: 62, top: 52, height: '43%' },
    { left: 74, right: 62, top: '67%', bottom: 36 },
  ],
  xAxis: [
    { type: 'category', data: curveDates.value, boundaryGap: false, axisLabel: { show: false } },
    { type: 'category', data: curveDates.value, gridIndex: 1, boundaryGap: false, axisLabel: { hideOverlap: true, formatter: date => date.slice(5) } },
  ],
  yAxis: [
    { type: 'value', name: '市值（元）', scale: true, splitNumber: 4 },
    { type: 'value', name: '净值', scale: true, splitNumber: 4, splitLine: { show: false } },
    { type: 'value', name: '收益（元）', gridIndex: 1, scale: true, splitNumber: 2 },
  ],
  series: [
    { name: '持仓市值', type: 'line', showSymbol: curve.value.length < 5, data: curve.value.map(item => item.marketValue), color: '#5931b5', areaStyle: { opacity: 0.08 } },
    { name: '累计收益', type: 'line', xAxisIndex: 1, yAxisIndex: 2, showSymbol: curve.value.length < 5, data: curve.value.map(item => item.accumulatedIncome), color: '#16a34a', areaStyle: { opacity: 0.09 } },
    { name: '产品净值', type: 'line', yAxisIndex: 1, showSymbol: curve.value.length < 5, connectNulls: false, data: curve.value.map(item => item.productNav || null), color: '#f59e0b', lineStyle: { type: 'dashed' } },
  ],
}))

const dailyIncomeOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis', valueFormatter: value => `${formatMoney(Number(value))} 元` },
  grid: { left: 12, right: 12, top: 34, bottom: 18, containLabel: true },
  xAxis: { type: 'category', data: curveDates.value, axisLabel: { hideOverlap: true, formatter: date => date.slice(5) } },
  yAxis: { type: 'value' },
  series: [{
    name: '日收益', type: 'bar', barMaxWidth: 28,
    data: curve.value.map(({ dailyIncome }) => ({
      value: dailyIncome,
      itemStyle: { color: dailyIncome < 0 ? '#10b981' : '#ef4444', borderRadius: dailyIncome < 0 ? [0, 0, 4, 4] : [4, 4, 0, 0] },
    })),
  }],
}))

const componentOption = computed<EChartsOption>(() =>
  createPieOption(
    '成分基金',
    componentFunds.value.map((item) => ({ name: cleanText(item.fundName) || '未命名基金', value: item.marketValue })),
  ),
)

const allocationOption = computed<EChartsOption>(() =>
  createPieOption(
    '资产配置',
    assetAllocation.value.map((item) => ({ name: item.assetTypeLabel || '其他资产', value: item.amount })),
  ),
)

function money(value?: number | null) {
  return `${formatMoney(value)} 元`
}

function openPath(path?: string) {
  if (path) router.push(path)
}

function goBuy() {
  const overview = detail.value?.overview
  router.push({ path: '/client/buy-confirm', query: { productId: overview?.productId, accountId: overview?.accountId } })
}

function goRedeem() {
  const overview = detail.value?.overview
  router.push({ path: '/client/redeem-confirm', query: { productId: overview?.productId, accountId: overview?.accountId } })
}

let requestId = 0
async function loadData(background = false) {
  const current = ++requestId
  if (!background) detail.value = null
  loading.value = !background
  try {
    const { data } = await getClientPositionDetail(positionId.value)
    if (current === requestId) detail.value = data
  } finally {
    if (current === requestId) loading.value = false
  }
}

watch(positionId, () => loadData(), { immediate: true })
useClientRefresh(() => { void loadData(Boolean(detail.value)) })
</script>

<style scoped>
.balance-line { display:flex; flex-wrap:wrap; gap:16px 32px; font-variant-numeric:tabular-nums }
.snapshot-note { padding: 18px 0; border-block: 1px solid var(--rule, #e6eaf2); }
.snapshot-note p { margin: 8px 0 0; color: var(--muted, #63718a); }
.detail-actions {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.position-hero :deep(.el-card__body) {
  display: grid;
  grid-template-columns: minmax(260px, 1fr) repeat(3, minmax(140px, 180px));
  gap: 16px;
  align-items: center;
}

.hero-label {
  color: #5931b5;
  font-weight: 800;
}

.position-hero h2 {
  margin: 8px 0;
  font-size: 28px;
}

.hero-metric span,
.hero-metric strong {
  display: block;
}

.hero-metric span {
  color: #64748b;
}

.hero-metric strong {
  margin-top: 8px;
  color: #211d32;
  font-size: 20px;
}

.allocation-list,
.link-list,
.risk-tips {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.allocation-list div {
  display: grid;
  grid-template-columns: 1fr auto;
  gap: 8px 12px;
  padding: 12px;
  border-radius: 8px;
  background: #f8fbff;
}

.allocation-list em {
  grid-column: 1 / -1;
  color: #64748b;
  font-style: normal;
}

.link-list button {
  padding: 12px;
  border: 1px solid #e6edf6;
  border-radius: 8px;
  background: #fff;
  text-align: left;
  cursor: pointer;
}

.link-list strong,
.link-list span {
  display: block;
}

.link-list span,
.risk-notices p,
.risk-tips p {
  color: #64748b;
  line-height: 1.7;
}

.risk-notices {
  margin-top: 16px;
  padding-top: 16px;
  border-top: 1px dashed #e2e8f0;
}

.risk-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.risk-grid div {
  padding: 12px;
  border-radius: 8px;
  background: #f8fbff;
}

.risk-grid span,
.risk-grid strong {
  display: block;
}

.risk-grid span {
  margin-bottom: 8px;
  color: #64748b;
  font-size: 12px;
}

.action-grid {
  display: grid;
  grid-template-columns: 1fr;
  gap: 12px;
}

.action-grid .el-button {
  width: 100%;
  margin-left: 0;
}

.fee-total {
  margin-top: 16px;
  text-align: right;
  color: #475569;
}

@media (max-width: 1180px) {
  .position-hero :deep(.el-card__body) {
    grid-template-columns: 1fr;
  }
}
</style>
