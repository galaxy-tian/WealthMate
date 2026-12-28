<template>
  <div class="client-page fund-market-page">
    <form class="market-filters" @submit.prevent="handleSearch">
      <el-input v-model="filters.keyword" aria-label="关键词搜索" placeholder="输入基金名称或代码" clearable />
      <el-select v-model="selectedFundType" aria-label="基金类型" placeholder="全部类型" clearable>
        <el-option v-for="item in fundTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-select v-model="filters.riskLevel" aria-label="风险等级" placeholder="风险等级" clearable>
        <el-option v-for="item in riskOptions" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-select v-model="selectedTagCodes" multiple collapse-tags collapse-tags-tooltip clearable aria-label="标签筛选" placeholder="标签筛选">
        <el-option v-for="tag in fundTags" :key="tag.tagCode || tag.tagName" :label="cleanText(tag.tagName || tag.tagCode)" :value="tag.tagCode || tag.tagName || ''" />
      </el-select>
      <div class="filter-actions">
        <el-button text @click="handleReset">重置</el-button>
        <el-button native-type="submit" type="primary" :loading="loading">查询</el-button>
      </div>
    </form>

    <div class="market-stats">
      <h2>精选基金</h2>
      <span aria-live="polite">共 {{ total }} 只基金</span>
      <template v-if="isClientMode">
        <button aria-label="查看关注基金" @click="openWatchlist('FUND')">关注基金 {{ watchCount }}</button>
        <button aria-label="查看关注组合" @click="openWatchlist('PORTFOLIO')">关注组合 {{ optionalCount }}</button>
      </template>
      <template v-else>
        <span>关注基金 {{ watchCount }}</span>
        <span>关注组合 {{ optionalCount }}</span>
      </template>
      <button aria-label="查看近月上涨基金" title="按近 1 月收益从高到低排序" @click="openRisingFunds">
        本页近月上涨 {{ risingFundCount }} 只
      </button>
      <label class="fund-order">
        本页排序
        <el-select v-model="sortType" aria-label="排序方式" @change="sortPage">
          <el-option label="近 1 年收益" value="return1y" />
          <el-option label="近 1 月收益" value="return1m" />
          <el-option label="风险等级" value="riskLevel" />
        </el-select>
      </label>
    </div>
    <el-table v-loading="loading" :data="enrichedFunds" row-key="fundId" class="fund-table" empty-text="暂无符合条件的基金">
      <el-table-column width="46" align="center">
        <template #default="{ row }">
          <button class="favorite" :class="{ watched: row.favorite }" :disabled="pendingStars.has(row.fundId)"
            :title="row.favorite ? '取消关注' : '加入关注'" :aria-label="row.favorite ? '取消关注' : '加入关注'"
            :aria-pressed="row.favorite" @click="toggleFavorite(row)">
            <el-icon aria-hidden="true"><StarFilled v-if="row.favorite" /><Star v-else /></el-icon>
          </button>
        </template>
      </el-table-column>
      <el-table-column label="基金名称" min-width="232" show-overflow-tooltip>
        <template #default="{ row }">
          <router-link class="fund-name" :to="fundDetailPath(row.fundId)" title="查看详情">{{ cleanText(row.fundName) }}</router-link>
        </template>
      </el-table-column>
      <el-table-column label="基金代码" prop="fundCode" min-width="92" />
      <el-table-column label="类型" min-width="134" show-overflow-tooltip>
        <template #default="{ row }">{{ categoryDetail(row.fundType) || '—' }}</template>
      </el-table-column>
      <el-table-column label="公司" min-width="142" show-overflow-tooltip>
        <template #default="{ row }">{{ cleanText(row.companyName) || '—' }}</template>
      </el-table-column>
      <el-table-column label="风险等级" min-width="98">
        <template #default="{ row }">{{ riskText(row.riskLevel) }}</template>
      </el-table-column>
      <el-table-column label="近 1 月" min-width="110" align="right">
        <template #default="{ row }">
          <span class="fund-return" :class="returnClass(row.return1m)" :title="formatPercent(row.return1m)">{{ displayReturn(row.return1m) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="近 1 年" min-width="110" align="right">
        <template #default="{ row }">
          <span class="fund-return" :class="returnClass(row.return1y)" :title="formatPercent(row.return1y)">{{ displayReturn(row.return1y) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="净值日期" min-width="118" align="right">
        <template #default="{ row }">{{ row.latestNavDate || '—' }}</template>
      </el-table-column>
      <el-table-column label="最新净值" min-width="116" align="right">
        <template #default="{ row }">{{ row.latestNav ? formatDecimal(row.latestNav) : '—' }}</template>
      </el-table-column>
      <el-table-column v-if="!isClientMode" label="操作" align="right" width="128">
        <template #default="{ row }">
          <el-button link type="primary" @click="addToResearchBasket(row)">加入研究组合</el-button>
        </template>
      </el-table-column>
    </el-table>
    <div class="pagination-wrap">
      <el-pagination v-model:current-page="filters.pageNo" v-model:page-size="filters.pageSize"
        layout="total, sizes, prev, pager, next, jumper" :page-sizes="[8, 10, 20, 50]" :total="total"
        @current-change="loadFunds" @size-change="loadFunds" />
    </div>

    <div class="market-supplement">
      <section>
        <h2>全部基金分类</h2>
        <button v-for="item in fundTypeDistribution" :key="item.name" class="topic-row" @click="selectType(item.name)">
          {{ item.name }} <span>{{ item.value }} 只</span>
        </button>
        <p v-if="!fundTypeDistribution.length">暂无分类数据</p>
      </section>
      <ChartCard title="基金分类分布" description="按基金类型聚合"
        :option="fundTypeChart" :empty="!fundTypeDistribution.length" height="236" />
      <section>
        <h2>最近浏览</h2>
        <div class="recent-row"><span>基金名称</span><span>基金代码</span></div>
        <router-link v-for="item in recent" :key="item.fundId"
          class="recent-row" :to="fundDetailPath(item.fundId)">
          <span>{{ cleanText(item.fundName) }}</span>
          <span>{{ item.fundCode }}</span>
        </router-link>
        <p v-if="!recent.length">暂无最近浏览</p>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { getStoredWatchlist, toggleWatchItem } from '@/api/watchlist'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Star, StarFilled } from '@element-plus/icons-vue'
import ChartCard from '@/components/chart/ChartCard.vue'
import { useUserStore } from '@/stores/user'
import { collectPages } from '@/utils/searchPages'
import { categoryDetail, category, recentFunds } from './fundDisplay'
import { addFundsToResearchBasket, createResearchBasket, getFundAnalytics, getFunds, getFundTags, getResearchBaskets } from '@/api/fund'
import { createPieOption } from '@/utils/chartOptions'
import { formatDecimal, cleanText, filterDisplayRecords, formatPercent, riskText, toNumber } from '@/utils/format'
import type { FundListItem, FundTag } from '@/types/fund'

import type { EChartsOption } from 'echarts'

interface EnrichedFund extends FundListItem {
  return1m?: number | null
  return1y?: number | null
  latestNav?: number | null
  latestNavDate?: string | null
  favorite?: boolean
}

const loading = ref(false)
const route = useRoute()
const router = useRouter()
const total = ref(0)
const enrichedFunds = ref<EnrichedFund[]>([])
const fundTags = ref<FundTag[]>([])
const recent = recentFunds(useUserStore().userId)
const fundTypeDistribution = ref<Array<{ name: string; value: number }>>([])
const sortType = ref('return1y')
const watchCount = ref(0)
const optionalCount = ref(0)
const selectedFundType = ref('')
const selectedTagCodes = ref<string[]>([])
const isClientMode = computed(() => route.path.startsWith('/client/'))
const risingFundCount = computed(() => enrichedFunds.value.filter(item => toNumber(item.return1m) > 0).length)

const filters = reactive({
  keyword: '',
  riskLevel: '' as number | '',
  pageNo: 1,
  pageSize: 8,
})

const fundTypeOptions = computed(() => [
  { label: '全部类型', value: '' },
  ...fundTypeDistribution.value.map(({ name }) => ({ label: name, value: name })),
])

const riskOptions = [
  { label: '全部风险等级', value: '' },
  { label: '低风险', value: 1 },
  { label: '中低风险', value: 2 },
  { label: '中风险', value: 3 },
  { label: '中高风险', value: 4 },
  { label: '高风险', value: 5 },
]

const fundTypeChart = computed<EChartsOption>(() =>
  createPieOption(
    '基金数量',
    fundTypeDistribution.value,
  ),
)

function returnClass(value?: number | null) {
  if (value == null || Math.abs(value) < 0.005) return ''
  return value > 0 ? 'return-up' : 'return-down'
}

function displayReturn(value?: number | null) {
  if (value == null || !Number.isFinite(value)) return '—'
  if (Math.abs(value) < 0.005) return '0.00%'
  return (value > 0 ? '+' : '') + value.toFixed(2) + '%'
}

async function enrichFund(item: FundListItem): Promise<EnrichedFund> {
  try {
    const res = await getFundAnalytics(item.fundId, { days: 30 })
    return {
      ...item,
      return1m: res.data?.returnMetrics?.return1m,
      return1y: res.data?.returnMetrics?.return1y,
      latestNav: res.data?.latestNav?.nav,
      latestNavDate: res.data?.latestNav?.navDate?.slice(0, 10),
    }
  } catch {
    return item
  }
}

let requestId = 0
async function loadFunds() {
  const request = ++requestId
  loading.value = true
  try {
    const res = await getFunds({
      keyword: filters.keyword || undefined,
      fundType: selectedFundType.value || undefined,
      riskLevel: filters.riskLevel || undefined,
      tagCodes: selectedTagCodes.value.length ? selectedTagCodes.value : undefined,
      pageNo: filters.pageNo,
      pageSize: filters.pageSize,
    })
    if (request !== requestId) return
    const list = filterDisplayRecords(res.data?.records || [], ['fundCode', 'fundName', 'companyName'])
    const [enriched, favorites] = await Promise.all([Promise.all(list.map(enrichFund)), getStoredWatchlist()])
    if (request !== requestId) return
    total.value = res.data?.total || 0
    const ids = new Set(favorites.filter(item => item.type === 'FUND').map(item => item.id))
    watchCount.value = ids.size
    optionalCount.value = favorites.filter(item => item.type === 'PORTFOLIO').length
    enriched.forEach(item => { item.favorite = ids.has(item.fundId) })
    enrichedFunds.value = enriched
    sortPage()
  } finally {
    if (request === requestId) loading.value = false
  }
}

function sortPage() {
  const field = sortType.value as 'return1y' | 'return1m' | 'riskLevel'
  enrichedFunds.value = [...enrichedFunds.value].sort((left, right) => {
    const a = left[field], b = right[field]
    if (a == null || b == null) return Number(a == null) - Number(b == null)
    return field === 'riskLevel' ? a - b : b - a
  })
}

async function loadCharts() {
  const all = await collectPages(pageNo => getFunds({ pageNo, pageSize: 100 }))
  const counts = new Map<string, number>()
  for (const fund of all) {
    const type = category(fund.fundType)
    counts.set(type, (counts.get(type) || 0) + 1)
  }
  fundTypeDistribution.value = [...counts].map(([name, value]) => ({ name, value }))
}

async function loadTags() {
  const res = await getFundTags()
  fundTags.value = filterDisplayRecords(res.data || [], ['tagCode', 'tagName', 'tagType'])
}

function handleSearch() {
  filters.pageNo = 1
  loadFunds()
}

function selectType(type: string) {
  selectedFundType.value = type
  handleSearch()
}

function openWatchlist(type: 'FUND' | 'PORTFOLIO') {
  if (!isClientMode.value) return
  router.push({ path: '/client/watchlist', query: { type } })
}

function openRisingFunds() {
  if (route.query.sort === 'return1m') {
    sortType.value = 'return1m'
    sortPage()
    return
  }
  router.push({
    path: isClientMode.value ? '/client/funds' : '/funds',
    query: { sort: 'return1m' },
  })
}

function syncRouteSort() {
  const querySort = route.query.sort
  sortType.value = typeof querySort === 'string' && ['return1m', 'return1y', 'riskLevel'].includes(querySort) ? querySort : 'return1y'
}

function handleReset() {
  filters.keyword = ''
  selectedFundType.value = ''
  selectedTagCodes.value = []
  filters.riskLevel = ''
  sortType.value = 'return1y'
  filters.pageNo = 1
  if (Object.keys(route.query).length) router.replace({ query: {} })
  loadFunds()
}

const pendingStars = reactive(new Set<number>())
async function toggleFavorite(row: EnrichedFund) {
  if (pendingStars.has(row.fundId)) return
  pendingStars.add(row.fundId)
  try {
    const next = await toggleWatchItem('FUND', row.fundId)
    if (next !== row.favorite) watchCount.value += next ? 1 : -1
    row.favorite = next
    ElMessage.success(next ? '已加入关注' : '已取消关注')
  } finally { pendingStars.delete(row.fundId) }
}

function fundDetailPath(fundId: number) {
  return isClientMode.value ? `/client/funds/${fundId}` : `/funds/${fundId}`
}

async function addToResearchBasket(row: EnrichedFund) {
  const basketName = '基金研究备选组合'
  const basketRes = await getResearchBaskets({ keyword: basketName, pageNo: 1, pageSize: 10 })
  const basket = (basketRes.data?.records || []).find((item) => cleanText(item.basketName) === basketName)
  if (basket?.basketId) {
    await addFundsToResearchBasket(basket.basketId, [row.fundId])
  } else {
    await createResearchBasket({
      basketName,
      description: '从基金市场筛选后加入的投研备选基金。',
      fundIds: [row.fundId],
    })
  }
  ElMessage.success('已加入研究组合')
}

watch(() => route.query.sort, () => {
  syncRouteSort()
  filters.pageNo = 1
  loadFunds()
})

onMounted(() => {
  syncRouteSort()
  loadFunds()
  loadCharts()
  loadTags()
})
</script>

<style scoped>
.fund-market-page { min-width: 0; font-size: 14px; color: var(--ink); }
.market-filters {
  display: grid;
  grid-template-columns: minmax(210px, 380px) minmax(120px, 150px) minmax(138px, 150px) minmax(140px, 200px) max-content;
  gap: 12px;
  align-items: center;
  margin-bottom: 18px;
}
.market-filters :deep(.el-input__wrapper),
.market-filters :deep(.el-select__wrapper),
.market-filters :deep(.el-button) { min-height: 36px; }
.filter-actions, .market-stats, .fund-order {
  display: flex;
  align-items: center;
  gap: 12px;
}
.filter-actions :deep(.el-button + .el-button) { margin-left: 0; }

.market-stats {
  flex-wrap: wrap;
  gap: 8px 22px;
  margin-bottom: 10px;
  color: var(--muted);
}
.market-stats h2, .market-supplement h2 { margin: 0; font-size: 16px; font-weight: 600; }
.market-stats button, .topic-row, .favorite {
  font: inherit;
  border: none;
  padding: 0;
  background: transparent;
  color: var(--fp);
  cursor: pointer;
}
.market-stats button:hover, .fund-name:hover { text-decoration: underline; text-underline-offset: 4px; }
.fund-order { margin-left: auto; }
.fund-order .el-select { width: 146px; }
.favorite {
  display: grid;
  place-items: center;
  width: 24px;
  height: 24px;
  color: #8794aa;
  font-size: 19px;
}
.favorite.watched, .favorite:hover { color: #df981e; }
.favorite:disabled { opacity: .55; cursor: progress; }
.fund-table .fund-name { color: var(--ink); text-decoration: none; }
.fund-table .fund-name:hover { color: var(--fp); }
.fund-return { white-space: nowrap; font-variant-numeric: tabular-nums; }
.return-up { color: var(--zh-rise); }
.return-down { color: var(--zh-fall); }
.pagination-wrap {
  display: flex;
  justify-content: safe flex-end;
  overflow: auto;
  margin-block: 16px 24px;
  padding-bottom: 4px;
}
.market-supplement {
  display: grid;
  gap: 24px;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1.25fr) minmax(0, 1.25fr);
}
.market-supplement section { border-top: 1px solid var(--rule); }
.market-supplement h2 { padding: 14px 0 10px; }
.topic-row, .recent-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  width: 100%;
  padding: 10px 0;
  text-decoration: none;
  color: var(--ink);
  border-bottom: 1px solid var(--rule);
}
.topic-row span, .recent-row span:last-child, div.recent-row { color: var(--muted); }
.recent-row span:first-child { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.topic-row:hover, a.recent-row:hover { color: var(--fp); }
@media (max-width: 1160px) {
  .market-filters { grid-template-columns: 1.6fr repeat(3, minmax(0, 1fr)); }

  .filter-actions { grid-column: span 2; justify-content: flex-end; }
}
@media (max-width: 860px) {
  .market-filters { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .filter-actions { grid-column: auto; }
  .market-supplement { grid-template-columns: minmax(0, 1fr); }
  .market-stats { gap: 8px 16px; }
}
@media (max-width: 490px) {
  .market-filters > :first-child, .market-filters > :nth-child(4), .filter-actions { grid-column: span 2; }
  .fund-order { margin-left: 0; }
}
</style>
