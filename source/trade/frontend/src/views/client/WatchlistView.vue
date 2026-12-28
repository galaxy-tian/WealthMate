<template>
  <div class="client-flow-page watchlist-page" v-loading="loading">
    <div class="flow-title-row">
      <div>
        <h1>我的关注</h1>
        <p>关注基金和投顾组合，统一查看收益和风险表现。</p>
      </div>
      <SourceTag source="账户关注列表" />
    </div>

    <el-card class="watch-summary flow-card" shadow="never">
      <div class="summary-metrics">
        <div><span>全部关注</span><strong>{{ stats.total }}</strong></div>
        <div><span>关注基金</span><strong>{{ stats.fundCount }}</strong></div>
        <div><span>关注组合</span><strong>{{ stats.portfolioCount }}</strong></div>
        <div><span>最近上涨</span><strong class="return-up">{{ stats.todayUp }}</strong></div>
        <div><span>最近下跌</span><strong class="return-down">{{ stats.todayDown }}</strong></div>
      </div>
      <BaseChart :option="summaryTrendOption" :empty="items.length === 0" height="120" />
    </el-card>

    <el-tabs v-model="activeType" class="watch-tabs">
      <el-tab-pane label="全部关注" name="ALL" />
      <el-tab-pane label="基金" name="FUND" />
      <el-tab-pane label="投顾组合" name="PORTFOLIO" />
      <el-tab-pane label="未开发的策略" name="STRATEGY" />
    </el-tabs>

    <el-card class="flow-card watch-toolbar" shadow="never">
      <el-input v-model="keyword" clearable :prefix-icon="Search" placeholder="搜索名称/代码" />
      <el-select v-model="sortBy" placeholder="排序方式">
        <el-option label="最新关注" value="time" />
        <el-option label="近 1 月收益" value="return1m" />
        <el-option label="近 1 年收益" value="return1y" />
      </el-select>
    </el-card>

    <DataTable
      v-model:pageNo="pageNo"
      v-model:pageSize="pageSize"
      :rows="paginatedItems"
      :total="filteredItems.length"
      :page-sizes="[10]"
      :loading="loading"
      row-key="key"
    >
      <el-table-column label="名称" min-width="240">
        <template #default="{ row }">
          <div class="watch-name">
            <span :class="row.type === 'FUND' ? 'fund-cover' : 'portfolio-cover'">{{ row.type === 'FUND' ? '基金' : '组合' }}</span>
            <div>
              <strong>{{ row.name }}</strong>
              <em>{{ row.code }} · {{ row.category }}</em>
            </div>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="类型" width="110">
        <template #default="{ row }"><el-tag effect="light" round>{{ row.type === 'FUND' ? '基金' : '组合' }}</el-tag></template>
      </el-table-column>
      <el-table-column label="风险等级" width="130">
        <template #default="{ row }"><ProductRiskBadge :value="row.riskLevel" /></template>
      </el-table-column>
      <el-table-column label="净值/最新值" width="130">
        <template #default="{ row }">{{ formatDecimal(row.latestNav) }}</template>
      </el-table-column>
      <el-table-column label="近 1 月" width="120">
        <template #default="{ row }"><span :class="returnClass(row.return1m)">{{ formatPercent(row.return1m) }}</span></template>
      </el-table-column>
      <el-table-column label="近 1 年" width="120">
        <template #default="{ row }"><span :class="returnClass(row.return1y)">{{ formatPercent(row.return1y) }}</span></template>
      </el-table-column>
      <el-table-column label="走势" min-width="180">
        <template #default="{ row }"><BaseChart :option="miniTrendOption(row)" :empty="row.trend.length === 0" height="58" /></template>
      </el-table-column>
      <el-table-column label="操作" width="160" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="$router.push(row.detailPath)">详情</el-button>
          <el-button link type="danger" @click="cancelWatch(row)">取消关注</el-button>
        </template>
      </el-table-column>
    </DataTable>

    <EmptyState
      v-if="!loading && filteredItems.length === 0"
      :description="activeType === 'STRATEGY' ? '策略关注功能尚未开放' : '暂无关注产品'"
      :hint="activeType === 'STRATEGY' ? '策略管理功能完善后将开放关注入口。' : '可从基金详情页或组合详情页加入关注。'"
    />

    <el-card class="flow-card" shadow="never">
      <template #header>
        <div class="flow-card__header">
          <span>推荐关注</span>
          <SourceTag source="/api/funds + /api/portfolio-products" />
        </div>
      </template>
      <div class="recommend-list">
        <div v-for="item in recommendations" :key="item.key" class="recommend-watch-card">
          <span :class="item.type === 'FUND' ? 'fund-cover' : 'portfolio-cover'">{{ item.type === 'FUND' ? '基金' : '组合' }}</span>
          <div>
            <strong>{{ item.name }}</strong>
            <em>{{ item.code }} · {{ item.category }}</em>
          </div>
          <el-button plain type="primary" @click="watchRecommended(item)">关注</el-button>
        </div>
      </div>
      <EmptyState v-if="recommendations.length === 0" description="暂无推荐关注" />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { useRoute } from 'vue-router'
