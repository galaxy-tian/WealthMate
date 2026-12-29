<template>
  <section class="panel factor-overview-page">
    <div class="factor-filter-grid">
      <el-select v-model="query.fundCode" filterable clearable placeholder="基金选择" style="width: 100%" @change="handleSearch" @visible-change="loadFunds">
        <el-option v-for="fund in funds" :key="fund.fundCode" :label="fund.fundName" :value="fund.fundCode" />
      </el-select>
      <el-select v-model="query.factorId" filterable clearable placeholder="因子选择" style="width: 100%" @change="handleSearch">
        <el-option v-for="factor in factorOptions" :key="factor.id" :label="factor.name" :value="factor.id" />
      </el-select>
      <el-date-picker v-model="query.dateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" @change="handleSearch" />
      <div class="factor-filter-actions">
        <el-button link @click="resetFilter">重置</el-button>
        <el-button type="primary" :loading="loading" @click="handleSearch">查询</el-button>
        <el-button :icon="Download" :disabled="!rows.length" @click="openExport">导出数据</el-button>
      </div>
    </div>

    <!-- 导出数据弹窗 -->
    <el-dialog v-model="exportVisible" title="导出数据" width="min(560px, 94vw)" append-to-body class="export-dialog">
      <div class="export-body">
        <div class="export-field">
          <div class="export-label">日期区间</div>
          <el-date-picker
            v-model="exportForm.dateRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            clearable
            style="width: 100%"
          />
          <div class="export-hint">留空则导出全部日期；区间含端点。</div>
        </div>

        <div class="export-field">
          <div class="export-label">
            <span>导出列</span>
            <el-checkbox
              class="export-check-all"
              :model-value="allColumnsChecked"
              :indeterminate="someColumnsChecked"
              @change="toggleAllColumns"
            >全选</el-checkbox>
          </div>
          <el-checkbox-group v-model="exportForm.columns" class="export-columns">
            <el-checkbox v-for="col in EXPORT_COLUMNS" :key="col.key" :value="col.key" :label="col.key">{{ col.label }}</el-checkbox>
          </el-checkbox-group>
        </div>

        <div class="export-field">
          <div class="export-label">导出格式</div>
          <el-radio-group v-model="exportForm.format" class="export-format-group">
            <el-radio v-for="fmt in EXPORT_FORMATS" :key="fmt.key" :value="fmt.key" border size="small">{{ fmt.label }}</el-radio>
          </el-radio-group>
        </div>

        <div class="export-summary">
          当前查询结果共 <strong>{{ rows.length }}</strong> 条<template v-if="exportPreviewCount !== rows.length">，按所选日期过滤后 <strong>{{ exportPreviewCount }}</strong> 条</template>
        </div>
      </div>
      <template #footer>
        <el-button @click="resetExport">重置</el-button>
        <el-button @click="exportVisible = false">取消</el-button>
        <el-button
          type="primary"
          :disabled="!exportForm.columns.length || !exportPreviewCount"
          @click="confirmExport"
        >导出 {{ exportPreviewCount }} 条</el-button>
      </template>
    </el-dialog>

    <div class="factor-content-grid">
      <aside class="factor-tree">
        <el-input v-model="treeKeyword" placeholder="搜索因子树" clearable />
        <el-tree
          ref="treeRef"
          class="tree-section"
          :data="filteredTree"
          node-key="id"
          :props="treeProps"
          :default-expanded-keys="expandedKeys"
          highlight-current
          :expand-on-click-node="false"
          @node-click="onNodeClick"
        >
          <template #default="{ data }">
            <span class="tree-node-label" :title="data.name" :class="{ active: query.factorId === data.id }">{{ data.name }}</span>
          </template>
        </el-tree>
      </aside>

      <div class="factor-main">
        <div v-show="rows.length" ref="chartRef" class="factor-chart"></div>

        <el-table :data="pagedRows" v-loading="loading" empty-text="暂无数据">
          <el-table-column prop="tradeDate" label="日期" width="140" />
          <el-table-column prop="fundCode" label="基金代码" width="120" />
          <el-table-column prop="fundName" label="基金名称" min-width="160" />
          <el-table-column prop="factorName" label="因子名称" min-width="160" />
          <el-table-column prop="value" label="因子数值" width="158" align="right" />
        </el-table>

        <div class="factor-pagination">
          <span class="pagination-total">共 {{ rows.length }} 条</span>
          <el-pagination
            v-model:current-page="page.page"
            v-model:page-size="page.pageSize"
            :page-sizes="[10, 20, 50]"
            :total="rows.length"
            layout="sizes, prev, pager, next, jumper"
          />
        </div>
      </div>
    </div>
  </section>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, shallowRef } from 'vue'
