<template>
  <div class="client-flow-page report-detail-page" v-loading="loading">
    <div class="breadcrumb-row page-back-heading">
      <PageBack @click="$router.push('/client/reports')" />
      <strong>报告详情</strong>
      <GenerateReport v-if="detail?.accountId" :previous="detail" />
    </div>

    <el-card class="flow-card report-head" shadow="never">
      <div class="head-top">
        <div>
          <el-tag effect="light">{{ detail?.reportTypeLabel }}</el-tag>
          <h1>{{ cleanText(detail?.reportTitle) }}</h1>
          <p>{{ detail?.reportPeriodLabel }} · {{ detail?.customerName }} · {{ detail?.accountNoMasked }}</p>
        </div>
        <div class="head-meta">
          <span v-if="detail?.generatedBy">{{ detail.generatedBy }} · V{{ detail.dataVersion }} · 已查看 {{ detail.viewCount }} 次</span>
          <span>生成时间：{{ formatDateTimeMinute(detail?.generatedAt) }}</span>
          <span>发布时间：{{ formatDateTimeMinute(detail?.publishTime) }}</span>
        </div>
      </div>
    </el-card>

    <el-row :gutter="16">
      <el-col v-for="item in assetCards" :key="item.label" :xl="4" :lg="8" :md="12" :sm="24">
        <MetricCard :title="item.label" :value="item.value" :subtitle="item.subtitle" :trend="item.trend" :icon="item.icon" :icon-bg="item.bg" :icon-color="item.color" />
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :xl="12" :lg="24">
        <ChartCard title="资产变化曲线" description="周期内资产快照" source="/api/client/reports/{id}.curves" :option="assetCurveOption" :empty="curves.length === 0" height="340" />
      </el-col>
      <el-col :xl="12" :lg="24">
        <ChartCard title="收益表现" description="累计收益与当日收益（元）" source="/api/client/reports/{id}.curves" :option="incomeCurveOption" :empty="curves.length === 0" height="340" />
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :xl="10" :lg="24">
        <ChartCard title="期末持仓分布" description="报告持仓市值" source="/api/client/reports/{id}.positions" :option="positionPieOption" :empty="positions.length === 0" height="320" />
      </el-col>
      <el-col :xl="14" :lg="24">
        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>持仓分析</span><SourceTag source="/api/client/reports/{id}.positions" /></div></template>
          <el-table :data="positions" stripe>
            <el-table-column label="产品名称" min-width="180" show-overflow-tooltip>
              <template #default="{ row }">{{ cleanText(row.productName) }}</template>
            </el-table-column>
            <el-table-column label="期初市值" width="120"><template #default="{ row }">{{ formatMoney(row.openingMarketValue) }}</template></el-table-column>
            <el-table-column label="期末市值" width="120"><template #default="{ row }">{{ formatMoney(row.closingMarketValue) }}</template></el-table-column>
            <el-table-column label="占比" width="100"><template #default="{ row }">{{ formatPercent(row.holdingRatio) }}</template></el-table-column>
            <el-table-column label="本期收益" width="120"><template #default="{ row }">{{ formatMoney(row.periodIncome) }}</template></el-table-column>
            <el-table-column label="收益贡献" width="110"><template #default="{ row }">{{ formatPercent(row.incomeContribution) }}</template></el-table-column>
            <el-table-column label="买入金额" width="120"><template #default="{ row }">{{ formatMoney(row.buyAmount) }}</template></el-table-column>
            <el-table-column label="赎回金额" width="120"><template #default="{ row }">{{ formatMoney(row.redeemAmount) }}</template></el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :xl="12" :lg="24">
        <ChartCard title="资产配置变化" description="期初与期末大类资产配置" source="/api/client/reports/{id}.allocations" :option="allocationOption" :empty="allocations.length === 0" height="330" />
      </el-col>
      <el-col :xl="12" :lg="24">
        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>交易与调仓</span><SourceTag source="/api/client/reports/{id}.trades" /></div></template>
          <el-table :data="trades" stripe>
            <el-table-column label="交易类型" min-width="120"><template #default="{ row }">{{ row.tradeTypeLabel }}</template></el-table-column>
            <el-table-column label="交易次数" width="100"><template #default="{ row }">{{ row.tradeCount }}</template></el-table-column>
            <el-table-column label="交易金额" width="140"><template #default="{ row }">{{ formatMoney(row.totalAmount) }}</template></el-table-column>
            <el-table-column label="确认金额" width="140"><template #default="{ row }">{{ formatMoney(row.confirmedAmount) }}</template></el-table-column>
            <el-table-column label="失败数量" width="100"><template #default="{ row }">{{ row.failedCount }}</template></el-table-column>
          </el-table>
          <div class="rebalance-list">
            <p v-for="item in detail?.rebalanceRecords || []" :key="item">{{ item }}</p>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :xl="10" :lg="24">
        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>费用汇总</span><SourceTag source="/api/client/reports/{id}.fees" /></div></template>
          <div class="fee-grid">
            <div v-for="item in fees" :key="item.feeTypeLabel">
              <span>{{ item.feeTypeLabel }}</span>
              <strong>{{ formatMoney(item.feeAmount) }} 元</strong>
            </div>
            <div>
              <span>费用合计</span>
              <strong>{{ formatMoney(totalFee) }} 元</strong>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :xl="14" :lg="24">
        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>风险分析</span><SourceTag source="/api/client/reports/{id}.riskMetric" /></div></template>
          <div class="risk-grid">
            <div><span>风险等级</span><strong>{{ detail?.riskMetric?.riskLevelLabel }}</strong></div>
            <div><span>年化波动率</span><strong>{{ formatPercent(detail?.riskMetric?.annualVolatility) }}</strong></div>
            <div><span>最大回撤</span><strong>{{ formatPercent(detail?.riskMetric?.maxDrawdown) }}</strong></div>
            <div><span>夏普比率</span><strong>{{ detail?.riskMetric?.sharpeRatio ?? '-' }}</strong></div>
            <div><span>最大基金占比</span><strong>{{ formatPercent(detail?.riskMetric?.concentration) }}</strong></div>
            <div><span>说明</span><strong>{{ detail?.riskMetric?.riskChange }}</strong></div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-card class="flow-card" shadow="never">
      <template #header><div class="flow-card__header"><span>投顾总结</span></div></template>
      <p v-if="detail?.summary" class="summary-text">{{ detail.summary }}</p>
      <p class="summary-text">{{ detail?.advisorSummary }}</p>
      <el-alert :title="detail?.riskNotice || defaultRiskNotice" type="warning" show-icon :closable="false" />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import GenerateReport from './GenerateReport.vue'
