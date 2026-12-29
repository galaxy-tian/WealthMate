<template>
  <div class="client-flow-page" v-loading="loading">
    <div class="flow-title-row">
      <div>
        <h1>资产中心</h1>
        <p>{{ summary?.valuationNotice || "按全部有效账户的共同估值日汇总。" }}</p>
      </div>
      <SourceTag source="/api/client/home/summary" />
    </div>

    <div class="asset-overview-grid">
      <el-card class="asset-hero flow-card" shadow="never">
        <div class="asset-hero__top">
          <div>
            <span>全部账户总资产（元）</span>
            <h2>{{ formatMoney(totalAsset) }}</h2>
          </div>
          <el-tag type="primary" effect="light" round>{{ summary?.assetDate || '未估值' }}</el-tag>
        </div>
        <ChartCard class="asset-hero__chart" title=" " :option="miniAssetTrendOption" :empty="assets.length === 0" height="148" />
        <div class="asset-hero__stats">
          <div>
            <span>最近估值日收益</span>
            <strong :class="dailyIncome >= 0 ? 'return-up' : 'return-down'">{{ formatMoney(dailyIncome) }}</strong>
          </div>
          <div>
            <span>累计收益</span>
            <strong :class="accumulatedIncome >= 0 ? 'return-up' : 'return-down'">{{ formatMoney(accumulatedIncome) }}</strong>
          </div>
          <div>
            <span>收益率</span>
            <strong :class="incomeRate >= 0 ? 'return-up' : 'return-down'">{{ formatPercent(incomeRate) }}</strong>
          </div>
        </div>
      </el-card>

      <ChartCard title="资产分布" description="按可用、冻结、在途资金和持仓市值拆分" source="资产快照真实接口" :option="assetDistributionOption" :empty="!totalAsset" height="330" />

      <el-card class="flow-card" shadow="never">
        <template #header>
          <div class="flow-card__header">
            <span>资产账户</span>
            <StatusTag :value="selectedAccount?.status" />
          </div>
        </template>
        <div class="account-list">
          <div v-for="item in accountCards" :key="item.name">
            <span class="account-list__icon" :style="{ background: item.bg, color: item.color }">
              <el-icon><component :is="item.icon" /></el-icon>
            </span>
            <span>{{ item.name }}</span>
            <strong>{{ formatMoney(item.value) }}</strong>
          </div>
        </div>
        <EmptyState v-if="!selectedAccount" description="暂无财富账户" hint="请先完成开户流程。" />
      </el-card>
    </div>

    <el-card v-if="summary?.pendingProceeds?.length" class="flow-card pending-proceeds" shadow="never">
      <template #header><div class="flow-card__header"><strong>在途资金明细</strong><span>计入总资产，到账后可用</span></div></template>
      <el-table :data="summary.pendingProceeds" row-key="orderId" max-height="320" stripe>
        <el-table-column label="委托编号" min-width="160"><template #default="{ row }">
          <el-button link type="primary" @click="router.push('/client/orders/' + row.orderId)">{{ row.orderNo }}</el-button>
        </template></el-table-column>
        <el-table-column prop="accountNo" label="账户" min-width="110" />
        <el-table-column prop="productName" label="组合" min-width="150" />
        <el-table-column label="应收净额（元）" align="right" min-width="132"><template #default="{ row }">{{ formatMoney(row.net) }}</template></el-table-column>
        <el-table-column label="累计到账（元）" align="right" min-width="132"><template #default="{ row }">{{ formatMoney(row.paid) }}</template></el-table-column>
        <el-table-column label="剩余在途（元）" align="right" min-width="132"><template #default="{ row }"><b>{{ formatMoney(row.remaining) }}</b></template></el-table-column>
        <el-table-column label="预计到账日" align="center" min-width="128"><template #default="{ row }">{{ row.dueOn || '待补充日历' }}</template></el-table-column>
      </el-table>
    </el-card>

    <el-row :gutter="16">
      <el-col :xl="13" :lg="24" :md="24">
        <ChartCard title="资产趋势" description="近 30 个估值日 · 全部账户" source="/api/client/home/summary" :option="assetTrendOption" :empty="assets.length === 0" height="360" />
      </el-col>
      <el-col :xl="11" :lg="24" :md="24">
        <el-card class="flow-card" shadow="never">
          <template #header>
            <div class="flow-card__header">
              <span>资产明细</span>
              <SourceTag source="资产快照聚合" />
            </div>
          </template>
          <el-table :data="assetRows" stripe>
            <el-table-column label="资产类型" prop="name" min-width="140" />
            <el-table-column label="资产（元）" width="150">
              <template #default="{ row }">{{ formatMoney(row.value) }}</template>
            </el-table-column>
            <el-table-column label="占比" width="120">
              <template #default="{ row }">{{ formatPercent(row.ratio) }}</template>
            </el-table-column>
            <el-table-column label="说明" prop="remark" min-width="160" />
          </el-table>
          <EmptyState v-if="assetRows.length === 0" description="暂无资产明细" />
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col v-for="entry in quickEntries" :key="entry.title" :xl="4" :lg="8" :md="12" :sm="24">
        <el-card class="quick-entry" shadow="never" @click="openEntry(entry.path)">
          <el-icon><component :is="entry.icon" /></el-icon>
          <div>
            <strong>{{ entry.title }}</strong>
            <span>{{ entry.description }}</span>
          </div>
          <small>›</small>
        </el-card>
      </el-col>
    </el-row>

    <div v-if="!selectedAccount" class="flow-actions">
      <el-button type="primary" @click="$router.push('/client/open-account')">去开户</el-button>
      <el-button @click="$router.push('/portfolios')">查看投顾组合</el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { getClientHomeSummary } from '@/api/clientC2'
