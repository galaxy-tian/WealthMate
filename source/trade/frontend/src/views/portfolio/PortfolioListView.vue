<template>
  <div class="client-page portfolio-list-page">
    <form class="portfolio-filters" @submit.prevent="handleSearch">
      <el-input v-model="filters.keyword" placeholder="输入组合名称或代码" aria-label="关键词搜索" clearable />
      <el-select v-model="filters.riskLevel" aria-label="风险等级" placeholder="风险等级" clearable>
        <el-option v-for="risk in riskOptions" :key="risk.value" :value="risk.value" :label="risk.label" />
      </el-select>
      <div class="filter-actions">
        <el-button text @click="handleReset">重置</el-button>
        <el-button type="primary" :loading="loading" native-type="submit">查询</el-button>
      </div>
    </form>

    <div class="portfolio-results">
      <div class="results-heading">
        <h1>投顾组合</h1>
        <span aria-live="polite">共 {{ total }} 只</span>
      </div>
      <label class="portfolio-order">
        本页排序
        <el-select v-model="sortType" aria-label="排序方式" @change="sortPage">
          <el-option label="成立以来收益" value="returnSinceInception" />
          <el-option label="近 1 年收益" value="return1y" />
          <el-option label="最大回撤" value="maxDrawdown" />
        </el-select>
      </label>
    </div>
    <el-table v-loading="loading" :data="enrichedProducts" row-key="productId" empty-text="暂无组合产品">
      <el-table-column width="44" align="center">
        <template #default="{ row }">
          <button class="favorite" :class="{ watched: watched.has(row.productId) }"
            :title="watched.has(row.productId) ? '取消关注' : '加入关注'"
            :aria-label="watched.has(row.productId) ? '取消关注' : '加入关注'"
            :aria-pressed="watched.has(row.productId)" :disabled="pending.has(row.productId)"
            @click="toggleFavorite(row.productId)">
            <el-icon aria-hidden="true"><StarFilled v-if="watched.has(row.productId)" /><Star v-else /></el-icon>
          </button>
        </template>
      </el-table-column>
      <el-table-column label="组合名称" min-width="208" show-overflow-tooltip>
        <template #default="{ row }">
          <router-link class="portfolio-name" :to="'/portfolios/' + row.productId">{{ cleanText(row.productName) }}</router-link>
        </template>
      </el-table-column>
      <el-table-column label="代码" prop="productCode" min-width="128" show-overflow-tooltip />
      <el-table-column label="类型" min-width="120" show-overflow-tooltip>
        <template #default="{ row }">{{ productTypeText(row.productType) }}</template>
      </el-table-column>
      <el-table-column label="风险等级" width="98">
        <template #default="{ row }">{{ riskText(row.riskLevel) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="92">
        <template #default="{ row }"><StatusTag :value="row.status" /></template>
      </el-table-column>
      <el-table-column label="成立以来收益" min-width="118" align="right">
        <template #default="{ row }">
          <span :class="returnClass(row.summary?.returnSinceInception)">{{ summaryPercent(row.summary, 'returnSinceInception') }}</span>
        </template>
      </el-table-column>
      <el-table-column label="近 1 年收益" min-width="112" align="right">
        <template #default="{ row }">
          <span :class="returnClass(row.summary?.return1y)">{{ summaryPercent(row.summary, 'return1y') }}</span>
        </template>
      </el-table-column>
      <el-table-column label="最大回撤" min-width="104" align="right">
        <template #default="{ row }">{{ summaryPercent(row.summary, 'maxDrawdown') }}</template>
      </el-table-column>
      <el-table-column label="操作" align="right" width="92">
        <template #default="{ row }">
          <el-button link type="primary" @click="$router.push('/portfolios/' + row.productId)">查看详情</el-button>
        </template>
      </el-table-column>
      <el-table-column type="expand" width="38">
        <template #default="{ row }">
          <p class="portfolio-note">{{ cleanText(row.description) || '暂无组合说明' }}</p>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination-wrap">
      <el-pagination
        v-model:current-page="filters.pageNo"
        v-model:page-size="filters.pageSize"
        background
        layout="total, sizes, prev, pager, next, jumper"
        :page-sizes="[6, 9, 12, 24]"
        :total="total"
        @current-change="loadList"
        @size-change="loadList"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, onUnmounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Star, StarFilled } from '@element-plus/icons-vue'
import StatusTag from '@/components/common/StatusTag.vue'
import { getStoredWatchlist, toggleWatchItem } from '@/api/watchlist'
import { portfolioPercent } from './productDisplay'
import { getClientProducts } from '@/api/portfolio'
import { cleanText, filterDisplayRecords, productTypeText, riskText, toNumber } from '@/utils/format'
import type { PortfolioPerformanceSummary, PortfolioProduct } from '@/types/portfolio'

interface EnrichedProduct extends PortfolioProduct {
  summary?: PortfolioPerformanceSummary | null
}

const loading = ref(false)
const total = ref(0)
const sortType = ref('returnSinceInception')
const enrichedProducts = ref<EnrichedProduct[]>([])

const filters = reactive({
  keyword: '',
  riskLevel: '',
  pageNo: 1,
  pageSize: 6,
})

