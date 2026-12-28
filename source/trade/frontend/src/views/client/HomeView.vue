<template>
  <div class="client-page client-home-page">
    <div class="home-owner">
      <h1>你好，{{ userStore.displayLabel || homeSummary?.customerName || '投资者' }}</h1>
      <span v-if="assetSummary?.valuationNotice">{{ assetSummary.valuationNotice }}</span>
      <span v-if="assetSummary?.assetDate">估值日 {{ assetSummary.assetDate }}</span>
    </div>
    <dl class="home-metrics">
      <div>
        <dt>总资产（元）</dt>
        <dd>{{ formatSummaryMoney(totalAsset) }}</dd>
        <small>{{ assetDeltaText }}</small>
      </div>
      <div>
        <dt>累计收益（元）</dt>
        <dd :class="changeColor(accumulatedIncome)">{{ formatSummaryMoney(accumulatedIncome) }}</dd>
        <small>{{ incomeRateText }}</small>
      </div>
      <div>
        <dt>最近估值日收益（元）</dt>
        <dd :class="changeColor(dailyIncome)">{{ formatSummaryMoney(dailyIncome) }}</dd>
        <small>{{ assetSummary?.assetDate || '最近资产快照' }}</small>
      </div>
      <div>
        <dt>实际持仓产品数</dt>
        <dd>{{ holdingCount }}</dd>
        <router-link to="/client/positions">已开户 {{ accountCount }} 个 · 我的持仓</router-link>
      </div>
      <div>
        <dt>风险等级</dt>
        <dd>{{ profileRisk }}</dd>
        <router-link to="/client/risk-result">查看结果</router-link>
      </div>
    </dl>

    <div class="home-charts">
      <ChartCard title="资产走势" description="最近 30 个估值日" :option="assetTrendOption" :empty="!assetTrendPoints.length" height="240" />
      <ChartCard title="近 30 个估值日收益" description="每日净收益" :option="incomeBarOption" :empty="!assetTrendPoints.length" height="240" />
      <ChartCard title="资产配置" :description="`持仓总市值 ${formatMoney(holdingValue)} 元，不含现金`" :option="allocationOption" :empty="!holdings.length" empty-text="暂无持仓市值" height="240" />
    </div>

    <div class="home-lists">
      <section>
        <header>
          <h2>持仓分布{{ holdings.length > 5 ? '（市值前五）' : '' }}</h2>
          <router-link to="/client/positions">查看全部</router-link>
        </header>
        <el-table :data="homePositions" empty-text="暂无持仓数据，请先完成开户和买入流程">
          <el-table-column label="产品名称" prop="productName" min-width="140" show-overflow-tooltip />
          <el-table-column label="类型" width="60">
            <template #default>组合</template>
          </el-table-column>
          <el-table-column label="持有市值" width="116" align="right">
            <template #default="{ row }">{{ formatMoney(row.marketValue) }}</template>
          </el-table-column>
          <el-table-column label="占持仓市值" width="100" align="right">
            <template #default="{ row }">{{ positionRatio(row.marketValue).toFixed(2) }}%</template>
          </el-table-column>
        </el-table>
      </section>
      <section>
        <header>
          <h2>为你推荐</h2>
          <router-link to="/portfolios">更多推荐</router-link>
        </header>
        <router-link v-for="item in recommendedPortfolios" :key="item.productId"
          :to="'/portfolios/' + item.productId" class="home-row">
          <div>
            <strong>{{ cleanText(item.productName) }}</strong>
            <small>{{ item.productCode }} · {{ riskText(item.riskLevel) }}</small>
          </div>
          <div class="home-value">
            <strong :class="changeColor(toNumber(item.summary?.returnSinceInception))">
              {{ item.summary?.returnSinceInception == null ? '—' : formatPercent(100 * toNumber(item.summary.returnSinceInception)) }}
            </strong>
            <small>成立以来收益</small>
          </div>
        </router-link>
        <p v-if="!recommendedPortfolios.length">暂无与有效测评匹配的在售组合</p>
      </section>
      <section>
        <header><h2>近期事项</h2></header>
        <router-link v-for="item in todoItems" :key="item.title" :to="item.path" class="home-row">
          <div>
            <strong>{{ item.title }}</strong>
            <small>{{ item.description }}</small>
          </div>
          <span class="home-action">{{ item.action }}</span>
        </router-link>
      </section>
      <section>
        <header>
          <h2>最近交易</h2>
          <router-link to="/client/orders">查看全部</router-link>
        </header>
        <div v-for="item in tradeOrders" :key="item.orderId" class="home-row">
          <div>
            <strong>{{ item.orderTypeLabel || orderTypeText(item.orderType) }} · {{ cleanText(item.productName) || '—' }}</strong>
            <small>{{ item.applyTime ? '申请时间' : '系统处理时间' }} {{ formatDateTimeMinute(item.applyTime || item.confirmedTime) }}</small>
          </div>
          <span>{{ item.statusLabel || '—' }}</span>
        </div>
        <p v-if="!tradeOrders.length">暂无交易记录</p>
      </section>
      <section>
        <header><h2>组合概览</h2></header>
        <div v-for="item in marketItems" :key="item.name" class="home-row">
          <div>
            <strong>{{ item.name }}</strong>
            <small>{{ item.note }}</small>
          </div>
          <strong>{{ item.value }}</strong>
        </div>
      </section>
      <section>
        <header>
          <h2>最近披露</h2>
          <router-link to="/client/disclosures">未读 {{ disclosureUnread }}</router-link>
        </header>
        <router-link v-for="item in recentDisclosures" :key="item.disclosureId"
          :to="'/client/disclosures/' + item.disclosureId" class="home-row">
          <div>
            <strong>{{ cleanText(item.title) }}</strong>
            <small>{{ item.disclosureTypeLabel }} · {{ cleanText(item.productName) }}</small>
          </div>
          <time>{{ formatDateTimeMinute(item.publishTime) }}</time>
        </router-link>
        <p v-if="!recentDisclosures.length">暂无披露</p>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { getBoundProfile } from '@/api/currentClient'