import { ElMessage } from 'element-plus'
import { Download } from '@element-plus/icons-vue'
import * as echarts from 'echarts'
import {
  getBaseFactorValues,
  getBaseFactors,
  getDerivativeFactors,
  getDerivativeFactorValues,
  getFactorCategories,
  getFunds,
  getStyleFactors,
  getStyleFactorValues
} from '../api'
import { buildExport, download, EXPORT_COLUMNS, EXPORT_FORMATS } from '../utils/exportData'

const loading = ref(false)
const chartRef = ref(null)
const chartInstance = shallowRef(null)
const treeRef = ref(null)
const treeKeyword = ref('')
const treeData = ref([])
const factorOptions = ref([])
const funds = ref([])
const rows = ref([])
const query = reactive({ fundCode: '', factorId: '', dateRange: [] })
const page = reactive({ page: 1, pageSize: 10 })

// ── 导出数据 ──
const exportVisible = ref(false)
const exportForm = reactive({ format: 'csv', dateRange: [], columns: EXPORT_COLUMNS.map(c => c.key) })
const allColumnsChecked = computed(() => exportForm.columns.length === EXPORT_COLUMNS.length)
const someColumnsChecked = computed(() => exportForm.columns.length > 0 && exportForm.columns.length < EXPORT_COLUMNS.length)
const exportPreviewCount = computed(() => {
  const [start, end] = exportForm.dateRange || []
  if (!start && !end) return rows.value.length
  return rows.value.filter(row => {
    const date = String(row.tradeDate ?? '')
    if (!date) return false
    if (start && date < start) return false
    if (end && date > end) return false
    return true
  }).length
})

function openExport() {
  exportForm.dateRange = []
  exportForm.columns = EXPORT_COLUMNS.map(c => c.key)
  exportForm.format = 'csv'
  exportVisible.value = true
}

function resetExport() {
  exportForm.dateRange = []
  exportForm.columns = EXPORT_COLUMNS.map(c => c.key)
  exportForm.format = 'csv'
}

function toggleAllColumns(checked) {
  exportForm.columns = checked ? EXPORT_COLUMNS.map(c => c.key) : []
}

function confirmExport() {
  const columns = EXPORT_COLUMNS.filter(c => exportForm.columns.includes(c.key))
  const { filename, blob, count } = buildExport(rows.value, columns, exportForm.format, {
    range: exportForm.dateRange,
    filename: '因子查询导出'
  })
  if (!blob) return ElMessage.warning('所选日期区间内暂无数据')
  download(blob, filename)
  exportVisible.value = false
  ElMessage.success(`已导出 ${count} 条数据`)
}

const treeProps = { children: 'children', label: 'name' }
const pagedRows = computed(() => rows.value.slice((page.page - 1) * page.pageSize, page.page * page.pageSize))
const filteredTree = computed(() => filterTree(treeData.value, treeKeyword.value))

function normalizeRows(payload) {
  const source = Array.isArray(payload) ? payload : (payload?.items || payload?.records || payload?.data || [])
  const result = []
  for (let i = 0; i < source.length; i++) {
    const item = source[i]
    const factorInfo = factorOptions.value.find(f => f.id === (item.factorId ?? item.baseFactorId ?? item.derivativeFactorId ?? item.styleFactorId ?? item.id ?? ''))
    const fundInfo = funds.value.find(f => f.fundCode === item.fundCode)
    result.push({
      tradeDate: item.tradeDate ?? item.dataDate ?? item.date ?? '',
      fundCode: item.fundCode ?? item.code ?? '',
      fundName: fundInfo?.fundName || item.fundName || item.fundCode || '',
      factorId: factorInfo?.id || item.factorId || item.baseFactorId || '',
      factorName: factorInfo?.name || item.factorName || item.factorId || item.baseFactorId || item.derivativeFactorId || item.styleFactorId || '',
      value: item.value ?? item.factorValue ?? item.val ?? '',
      updatedAt: item.updatedAt ?? item.updateTime ?? ''
    })
  }
  return result
}

function filterTree(nodes, keyword) {
  if (!keyword) return nodes
  return (nodes || []).map((node) => {
    const children = filterTree(node.children || [], keyword)
    const hit = String(node.name || '').includes(keyword)
    if (hit || children.length) return { ...node, children }
    return null
  }).filter(Boolean)
}