import BaseChart from '@/components/chart/BaseChart.vue'
import DataTable from '@/components/table/DataTable.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import ProductRiskBadge from '@/components/product/ProductRiskBadge.vue'
import { getFunds } from '@/api/fund'
import { getClientProducts } from '@/api/portfolio'
import { addWatchItem, getHydratedWatchlist, getWatchlistStats, removeWatchItem } from '@/api/watchlist'
import { formatDecimal, cleanText, formatPercent, fundTypeText, productTypeText, toNumber } from '@/utils/format'
import type { WatchlistItem, WatchlistItemType } from '@/types/watchlist'
import type { EChartsOption } from 'echarts'

interface RecommendationItem {
  key: string
  type: WatchlistItemType
  id: number
  name: string
  code?: string
  category?: string
}

const loading = ref(false)
const route = useRoute()
const items = ref<WatchlistItem[]>([])
const recommendations = ref<RecommendationItem[]>([])
const activeType = ref<'ALL' | 'FUND' | 'PORTFOLIO' | 'STRATEGY'>('ALL')
const pageNo = ref(1)
const pageSize = ref(10)

function syncRouteType() {
  const queryType = route.query.type
  activeType.value = queryType === 'FUND' || queryType === 'PORTFOLIO' || queryType === 'STRATEGY' ? queryType : 'ALL'
}
const keyword = ref('')
const sortBy = ref('time')

const stats = computed(() => getWatchlistStats(items.value))

const filteredItems = computed(() => {
  const searchText = keyword.value.trim().toLowerCase()
  const filtered = items.value.filter((item) => {
    const typeMatched = activeType.value === 'ALL' || item.type === activeType.value
    const keywordMatched = !searchText || `${item.name}${item.code}`.toLowerCase().includes(searchText)
    return typeMatched && keywordMatched
  })
  return filtered.slice().sort((a, b) => {
    if (sortBy.value === 'return1m') return toNumber(b.return1m) - toNumber(a.return1m)
    if (sortBy.value === 'return1y') return toNumber(b.return1y) - toNumber(a.return1y)
    return String(b.addedAt).localeCompare(String(a.addedAt))
  })
})

const paginatedItems = computed(() => {
  const start = (pageNo.value - 1) * pageSize.value
  return filteredItems.value.slice(start, start + pageSize.value)
})

const summaryTrendOption = computed<EChartsOption>(() => {
  const first = items.value.find((item) => item.trend.length)?.trend || []
  return {
    tooltip: { trigger: 'axis' },
    grid: { left: 28, right: 18, top: 14, bottom: 18 },
    xAxis: { type: 'category', show: false, data: first.map((item) => item.date) },
    yAxis: { type: 'value', show: false },
    series: [{ type: 'line', smooth: true, areaStyle: { color: 'rgba(37, 99, 235, 0.12)' }, data: first.map((item) => item.value), color: '#5931b5' }],
  }
})

function miniTrendOption(row: WatchlistItem): EChartsOption {
  return {
    grid: { left: 2, right: 2, top: 8, bottom: 8 },
    xAxis: { type: 'category', show: false, data: row.trend.map((item) => item.date) },
    yAxis: { type: 'value', show: false, scale: true },
    series: [{ type: 'line', smooth: true, showSymbol: false, data: row.trend.map((item) => item.value), color: '#5931b5' }],
  }
}