import { computed, onMounted, ref } from 'vue'
import ChartCard from '@/components/chart/ChartCard.vue'
import { getClientHomeSummary, getClientOrders, getClientPositions } from '@/api/clientC2'
import { getClientDisclosures, getClientDisclosureUnreadCount } from '@/api/clientDisclosureReport'
import { getRecommendations } from '@/api/recommendations'
import { createPieOption } from '@/utils/chartOptions'
import { cleanText, filterDisplayRecords, formatDateTimeMinute, formatMoney, formatSummaryMoney, formatPercent, riskText, orderTypeText, toNumber } from '@/utils/format'
import { collectPages } from '@/utils/searchPages'
import { heldProducts } from '@/utils/positionCurve'
import { useClientRefresh } from './useClientRefresh'
import { useUserStore } from '@/stores/user'
import type { ClientHomeSummary, ClientOrderListItem, ClientPositionListItem } from '@/types/clientC2'
import type { PortfolioProduct } from '@/types/portfolio'
import type { ClientDisclosureItem } from '@/types/clientDisclosureReport'
import type { EChartsOption } from 'echarts'

const userStore = useUserStore()
const profileRisk = ref('暂无测评')
const homeSummary = ref<ClientHomeSummary | null>(null)
const positions = ref<ClientPositionListItem[]>([])
const tradeOrders = ref<ClientOrderListItem[]>([])
const recommendedPortfolios = ref<PortfolioProduct[]>([])
const recentDisclosures = ref<ClientDisclosureItem[]>([])
const disclosureUnread = ref(0)

const assetSummary = computed(() => homeSummary.value?.assetSummary)
const assetTrendPoints = computed(() => assetSummary.value?.trends || [])
const holdings = computed(() => heldProducts(positions.value))
const holdingValue = computed(() => holdings.value.reduce((sum, row) => sum + row.marketValue, 0))
const homePositions = computed(() => holdings.value.slice(0, 5))
const totalAsset = computed(() => toNumber(assetSummary.value?.totalAsset))
const accumulatedIncome = computed(() => toNumber(assetSummary.value?.accumulatedIncome))
const dailyIncome = computed(() => toNumber(assetSummary.value?.yesterdayIncome))
const accountCount = computed(() => homeSummary.value?.positionCount ?? positions.value.length)
const holdingCount = computed(() => holdings.value.length)
const assetDeltaText = computed(() => {
  const points = assetTrendPoints.value
  if (points.length < 2) return '全部财富账户'
  return `较前期 ${formatMoney(toNumber(points[points.length - 1]?.totalAsset) - toNumber(points[points.length - 2]?.totalAsset))}`
})
const incomeRateText = computed(() => ((totalAsset.value - accumulatedIncome.value) > 0 ? `收益率 ${(accumulatedIncome.value*100/(totalAsset.value-accumulatedIncome.value)).toFixed(2)}%` : '收益率 -'))

const assetTrendOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 10, right: 24, top: 14, bottom: 10, containLabel: true },
  xAxis: { type: 'category', data: assetTrendPoints.value.map((item) => item.date) },
  yAxis: { type: 'value', scale: true },
  series: [
    { name: '总资产', type: 'line', smooth: false, showSymbol: assetTrendPoints.value.length < 2, symbolSize: 5, areaStyle: { opacity: 0.06 }, data: assetTrendPoints.value.map((item) => toNumber(item.totalAsset)), color: '#5931b5' },
  ],
}))

const incomeBarOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 10, right: 20, top: 14, bottom: 10, containLabel: true },
  xAxis: { type: 'category', data: assetTrendPoints.value.map((item) => item.date) },
  yAxis: { type: 'value' },
  series: [
    {
      name: '收益',
      type: 'bar',
      barMaxWidth: 20,
      data: assetTrendPoints.value.map((item) => {
        const value = toNumber(item.dailyIncome)
        return { value, itemStyle: { color: value >= 0 ? '#c93837' : '#047f70' } }
      }),
    },
  ],
}))

const allocationOption = computed<EChartsOption>(() =>
  createPieOption(
    '持仓市值',
    holdings.value.map((item) => ({ name: cleanText(item.productName) || item.productCode || '未命名', value: item.marketValue })),
    undefined, { showLabel: false, radius: ['50%', '68%'] },
  ),
)