import type { ClientAssetSummary } from '@/types/clientC2'
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Coin, DataLine, Document, Files, Histogram, Money, TrendCharts, Wallet } from '@element-plus/icons-vue'
import ChartCard from '@/components/chart/ChartCard.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import StatusTag from '@/components/common/StatusTag.vue'
import { formatMoney, formatPercent, toNumber } from '@/utils/format'
import { lineChartOption, pieChartOption } from '@/utils/clientFlow'
import type { EChartsOption } from 'echarts'

const router = useRouter()
const loading = ref(false)
const summary = ref<ClientAssetSummary | null>(null)
const selectedAccount = computed(() => summary.value?.accountId ? summary.value : null)
const assets = computed(() => (summary.value?.trends || []).map(item => ({ ...item, assetDate: item.date })).reverse())
const totalAsset = computed(() => toNumber(summary.value?.totalAsset))
const availableAmount = computed(() => toNumber(summary.value?.availableCash))
const transit = computed(() => toNumber(summary.value?.inTransit))
const frozenAmount = computed(() => Math.max(0, toNumber(summary.value?.otherAsset) - transit.value))
const marketValue = computed(() => toNumber(summary.value?.portfolioAsset) + toNumber(summary.value?.fundAsset))
const accumulatedIncome = computed(() => toNumber(summary.value?.accumulatedIncome))
const dailyIncome = computed(() => toNumber(summary.value?.yesterdayIncome))
const incomeRate = computed(() => {
  const principal = totalAsset.value - accumulatedIncome.value
  return principal > 0 ? accumulatedIncome.value / principal * 100 : 0
})

const accountCards = computed(() => [
  { name: '基金资产', value: marketValue.value, icon: Wallet, bg: 'rgba(37, 99, 235, 0.12)', color: '#5931b5' },
  { name: '可用资金', value: availableAmount.value, icon: Money, bg: 'rgba(16, 185, 129, 0.12)', color: '#10b981' },
  { name: '冻结资金', value: frozenAmount.value, icon: Coin, bg: 'rgba(249, 115, 22, 0.12)', color: '#f97316' },
  { name: '在途资金', value: transit.value, icon: Coin, bg: 'rgba(14, 165, 233, .12)', color: '#0284c7' },
  { name: '累计收益', value: accumulatedIncome.value, icon: TrendCharts, bg: 'rgba(139, 92, 246, 0.12)', color: '#8b5cf6' },
])

const assetRows = computed(() =>
  [
    { name: '基金资产', value: marketValue.value, remark: '持仓市值' },
    { name: '可用资金', value: availableAmount.value, remark: '可用于申购' },
    { name: '在途资金', value: transit.value, remark: '卖出已确认，尚不可用' },
    { name: '冻结资金', value: frozenAmount.value, remark: '处理中交易冻结' },
  ]
    .filter((item) => item.value !== 0)
    .map((item) => ({ ...item, ratio: totalAsset.value ? (item.value / totalAsset.value) * 100 : 0 })),
)

const assetDistributionOption = computed(() =>
  pieChartOption(
    [
      { name: '基金资产', value: marketValue.value },
      { name: '可用资金', value: availableAmount.value },
      { name: '在途资金', value: transit.value },
      { name: '冻结资金', value: frozenAmount.value },
    ].filter((item) => item.value > 0),
    totalAsset.value ? { title: '总资产', value: `¥${formatMoney(totalAsset.value)}` } : undefined,
  ),
)