import PageBack from '@/components/common/PageBack.vue'
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { Coin, TrendCharts, Wallet } from '@element-plus/icons-vue'
import ChartCard from '@/components/chart/ChartCard.vue'
import MetricCard from '@/components/common/MetricCard.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import { getClientReportDetail } from '@/api/clientDisclosureReport'
import { createPieOption } from '@/utils/chartOptions'
import { cleanText, formatDateTimeMinute, formatMoney, formatPercent, toNumber } from '@/utils/format'
import type { ClientReportDetail } from '@/types/clientDisclosureReport'
import type { EChartsOption } from 'echarts'

const route = useRoute()
const loading = ref(false)
const detail = ref<ClientReportDetail | null>(null)
const defaultRiskNotice = '本报告基于账户历史数据生成，仅用于展示投资服务情况，不代表未来收益。'
const reportId = computed(() => Number(route.params.id))
const curves = computed(() => detail.value?.curves || [])
const positions = computed(() => detail.value?.positions || [])
const allocations = computed(() => detail.value?.allocations || [])
const fees = computed(() => detail.value?.fees || [])
const trades = computed(() => detail.value?.trades || [])
const totalFee = computed(() => fees.value.reduce((sum, item) => sum + toNumber(item.feeAmount), 0))

type TrendValue = 'up' | 'down' | 'flat'

const assetCards = computed<Array<{ label: string; value: string; subtitle: string; trend?: TrendValue; icon: object; bg: string; color: string }>>(() => {
  const asset = detail.value?.assetSummary || {}
  return [
    { label: '期初资产', value: formatMoney(asset.openingAsset), subtitle: '报告周期开始', icon: Wallet, bg: 'rgba(37, 99, 235, 0.12)', color: '#5931b5' },
    { label: '期末资产', value: formatMoney(asset.closingAsset), subtitle: '报告周期结束', icon: Wallet, bg: 'rgba(16, 185, 129, 0.12)', color: '#10b981' },
    { label: '本期收益', value: formatMoney(asset.periodIncome), subtitle: formatPercent(asset.periodReturn), trend: toNumber(asset.periodIncome) >= 0 ? 'up' : 'down', icon: TrendCharts, bg: 'rgba(239, 68, 68, 0.12)', color: '#ef4444' },
    { label: '累计收益', value: formatMoney(asset.cumulativeIncome), subtitle: formatPercent(asset.cumulativeReturn), trend: 'up', icon: TrendCharts, bg: 'rgba(249, 115, 22, 0.12)', color: '#f97316' },
    { label: '可用资金', value: formatMoney(asset.availableAmount), subtitle: '期末可用', icon: Coin, bg: 'rgba(139, 92, 246, 0.12)', color: '#8b5cf6' },
    { label: '净现金流', value: formatMoney(asset.netCashFlow), subtitle: '流水聚合', icon: Coin, bg: 'rgba(6, 182, 212, 0.12)', color: '#06b6d4' },
  ]
})

const assetCurveOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 48, right: 24, top: 34, bottom: 42 },
  xAxis: { type: 'category', data: curves.value.map((item) => item.date) },
  yAxis: { type: 'value' },
  color: ['#5931b5'],
  series: [{ name: '资产规模', type: 'line', smooth: true, areaStyle: { opacity: 0.12 }, data: curves.value.map((item) => toNumber(item.assetValue)) }],
}))

const incomeCurveOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  legend: { top: 0, data: ['累计收益', '当日收益'] },
  grid: { left: 48, right: 24, top: 44, bottom: 42 },
  xAxis: { type: 'category', data: curves.value.map((item) => item.date) },
  yAxis: { type: 'value' },
  color: ['#10b981', '#64748b', '#f97316'],
  series: [
    { name: '累计收益', type: 'line', smooth: true, data: curves.value.map((item) => toNumber(item.cumulativeIncome)) },
    { name: '当日收益', type: 'bar', data: curves.value.map((item) => toNumber(item.periodIncome)) },
  ],
}))

const positionPieOption = computed<EChartsOption>(() =>
  createPieOption(
    '期末持仓',
    positions.value.map((item) => ({ name: cleanText(item.productName) || '未命名产品', value: toNumber(item.closingMarketValue) })),
  ),
)

const allocationOption = computed<EChartsOption>(() => {
  const names = Array.from(new Set(allocations.value.map((item) => item.assetTypeLabel || '其他资产')))
  const opening = names.map((name) => toNumber(allocations.value.find((item) => item.snapshotTypeLabel === '期初' && item.assetTypeLabel === name)?.assetRatio))
  const closing = names.map((name) => toNumber(allocations.value.find((item) => item.snapshotTypeLabel === '期末' && item.assetTypeLabel === name)?.assetRatio))
  return {
    tooltip: { trigger: 'axis' },
    legend: { top: 0, data: ['期初配置', '期末配置'] },
    grid: { left: 48, right: 20, top: 42, bottom: 42 },
    xAxis: { type: 'category', data: names },
    yAxis: { type: 'value' },
    color: ['#94a3b8', '#5931b5'],
    series: [
      { name: '期初配置', type: 'bar', data: opening },
      { name: '期末配置', type: 'bar', data: closing },
    ],
  }
})

async function loadDetail() {
  if (!reportId.value) return
  loading.value = true
  try {
    const res = await getClientReportDetail(reportId.value)
    detail.value = res.data
  } finally {
    loading.value = false
  }
}

watch(() => route.params.id, loadDetail)
onMounted(loadDetail)
</script>

<style scoped>
.report-detail-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.breadcrumb-row,
.head-top {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}


.head-top {
  justify-content: space-between;
}

.report-head h1 {
  margin: 12px 0 8px;
  color: #211d32;
  font-size: 28px;
}

.report-head p,
.head-meta {
  color: #64748b;
}

.head-meta {
  display: grid;
  gap: 8px;
  text-align: right;
}

.fee-grid,
.risk-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.fee-grid div,
.risk-grid div {
  min-height: 86px;
  padding: 16px;
  border-radius: 12px;
  background: #f8fbff;
}

.fee-grid span,
.fee-grid strong,
.risk-grid span,
.risk-grid strong {
  display: block;
}

.fee-grid span,
.risk-grid span {
  color: #64748b;
  font-size: 12px;
}

.fee-grid strong,
.risk-grid strong {
  margin-top: 12px;
  color: #211d32;
}

.rebalance-list {
  margin-top: 16px;
  color: #64748b;
  line-height: 1.8;
}

.summary-text {
  color: #334155;
  line-height: 1.9;
}

@media (max-width: 960px) {
  .fee-grid,
  .risk-grid {
    grid-template-columns: 1fr;
  }

  .head-meta {
    text-align: left;
  }
}
</style>