const listedCount = ref(0)
const marketItems = computed(() => [
  { name: '开放组合', value: listedCount.value, note: '当前已上架' },
  { name: '实际持有组合', value: holdingCount.value, note: '市值大于零，同一产品合并统计' },
  { name: '待阅披露', value: disclosureUnread.value, note: '含持仓相关公告' },
])

const todoItems = computed(() => [
  { title: '委托跟踪', description: `${homeSummary.value?.processingOrderCount || 0} 笔委托正在处理`, action: '查看进度', path: '/client/orders' },
  { title: '消息中心', description: `${homeSummary.value?.unreadMessageCount || 0} 条未读消息`, action: '去查看', path: '/client/messages' },
  { title: '风险测评', description: `当前评估：${profileRisk.value}`, action: '查看结果', path: '/client/risk-result' },
])

function changeColor(value: number) {
  return value > 0 ? 'return-up' : value < 0 ? 'return-down' : ''
}

function positionRatio(value?: number | null) {
  return holdingValue.value > 0 ? toNumber(value) / holdingValue.value * 100 : 0
}

async function safeApi<T>(promise: Promise<T>): Promise<T | null> {
  try {
    return await promise
  } catch {
    return null
  }
}

let requestId = 0
async function loadHome() {
  const currentRequest = ++requestId
  const [homeRes, portfolioRes, disclosureRes, unreadRes, positionsRes, ordersRes, current] = await Promise.all([
    safeApi(getClientHomeSummary()),
    safeApi(getRecommendations()),
    safeApi(getClientDisclosures({ pageNo: 1, pageSize: 5 })),
    safeApi(getClientDisclosureUnreadCount()),
    safeApi(collectPages(pageNo => getClientPositions({ pageNo, pageSize: 100 }))),
    safeApi(getClientOrders({ pageNo: 1, pageSize: 5 })),
    safeApi(getBoundProfile()),
  ])
  if (currentRequest !== requestId) return
  profileRisk.value = current?.riskLevelLabel || '暂无测评'
  homeSummary.value = homeRes?.data || null
  listedCount.value = Number(portfolioRes?.data?.listedCount || 0)
  recommendedPortfolios.value = (portfolioRes?.data?.records || []).slice(0, 3)
  recentDisclosures.value = disclosureRes?.data?.records || []
  disclosureUnread.value = unreadRes?.data?.count || 0
  positions.value = positionsRes || []
  tradeOrders.value = filterDisplayRecords(ordersRes?.data?.records || [], ['orderNo', 'productName']).slice(0, 5)

}

onMounted(loadHome)
useClientRefresh(loadHome)
</script>

<style scoped>
.client-home-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
  font-size: 14px;
  color: var(--ink);
}
.home-owner, .home-row, header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.home-owner { justify-content: flex-start; align-items: baseline; flex-wrap: wrap; }
.client-home-page .home-owner h1, .client-home-page header h2 { margin: 0; font-weight: 600; }
.client-home-page .home-owner h1 { font-size: 21px; }
.client-home-page header h2 { font-size: 16px; }
.home-owner span, .client-home-page small, .client-home-page time, .client-home-page p {
  color: var(--muted);
  font-size: 13px;
}
.home-metrics {
  display: grid;
  grid-template-columns: 1.2fr 1.15fr 1.25fr 1fr 1fr;
  gap: 16px;
  margin: 0 0 6px;
}
.home-metrics dt { color: var(--muted); }
.home-metrics dd {
  margin: 6px 0;
  font-weight: 600;
  font-size: clamp(20px, 1.65vw, 26px);
  line-height: 1.35;
  overflow-wrap: anywhere;
}
.home-metrics a, header a, .home-action { color: var(--fp); font-size: 13px; text-decoration: none; }
.home-charts, .home-lists {
  display: grid;
  gap: 16px 28px;
  grid-template-columns: minmax(0, 1.2fr) minmax(0, 1fr) minmax(0, 1fr);
}
.home-lists section { border-top: 1px solid var(--rule); min-width: 0; }
header { padding: 14px 0 10px; }
.home-row {
  padding: 12px 0;
  color: var(--ink);
  text-decoration: none;
}
.home-row + .home-row { border-top: 1px solid var(--rule); }
.home-row > div:first-child { min-width: 0; overflow-wrap: anywhere; }
.home-row strong { font-weight: 500; }
.home-row small { display: block; margin-top: 2px; }
.home-row > :last-child { flex-shrink: 0; text-align: right; }
.home-metrics a:hover, header a:hover { text-decoration: underline; }
a.home-row:hover > :first-child strong { color: var(--fp); }
@media (max-width: 1260px) {
  .home-lists { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 970px) {
  .home-metrics { grid-template-columns: repeat(3, minmax(0, 1fr)); }
  .home-charts { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .home-charts :deep(.chart-card:first-child) { grid-column: 1 / -1; }
}
@media (max-width: 760px) {
  .home-metrics { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .home-charts, .home-lists { grid-template-columns: minmax(0, 1fr); }
}
</style>