function formatDate(date) {
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
}

function defaultDateRange() {
  const end = new Date()
  const start = new Date()
  start.setMonth(start.getMonth() - 3)
  return [formatDate(start), formatDate(end)]
}

function flattenTree(nodes, acc = []) {
  for (const node of nodes || []) {
    acc.push(node)
    flattenTree(node.children || [], acc)
  }
  return acc
}

async function loadMeta() {
  const [categories, baseFactorsResp, derivedFactors, styleFactors] = await Promise.all([
    getFactorCategories().catch(() => []),
    getBaseFactors({ size: 10000 }).catch(() => ({ items: [] })),
    getDerivativeFactors().catch(() => []),
    getStyleFactors().catch(() => [])
  ])

  // getBaseFactors 返回 PageResult { items, page, size, total }
  const baseFactors = baseFactorsResp?.items || baseFactorsResp || []

  // 基金列表改为点击下拉框时懒加载
  funds.value = await getFunds({limit:500})

  factorOptions.value = [
    ...(baseFactors || []).map(item => ({ id: item.id, code: item.code, name: item.name, type: 'base' })),
    ...(derivedFactors || []).map(item => ({ id: item.id, code: item.code, name: item.name, type: 'derived' })),
    ...(styleFactors || []).map(item => ({ id: item.id, code: item.code, name: item.name, type: 'style' }))
  ]

  // 构建因子树：每个分类下挂载属于该分类的基础、衍生与风格因子；
  // 复合评分（cat-5）归入衍生因子库，其余分类留在基础因子库（id 兼容 cat-5 与 cat5）
  function attachFactors(catNodes, source) {
    return (catNodes || []).map(cat => {
      const kids = attachFactors(cat.children, source)
      const factors = (source || []).filter(f => f.categoryId === cat.id).map(f => ({ id: f.id, name: f.name }))
      const children = [...kids, ...factors]
      return { ...cat, children }
    })
  }

  const isComposite = c => c.id === 'cat-5' || c.id === 'cat5' || c.name === '复合评分'
  const compositeIds = (categories || []).filter(isComposite).map(c => c.id)
  const baseCategories = (categories || []).filter(c => !isComposite(c))
  const compositeCategories = (categories || []).filter(isComposite)

  treeData.value = [
    { id: 'base-root', name: '基础因子库', children: attachFactors(baseCategories, baseFactors || []) },
    { id: 'derived-root', name: '衍生因子库', children: [
      ...attachFactors(compositeCategories, [...(derivedFactors || []), ...(styleFactors || [])]),
      ...(derivedFactors || []).filter(f => !compositeIds.includes(f.categoryId)).map(item => ({ id: item.id, name: item.name }))
    ] },
    { id: 'style-root', name: '风格因子库', children: (styleFactors || []).map(item => ({ id: item.id, name: item.name })) }
  ]
  expandedKeys.value = collectBranchKeys(treeData.value)

  if (!query.fundCode && funds.value.length) query.fundCode = funds.value.find(f=>f.fundCode==='000001')?.fundCode || funds.value[0].fundCode
  // When entering from global search, prefer the stable code; the style API only returns a name.
  const params = new URLSearchParams(location.search)
  const code = params.get('factorCode')
  if (!query.factorId && code) {
    const chosen = factorOptions.value.find(item => item.code === code)
      || factorOptions.value.find(item => !item.code && item.name === params.get('factorName'))
    if (!chosen) {
      ElMessage.warning('该因子已不可用，请重新选择')
      return
    }
    query.factorId = chosen.id
    const fund = params.get('fundCode')
    if (funds.value.some(item => item.fundCode === fund)) query.fundCode = fund
  }
  if (!query.factorId && factorOptions.value[0]) {
    query.factorId = factorOptions.value[0].id
  }
}

// 点击基金下拉框时懒加载（只加载前 500 条）
async function loadFunds(visible) {
  if (!visible || funds.value.length > 0) return
  const list = await getFunds({ limit: 500 }).catch(() => [])
  funds.value = list || []
}

