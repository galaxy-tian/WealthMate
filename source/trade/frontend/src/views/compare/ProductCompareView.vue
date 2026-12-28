<template>
  <div v-loading="loading" class="client-page compare-page">
    <header class="picker">
      <h1>基金 / 组合对比</h1>
      <el-select v-model="pendingKey" filterable clearable placeholder="搜索基金、组合名称或代码" aria-label="选择对比产品" class="compare-select" :disabled="compareEntries.length >= 4">
        <el-option v-for="item in availableOptions" :key="item.key" :label="`${item.name} (${item.code})`" :value="item.key" />
      </el-select>
      <el-button type="primary" :disabled="!pendingKey" @click="addSelectedProduct">添加产品</el-button>
      <span>{{ compareEntries.length }} / 4</span>
      <el-button text :disabled="!compareEntries.length" @click="updateSelection([])">清空对比</el-button>
      <el-button plain :disabled="!compareEntries.length" @click="printReport">打印对比报告</el-button>
    </header>
    <p v-if="notice" role="status">{{ notice }}</p>
    <p v-if="!compareEntries.length && !loading">请选择需要对比的基金或已上架组合，最多可添加 4 只。</p>
    <template v-if="compareEntries.length">
      <div class="table-wrap">
        <table aria-label="产品指标对比" :style="{ minWidth: (152 + 200 * compareEntries.length) + 'px' }">
          <thead>
            <tr>
              <th>基本信息</th>
              <th v-for="item in compareEntries" :key="item.key">
                <div class="name">
                  <span :style="{ background: item.color }"></span>
                  <strong>{{ item.name }}</strong>
                  <el-button link :icon="Close" :aria-label="'移除' + item.name" @click="removeEntry(item.key)" />
                </div>
                <small>{{ item.kindLabel }} · {{ item.code }}</small>
              </th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in rows" :key="row.label">
              <th scope="row">{{ row.label }}</th>
              <td v-for="item in compareEntries" :key="item.key" :class="row.tone?.(item)">
                {{ row.display(item) }}
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <p>基金近 1 月、3 月、1 年收益分别按 21、63、252 个交易期计算，组合按 30、90、365 个自然日计算。基金风险指标取近 252 期，组合取成立以来。缺少数据时显示“—”。</p>
      <ChartCard title="净值走势对比" description="各产品首个可用净值折算为 1，缺少净值的日期留空" :option="navCompareOption" :empty="!dates.length" height="330" />
      <ChartCard v-if="allocationNames.length" title="配置占比对比" description="基金按行业划分，组合按大类资产划分。单位为百分比" :option="allocationCompareOption" height="290" />
      <section>
        <h2>前十大重仓对比</h2>
        <div class="holding-columns">
          <div v-for="item in compareEntries" :key="item.key">
            <strong>{{ item.name }}</strong>
            <div v-for="(holding, index) in item.holdings.slice(0, 10)" :key="index" class="holding-row">
              <span>{{ holding.name }}</span><span>{{ rate(holding.value) }}</span>
            </div>
            <p v-if="!item.holdings.length">暂无持仓数据</p>
          </div>
        </div>
      </section>
    </template>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Close } from '@element-plus/icons-vue'
import ChartCard from '@/components/chart/ChartCard.vue'
import { getFundAnalytics, getFunds } from '@/api/fund'
import { getClientProductDetail, getClientProducts, getPortfolioCharts, getPortfolioPerformanceSummary } from '@/api/portfolio'
import { assetClassText, assetTypeText, cleanText, formatDecimal, formatPercent, normalizeRatio, riskText } from '@/utils/format'
import { collectPages } from '@/utils/searchPages'
import { riskMatch } from '../fund/fundDisplay'
import { horizon, portfolioPoints } from '../portfolio/productDisplay'
import type { EChartsOption } from 'echarts'

type ProductType = 'fund' | 'portfolio'

interface ProductOption {
  key: string
  id: number
  type: ProductType
  name: string
  code: string
}