const riskOptions = [
  { label: '全部风险等级', value: '' },
  { label: '低风险', value: 'LOW' },
  { label: '中低风险', value: 'MEDIUM_LOW' },
  { label: '中风险', value: 'MEDIUM' },
  { label: '中高风险', value: 'MEDIUM_HIGH' },
  { label: '高风险', value: 'HIGH' },
]

function returnClass(value?: number | null) {
  return toNumber(value) > 0 ? 'return-up' : toNumber(value) < 0 ? 'return-down' : ''
}

function hasPerformance(summary?: PortfolioPerformanceSummary | null) {
  return Boolean(summary?.latestDate || summary?.latestNav)
}

function summaryPercent(summary: PortfolioPerformanceSummary | null | undefined, field: 'return1y' | 'returnSinceInception' | 'maxDrawdown') {
  if (!hasPerformance(summary)) return '暂无业绩'
  const value = summary?.[field]
  return field === 'maxDrawdown' && value != null ? Math.abs(value * 100).toFixed(2) + '%' : portfolioPercent(value)
}

async function loadList() {
  loading.value = true
  try {
    const [favorites, res] = await Promise.all([getStoredWatchlist(), getClientProducts({
      keyword: filters.keyword || undefined,
      riskLevel: filters.riskLevel || undefined,
      status: 'LISTED',
      pageNo: filters.pageNo,
      pageSize: filters.pageSize,
    })])
    watched.value = new Set(favorites.filter(row => row.type === 'PORTFOLIO').map(row => row.id))
    const displayRecords = filterDisplayRecords(res.data?.records || [], ['productCode', 'productName', 'description'])
    total.value = Number(res.data?.total || displayRecords.length)
    enrichedProducts.value = displayRecords
    sortPage()
  } finally {
    loading.value = false
  }
}

function sortPage() {
  const field = sortType.value as 'returnSinceInception' | 'return1y' | 'maxDrawdown'
  enrichedProducts.value = [...enrichedProducts.value].sort((left, right) => {
    const a = left.summary?.[field]
    const b = right.summary?.[field]
    if (a == null || b == null) return Number(a == null) - Number(b == null)
    return field === 'maxDrawdown' ? Math.abs(a) - Math.abs(b) : b - a
  })
}

function handleSearch() {
  filters.pageNo = 1
  loadList()
}

function handleReset() {
  filters.keyword = ''
  filters.riskLevel = ''
  sortType.value = 'returnSinceInception'
  filters.pageNo = 1
  loadList()
}

const watched = ref(new Set<number>())
const pending = ref(new Set<number>())
async function toggleFavorite(id: number) {
  if (pending.value.has(id)) return
  pending.value.add(id)
  try {
    const next = await toggleWatchItem('PORTFOLIO', id)
    if (next) watched.value.add(id)
    else watched.value.delete(id)
    ElMessage.success(next ? '已加入关注' : '已取消关注')
  } finally { pending.value.delete(id) }
}

onMounted(loadList)
function fpRefetch(){if(!document.hidden&&!document.querySelector('.el-dialog,.el-message-box,.el-loading-mask')&&!['INPUT','TEXTAREA'].includes(document.activeElement?.tagName||''))void loadList()}
window.addEventListener('focus',fpRefetch)
onUnmounted(()=>window.removeEventListener('focus',fpRefetch))
</script>

<style scoped>
.portfolio-list-page {
  min-width: 0;
  font-size: 14px;
}
.portfolio-filters {
  display: grid;
  grid-template-columns: minmax(220px, 380px) 170px auto;
  align-items: center;
  gap: 12px;
  margin-bottom: 20px;
}
.portfolio-filters :deep(.el-input__wrapper),
.portfolio-filters :deep(.el-select__wrapper),
.portfolio-filters :deep(.el-button) { min-height: 36px; }
.portfolio-results,
.results-heading,
.portfolio-order,
.filter-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}
.filter-actions .el-button + .el-button { margin-left: 0; }
.portfolio-results {
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 6px 12px;
  color: var(--muted);
  margin-bottom: 10px;
}
.portfolio-list-page .portfolio-results h1 {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  line-height: 26px;
}
.portfolio-order .el-select { width: 162px; }
.portfolio-list-page .portfolio-name {
  color: var(--ink);
  text-decoration: none;
}
.portfolio-list-page .portfolio-name:hover { color: var(--fp); }
.portfolio-note { margin: 4px 20px; color: var(--muted); line-height: 1.7; }
.favorite {
  display: grid;
  place-items: center;
  width: 24px;
  height: 24px;
  border: 0;
  padding: 0;
  background: transparent;
  cursor: pointer;
  color: #8794aa;
  font-size: 19px;
}
.favorite.watched, .favorite:hover { color: #e49b22; }
.favorite:disabled { cursor: progress; opacity: .6; }
.return-up { color: var(--zh-rise); }
.return-down { color: var(--zh-fall); }
.pagination-wrap {
  display: flex;
  justify-content: safe flex-end;
  overflow-x: auto;
  margin-top: 16px;
  padding-bottom: 4px;
}
@media (max-width: 880px) {
  .portfolio-filters { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 530px) {
  .portfolio-filters > :first-child, .filter-actions { grid-column: 1 / -1; }
  .filter-actions { justify-content: flex-end; }
  .portfolio-order .el-select { width: 142px; }
}
</style>