function returnClass(value?: number | null) {
  return toNumber(value) >= 0 ? 'return-up' : 'return-down'
}

async function cancelWatch(row: WatchlistItem) {
  await removeWatchItem(row.type, row.id)
  items.value = items.value.filter((item) => item.key !== row.key)
  ElMessage.success('已取消关注')
}

async function watchRecommended(item: RecommendationItem) {
  await addWatchItem(item.type, item.id)
  ElMessage.success('已加入关注')
  loadWatchlist()
}

async function loadRecommendations() {
  const [fundRes, portfolioRes] = await Promise.allSettled([
    getFunds({ pageNo: 1, pageSize: 4 }),
    getClientProducts({ pageNo: 1, pageSize: 10, status: 'LISTED' }),
  ])
  const fundItems =
    fundRes.status === 'fulfilled'
      ? (fundRes.value.data?.records || []).map((item) => ({
          key: `rec-fund-${item.fundId}`,
          type: 'FUND' as const,
          id: item.fundId,
          name: cleanText(item.fundName),
          code: item.fundCode,
          category: fundTypeText(item.fundType) || '基金',
        }))
      : []
  const portfolioItems =
    portfolioRes.status === 'fulfilled'
      ? (portfolioRes.value.data?.records || []).map((item) => ({
          key: `rec-portfolio-${item.productId}`,
          type: 'PORTFOLIO' as const,
          id: item.productId,
          name: cleanText(item.productName),
          code: item.productCode,
          category: productTypeText(item.productType) || '投顾组合',
        }))
      : []
  const watched = new Set(items.value.map((item) => item.key))
  recommendations.value = [...fundItems, ...portfolioItems].filter((item) => !watched.has(`${item.type}-${item.id}`)).slice(0, 4)
}

async function loadWatchlist() {
  loading.value = true
  try {
    items.value = await getHydratedWatchlist()
    await loadRecommendations()
  } finally {
    loading.value = false
  }
}

watch(() => filteredItems.value.length, total => {
  pageNo.value = Math.min(pageNo.value, Math.max(1, Math.ceil(total / pageSize.value)))
})
watch(() => route.query.type, () => {
  syncRouteType()
  pageNo.value = 1
})
watch([activeType, keyword, sortBy], () => {
  pageNo.value = 1
})

onMounted(() => {
  syncRouteType()
  loadWatchlist()
})
</script>

<style scoped>
.watch-summary :deep(.el-card__body) {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 320px;
  gap: 24px;
  align-items: center;
}

.summary-metrics {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 12px;
}

.summary-metrics div {
  padding: 16px;
  border-right: 1px solid #eef2f7;
  text-align: center;
}

.summary-metrics span,
.summary-metrics strong {
  display: block;
}

.summary-metrics span {
  color: #64748b;
}

.summary-metrics strong {
  margin-top: 12px;
  color: #211d32;
  font-size: 26px;
}

.watch-toolbar :deep(.el-card__body) {
  display: grid;
  grid-template-columns: minmax(280px, 1fr) 180px auto;
  gap: 12px;
}

.watch-name {
  display: flex;
  align-items: center;
  gap: 12px;
}

.fund-cover, .portfolio-cover {
  color: var(--muted);
  font-size: 13px;
  white-space: nowrap;
}
.watch-name strong,
.watch-name em {
  display: block;
}

.watch-name strong {
  color: #211d32;
}

.watch-name em {
  margin-top: 4px;
  color: #64748b;
  font-style: normal;
}

.recommend-list {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.recommend-watch-card {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  gap: 12px;
  align-items: center;
  padding: 12px 0;
}

.recommend-watch-card strong,
.recommend-watch-card em {
  display: block;
}

.recommend-watch-card em {
  margin-top: 4px;
  color: #64748b;
  font-style: normal;
  font-size: 12px;
}

@media (max-width: 1280px) {
  .watch-summary :deep(.el-card__body),
  .summary-metrics,
  .watch-toolbar :deep(.el-card__body),
  .recommend-list {
    grid-template-columns: 1fr;
  }
}
</style>