interface CompareEntry extends ProductOption {
  kindLabel: string
  color: string
  risk?: string | number | null
  latestNav?: number | null
  return1m?: number | null
  return3m?: number | null
  return1y?: number | null
  since?: number | null
  maxDrawdown?: number | null
  volatility?: number | null
  sharpeRatio?: number | null
  feeRule?: string | null
  audience: string
  period: string
  asOf?: string
  navSeries: Array<{ date: string; value: number }>
  allocation: Array<{ name: string; value: number }>
  holdings: Array<{ name: string; value: number }>
}

const route = useRoute()
const router = useRouter()
const loading = ref(true)
const pendingKey = ref('')
const notice = ref('')
const options = ref<ProductOption[]>([])
const compareEntries = ref<CompareEntry[]>([])
const colors = ['#5931b5', '#007e75', '#ca7316', '#416eac']
const availableOptions = computed(() => options.value.filter(item => !compareEntries.value.some(entry => item.key === entry.key)))
const printReport = () => window.print()

const rate = (value?: number | null) => value == null ? '—' : formatDecimal(Math.abs(value)) + '%'
const tone = (value?: number | null) => !value ? '' : value > 0 ? 'return-up' : 'return-down'
type Row = { label: string; display: (item: CompareEntry) => string; tone?: (item: CompareEntry) => string }
const rows: Row[] = [
  { label: '净值日期', display: item => item.asOf || '—' },
  { label: '最新净值', display: item => item.latestNav == null ? '—' : formatDecimal(item.latestNav) },
  ...(['return1m', 'return3m', 'return1y', 'since'] as const).map((key, index) => ({
    label: ['近 1 月收益', '近 3 月收益', '近 1 年收益', '成立以来收益'][index],
    display: (item: CompareEntry) => item[key] == null ? '—' : formatPercent(item[key]),
    tone: (item: CompareEntry) => tone(item[key]),
  })),
  { label: '最大回撤', display: item => rate(item.maxDrawdown) },
  { label: '年化波动率', display: item => rate(item.volatility) },
  { label: '夏普比率', display: item => item.sharpeRatio == null ? '—' : formatDecimal(item.sharpeRatio) },
  { label: '风险等级', display: item => riskText(item.risk) },
  { label: '适合人群', display: item => item.audience },
  { label: '投资期限', display: item => item.period },
  { label: '费率规则', display: item => item.feeRule || '—' },
]

const dates = computed(() => [...new Set(compareEntries.value.flatMap(item => item.navSeries.map(p => p.date)))].sort())
const navCompareOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  legend: { type: 'scroll', top: 0 },
  grid: { left: 48, right: 24, top: 42, bottom: 42 },
  xAxis: { type: 'category', data: dates.value },
  yAxis: { type: 'value', scale: true },
  series: compareEntries.value.filter(item => item.navSeries.length).map(item => {
    const first = item.navSeries[0].value
    const prices = new Map(item.navSeries.map(point => [point.date, point.value]))
    return {
      name: item.name + ' · ' + item.code,
      type: 'line' as const, showSymbol: item.navSeries.length < 3, color: item.color,
      data: dates.value.map(date => {
        const value = prices.get(date)
        return value == null ? null : Number((value / first).toFixed(6))
      }),
    }
  }),
}))

const allocationNames = computed(() => [...new Set(compareEntries.value.flatMap(item => item.allocation.map(point => point.name)))])
const allocationCompareOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  legend: { type: 'scroll', bottom: 0 },
  grid: { left: 20, right: 28, top: 12, bottom: 40, containLabel: true },
  xAxis: { type: 'value', axisLabel: { formatter: '{value}%' } },
  yAxis: { type: 'category', data: allocationNames.value },
  series: compareEntries.value.filter(item => item.allocation.length).map(item => {
    const weights = new Map(item.allocation.map(point => [point.name, point.value]))
    return {
      name: item.name + ' · ' + item.code, type: 'bar' as const, color: item.color,
      data: allocationNames.value.map(name => weights.get(name) ?? null),
    }
  }),
}))

function navPoints(points: Array<{date?: string; value?: number | null}>) {
  return points.flatMap(({ date, value }) => date && value != null && value > 0 ? [{ date: date.slice(0, 10), value }] : [])
    .sort((a,b) => a.date.localeCompare(b.date))
}