const assetTrendOption = computed<EChartsOption>(() => {
  const sorted = assets.value.slice().reverse()
  return {
    tooltip: { trigger: 'axis' },
    legend: { top: 0, data: ['总资产', '累计收益'] },
    grid: { left: 52, right: 32, top: 42, bottom: 42 },
    xAxis: { type: 'category', data: sorted.map((item) => item.assetDate || '') },
    yAxis: [{ type: 'value' }, { type: 'value' }],
    series: [
      { name: '总资产', type: 'line', smooth: true, areaStyle: { color: 'rgba(37, 99, 235, 0.12)' }, data: sorted.map((item) => toNumber(item.totalAsset)), color: '#5931b5' },
      { name: '累计收益', type: 'line', smooth: true, yAxisIndex: 1, data: sorted.map((item) => toNumber(item.accumulatedIncome)), color: '#10b981' },
    ],
  }
})

const miniAssetTrendOption = computed(() =>
  lineChartOption(
    assets.value
      .slice()
      .reverse()
      .map((item) => item.assetDate || ''),
    assets.value
      .slice()
      .reverse()
      .map((item) => toNumber(item.totalAsset)),
    '总资产',
  ),
)

const quickEntries = [
  { title: '收益明细', description: '查看每日收益记录', path: '/client/income', icon: TrendCharts },
  { title: '资金流水', description: '查看资金收支记录', path: '/client/cash-flows', icon: Files },
  { title: '资产分析', description: '深度分析资产走势', path: '/client/assets', icon: Histogram },
  { title: '账单报告', description: '月度与季度投资报告', path: '/client/reports', icon: Document },
  { title: '我的定投', description: '定投计划与执行情况', path: '/client/coming-soon?name=我的定投', icon: DataLine },
  { title: '资产诊断', description: '全面评估资产健康', path: '/client/ai-advisor', icon: Coin },
]

function openEntry(path: string) {
  router.push(path)
}

async function loadData() {
  loading.value = true
  try {
    summary.value = (await getClientHomeSummary()).data.assetSummary
  } finally {
    loading.value = false
  }
}

onMounted(loadData)
</script>

<style scoped>
.asset-overview-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.2fr) minmax(360px, 0.9fr) minmax(320px, 0.7fr);
  gap: 16px;
  align-items: stretch;
}

.asset-hero {
  overflow: hidden;
  background:
    radial-gradient(circle at 90% 8%, rgba(37, 99, 235, 0.1), transparent 28%),
    #fff;
}

.asset-hero__top,
.asset-hero__stats {
  display: flex;
  justify-content: space-between;
  gap: 16px;
}

.asset-hero__top span,
.asset-hero__stats span {
  color: #64748b;
}

.asset-hero h2 {
  margin: 12px 0 0;
  color: #211d32;
  font-size: 38px;
  letter-spacing: -0.04em;
}

.asset-hero__chart {
  margin: 8px -12px 4px;
  border: none;
  box-shadow: none;
}

.asset-hero__stats div {
  flex: 1;
  padding-top: 16px;
  border-top: 1px solid #eef2f7;
}

.asset-hero__stats strong {
  display: block;
  margin-top: 8px;
  font-size: 20px;
}

.account-list {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.account-list div {
  display: grid;
  grid-template-columns: 36px 1fr auto;
  align-items: center;
  gap: 12px;
  padding: 12px;
  border-radius: 14px;
  background: #f8fbff;
}

.account-list__icon {
  width: 36px;
  height: 36px;
  display: grid;
  place-items: center;
  border-radius: 10px;
}

.account-list strong {
  color: #211d32;
}

.quick-entry {
  min-height: 94px;
  border: 1px solid #e6edf6;
  border-radius: 18px;
  cursor: pointer;
  transition: all 0.2s ease;
}

.quick-entry:hover {
  transform: translateY(-2px);
  box-shadow: 0 14px 30px rgba(37, 99, 235, 0.1);
}

.quick-entry :deep(.el-card__body) {
  display: grid;
  grid-template-columns: 42px 1fr auto;
  align-items: center;
  gap: 12px;
}

.quick-entry .el-icon {
  width: 42px;
  height: 42px;
  border-radius: 12px;
  background: rgba(37, 99, 235, 0.1);
  color: #5931b5;
}

.quick-entry strong,
.quick-entry span {
  display: block;
}

.quick-entry span {
  margin-top: 4px;
  color: #64748b;
  font-size: 12px;
}

.quick-entry small {
  color: #5931b5;
  font-size: 22px;
}

@media (max-width: 1280px) {
  .asset-overview-grid {
    grid-template-columns: 1fr;
  }
}
</style>