let lastSearch = 0
async function handleSearch() {
  const ticket = ++lastSearch
  if (!query.factorId) {
    rows.value = []
    loading.value = false
    return
  }
  loading.value = true
  try {
    // 根据因子类型调用对应接口
    const factor = factorOptions.value.find(f => f.id === query.factorId)
    const factorType = factor?.type || 'base'
    const params = {
      fundCode: query.fundCode,
      factorId: query.factorId,
      startDate: query.dateRange?.[0],
      endDate: query.dateRange?.[1],
      page: 1,
      size: 10000
    }
    let data
    if (factorType === 'derived') {
      data = await getDerivativeFactorValues(params)
    } else if (factorType === 'style') {
      data = await getStyleFactorValues(params)
    } else {
      data = await getBaseFactorValues(params)
    }
    if (ticket !== lastSearch) return
    rows.value = normalizeRows(data)
    page.page = 1
    await nextTick()
    renderChart()
  } catch (err) {
    if (ticket !== lastSearch) return
    rows.value = []
    ElMessage.error(err.response?.data?.message || '因子数据加载失败')
  } finally {
    if (ticket === lastSearch) loading.value = false
  }
}

// 分类节点无因子数值，点击只展开/收起；叶子因子才发起查询。
const expandedKeys = ref([])
function collectBranchKeys(nodes, acc = []) {
  for (const node of nodes || []) {
    if ((node.children || []).length) acc.push(node.id)
    collectBranchKeys(node.children, acc)
  }
  return acc
}
function onNodeClick(node) {
  if (factorOptions.value.some(item => item.id === node?.id)) return chooseFactor(node)
  const tree = treeRef.value
  if (!tree || !node?.children?.length) return
  const treeNode = tree.getNode(node.id)
  if (!treeNode) return
  const index = expandedKeys.value.indexOf(node.id)
  if (index >= 0) {
    expandedKeys.value.splice(index, 1)
    treeNode.expanded = false
  } else {
    expandedKeys.value.push(node.id)
    treeNode.expanded = true
  }
}

function chooseFactor(node) {
  if (!factorOptions.value.some(item => item.id === node?.id)) return
  query.factorId = node.id
  handleSearch()
}

function resetFilter() {
  query.fundCode = ''
  query.factorId = factorOptions.value[0]?.id || ''
  query.dateRange = []
  return handleSearch()
}

function renderChart() {
  if (!chartRef.value || !rows.value.length) return
  chartInstance.value?.dispose()
  chartInstance.value = echarts.init(chartRef.value)
  const sorted = [...rows.value].sort((a, b) => String(a.tradeDate).localeCompare(String(b.tradeDate)))
  const dates = [...new Set(sorted.map(i => i.tradeDate))].sort()
  const groups = new Map()
  for (const row of sorted) {
    const key = `${row.fundCode} ${row.fundName}`
    if (!groups.has(key)) groups.set(key,new Map())
    groups.get(key).set(row.tradeDate, row.value)
  }
  chartInstance.value.setOption({
    color: ['#5533b4', '#008168', '#c77b19', '#4885bc', '#ce3338'],
    animation: false,
    tooltip: { trigger: 'axis', confine: true, borderRadius: 0 },
    grid: { left: 8, right: 16, top: 14, bottom: 24, containLabel: true },
    xAxis: {
      type: 'category',
      data: dates,
      axisLabel: { hideOverlap: true, color: '#657087', fontSize: 11 }
    },
    yAxis: { type: 'value', scale: true, splitLine: { lineStyle: { color: '#e8ebf3' } } },
    series: [...groups].map(([name, points]) => ({
      name, type:'line', showSymbol:false, data:dates.map(d=>points.get(d) ?? null)
    }))
  })
}

function resizeChart() {
  if (rows.value.length) chartInstance.value?.resize()
}
onMounted(async () => {
  window.addEventListener('resize', resizeChart)
  await loadMeta()
  if (query.factorId) await handleSearch()
})

onBeforeUnmount(() => {
  chartInstance.value?.dispose()
  window.removeEventListener('resize', resizeChart)
})
</script>

<style scoped>
.export-body {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.export-field {
  padding: 12px 14px;
  border: 1px solid var(--rule, #e8ebf3);
  border-radius: 8px;
  background: #fafbfd;
}
.export-label {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 13px;
  font-weight: 600;
  color: #333;
  margin-bottom: 8px;
}
.export-check-all {
  font-weight: 400;
}
.export-hint {
  margin-top: 6px;
  font-size: 12px;
  color: var(--muted, #8a93a6);
  line-height: 1.5;
}
.export-columns {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 6px 12px;
  width: 100%;
}
.export-format-group {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.export-summary {
  font-size: 13px;
  color: #555;
  padding: 10px 14px;
  border-radius: 8px;
  background: #eef1f6;
}
.export-summary strong {
  color: #5533b4;
  font-weight: 600;
}
@media (max-width: 520px) {
  .export-columns { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
</style>