async function loadFundEntry(option: ProductOption, color: string): Promise<CompareEntry> {
  const { data } = await getFundAnalytics(option.id, { days: 365 })
  const risk = data.fund?.riskLevel
  return {
    ...option, color, kindLabel: '基金', risk, audience: riskMatch(risk), period: '—',
    latestNav: data.latestNav?.nav, asOf: data.latestNav?.navDate?.slice(0, 10),
    return1m: data.returnMetrics?.return1m, return3m: data.returnMetrics?.return3m,
    return1y: data.returnMetrics?.return1y, since: data.returnMetrics?.returnSinceInception,
    maxDrawdown: data.riskMetrics?.maxDrawdown, volatility: data.riskMetrics?.volatility, sharpeRatio: data.riskMetrics?.sharpeRatio,
    navSeries: navPoints((data.navSeries || []).map(p => ({ date: p.navDate, value: p.nav }))),
    holdings: (data.holdings || []).filter(h => h.ratio != null).map(h => ({
      name: cleanText(h.holdingName) || h.holdingCode || '—', value: normalizeRatio(h.ratio),
    })).sort((a,b) => b.value - a.value),
    allocation: (data.industryAllocation || []).filter(h => h.ratio != null).map(h => ({
      name: cleanText(h.industryName) || '未分类', value: normalizeRatio(h.ratio),
    })),
  }
}

async function loadPortfolioEntry(option: ProductOption, color: string): Promise<CompareEntry> {
  const [result, metrics, charts] = await Promise.all([
    getClientProductDetail(option.id),
    getPortfolioPerformanceSummary(option.id).catch(() => null),
    getPortfolioCharts(option.id).catch(() => null),
  ])
  const detail = result.data
  const summary = metrics?.data
  const holdings = (detail.holdings || []).filter(item => item.targetWeight != null)
  const weights = new Map<string, number>()
  if (detail.assetAllocations?.length) {
    for (const item of detail.assetAllocations) {
      if (item.targetRatio != null) weights.set(assetTypeText(item.assetType), normalizeRatio(item.targetRatio))
    }
  } else {
    for (const holding of holdings) {
      const group = assetClassText(holding.fundType)
      weights.set(group, (weights.get(group) || 0) + normalizeRatio(holding.targetWeight))
    }
  }
  const nav = charts?.data?.navLine?.length ? charts.data.navLine :
    (detail.performanceList || []).map(item => ({date: item.performanceDate, value: item.nav}))
  return {
    ...option, color, kindLabel: '组合', risk: detail.riskLevel,
    audience: detail.suitableCustomer?.trim() || '以风险匹配结果为准', period: horizon(detail),
    feeRule: detail.rule?.feeRule || charts?.data?.tradeRuleSummary?.feeRule,
    latestNav: summary?.latestNav, asOf: summary?.latestDate,
    return1m: portfolioPoints(summary?.return1m), return3m: portfolioPoints(summary?.return3m),
    return1y: portfolioPoints(summary?.return1y), since: portfolioPoints(summary?.returnSinceInception),
    maxDrawdown: portfolioPoints(summary?.maxDrawdown), volatility: portfolioPoints(summary?.volatility),
    sharpeRatio: summary?.sharpeRatio, navSeries: navPoints(nav),
    holdings: holdings.map(h => ({ name: cleanText(h.fundName) || h.fundCode || '—', value: normalizeRatio(h.targetWeight) }))
      .sort((a,b) => b.value - a.value),
    allocation: Array.from(weights, ([name, value]) => ({ name, value })),
  }
}

function updateSelection(keys: string[]) {
  const query = { ...route.query }
  for (const [kind, field] of [['fund', 'fundIds'], ['portfolio', 'productIds']]) {
    const ids = keys.filter(key => key.startsWith(kind + '-')).map(key => key.slice(kind.length + 1))
    if (ids.length) query[field] = ids.join(',')
    else delete query[field]
  }
  if (!keys.length) query.fundIds = ''
  pendingKey.value = ''
  void router.replace({ path: route.path, query })
}

function removeEntry(key: string) {
  updateSelection(compareEntries.value.filter(item => item.key !== key).map(item => item.key))
}

function addSelectedProduct() {
  if (!pendingKey.value || compareEntries.value.length >= 4) return
  updateSelection([...compareEntries.value.map(item => item.key), pendingKey.value])
}

function ids(value: unknown, prefix: string) {
  return String(value || '').split(',').filter(id => /^[1-9]\d*$/.test(id)).map(id => prefix + '-' + id)
}

let generation = 0
async function reloadEntries() {
  const request = ++generation
  loading.value = true
  notice.value = ''
  try {
    const selected = new Set([...ids(route.query.fundIds, 'fund'), ...ids(route.query.productIds, 'portfolio')])
    if (!('fundIds' in route.query || 'productIds' in route.query)) {
      options.value.filter(item => item.type === 'fund').slice(0, 2).forEach(item => selected.add(item.key))
      const product = options.value.find(item => item.type === 'portfolio')
      if (product) selected.add(product.key)
    }
    const matched = [...selected].flatMap(key => options.value.filter(item => item.key === key)).slice(0, 4)
    const entries = await Promise.all(matched.map((item, i) =>
      (item.type === 'fund' ? loadFundEntry(item, colors[i]) : loadPortfolioEntry(item, colors[i])).catch(() => null)))
    if (request !== generation) return
    compareEntries.value = entries.filter((item): item is CompareEntry => item != null)
    if (compareEntries.value.length < selected.size) notice.value = '部分产品无法读取或超出 4 只上限，仅显示已获取的产品。'
  } finally {
    if (request === generation) loading.value = false
  }
}

watch(() => route.fullPath, () => { if (options.value.length) void reloadEntries() })
onMounted(async () => {
  try {
    const [funds, portfolios] = await Promise.all([
      collectPages(pageNo => getFunds({ pageNo, pageSize: 100 })),
      collectPages(pageNo => getClientProducts({ pageNo, pageSize: 100, status: 'LISTED' })),
    ])
    options.value = [
      ...funds.map(f => ({key: 'fund-' + f.fundId, type: 'fund' as const, id: f.fundId, name: cleanText(f.fundName), code: f.fundCode})),
      ...portfolios.map(p => ({key: 'portfolio-' + p.productId, type: 'portfolio' as const, id: p.productId, name: cleanText(p.productName), code: p.productCode})),
    ]
    await reloadEntries()
  } finally { loading.value = false }
})
</script>

<style scoped>
.compare-page { display: grid; gap: 18px; min-width: 0; grid-template-columns: minmax(0, 1fr); }
.picker, .name, .holding-row { display: flex; align-items: center; gap: 12px; }
.picker { flex-wrap: wrap; }
.picker h1, h2 { margin: 0; font-size: 18px; font-weight: 600; }
h2 { margin-bottom: 16px; }
.picker .el-button { margin: 0; }
.compare-select { width: min(100%, 380px); }
p, small, .picker span { color: var(--muted); font-size: 13px; line-height: 1.7; margin: 0; }
.table-wrap { overflow-x: auto; }
table { width: 100%; border-collapse: collapse; table-layout: fixed; font-size: 14px; }
th, td { padding: 11px 14px; text-align: left; line-height: 1.5; border-bottom: 1px solid var(--rule); overflow-wrap: anywhere; }
th { font-weight: 500; color: var(--muted); }
th:first-child { width: 152px; }
thead th { background: #f5f6fa; }
.name { color: var(--ink); gap: 8px; }
.name span { width: 10px; height: 10px; flex: none; }
.name .el-button { margin-left: auto; }
.return-up { color: var(--zh-rise); }
.return-down { color: var(--zh-fall); }
.holding-columns { display: grid; grid-template-columns: repeat(auto-fit,minmax(min(220px, 100%),1fr)); gap: 24px; }
.holding-row { justify-content: space-between; padding: 10px 0; border-bottom: 1px solid var(--rule); }
@media print {
  .picker :is(button,.compare-select,span), .name button { display: none; }
  .table-wrap { overflow: visible; }
  table { min-width: 0 !important; font-size: 11px; }
  th:first-child { width: 90px; }
  th, td { padding: 5px; }
}
</style>
