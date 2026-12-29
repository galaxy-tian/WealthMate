<template>
  <div class="operation-page product-page" v-loading="loading || processing">
    <el-row :gutter="14" class="operation-row">
      <el-col v-for="card in metricCards" :key="card.title" :xl="4" :lg="4" :md="8" :sm="8" :xs="12">
        <OperationMetricCard v-bind="card" />
      </el-col>
    </el-row>

    <SearchPanel :model="filters" :loading="loading" title="组合产品筛选" @search="handleSearch" @reset="resetFilters">
      <template #extra>
        <SourceTag source="/api/portfolio-products；审核/上架筛选为页面统计口径" />
      </template>
      <div class="operation-filter-grid">
        <el-form-item label="产品名称/编码">
          <el-input v-model="filters.keyword" clearable placeholder="请输入产品名称或编码" />
        </el-form-item>
        <el-form-item label="产品类型">
          <el-select v-model="filters.productType" clearable placeholder="全部">
            <el-option v-for="item in productTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="风险等级">
          <el-select v-model="filters.riskLevel" clearable placeholder="全部">
            <el-option v-for="item in riskOptions" :key="item" :label="riskText(item)" :value="item" />
          </el-select>
        </el-form-item>
        <el-form-item label="产品状态">
          <el-select v-model="filters.status" clearable placeholder="全部">
            <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="审核状态">
          <el-select v-model="filters.approvalStatus" clearable placeholder="按审核状态筛选">
            <el-option label="待审核" value="PENDING" />
            <el-option label="审核通过" value="APPROVED" />
            <el-option label="审核驳回" value="REJECTED" />
          </el-select>
        </el-form-item>
        <el-form-item label="上架状态">
          <el-select v-model="filters.listStatus" clearable placeholder="按上架状态筛选">
            <el-option label="已上架" value="LISTED" />
            <el-option label="已暂停" value="SUSPENDED" />
            <el-option label="已下架" value="OFFLINE" />
          </el-select>
        </el-form-item>
        <el-form-item label="成立日期">
          <el-date-picker v-model="dateRange" type="daterange" range-separator="-" start-placeholder="开始日期" end-placeholder="结束日期" value-format="YYYY-MM-DD" />
        </el-form-item>
        <el-form-item label="创建人">
          <el-input v-model="filters.managerName" clearable placeholder="按创建人筛选" />
        </el-form-item>
      </div>
      <template #actions>
        <div class="operation-filter-actions">
          <el-button :icon="RefreshRight" @click="resetFilters">重置</el-button>
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button type="primary" :icon="Plus" @click="router.push('/operation/products/create')">新建产品</el-button>
          <el-button :disabled="!allRows.length" @click="exportProducts">{{ selected.length?'导出所选':'导出筛选结果' }}</el-button>
          <el-button :disabled="!allowBatch('list')" title="仅可选择审核通过或已暂停的产品" @click="runBatch('list')">批量上架</el-button>
          <el-button :disabled="!allowBatch('suspend')" title="仅可选择已上架的产品" @click="runBatch('suspend')">批量暂停</el-button>
        </div>
      </template>
    </SearchPanel>

    <el-dialog v-model="showResults" title="批量操作结果" width="min(740px,94vw)" append-to-body>
      <p>已确认成功 {{ okCount }} 项，待复核或未执行 {{ results.length-okCount }} 项</p>
      <el-table :data="results" max-height="420">
        <el-table-column prop="code" label="产品代码" width="150" />
        <el-table-column prop="name" label="产品名称" width="180" />
        <el-table-column prop="message" label="结果" />
      </el-table>
    </el-dialog>
    <div class="product-list-grid">
      <DataTable
        v-model:page-no="filters.pageNo"
        v-model:page-size="filters.pageSize"
        :rows="products"
        :total="total"
        row-key="productId"
        @selection-change="selected=$event"
        :loading="loading"
        @update:page-no="loadProducts"
        @update:page-size="loadProducts"
      >
        <template #header>
          <div class="operation-card-header">
            <div>
              <div class="operation-card-title">组合产品列表</div>
            </div>
            <SourceTag source="/api/portfolio-products" />
          </div>
        </template>
        <el-table-column type="selection" fixed="left" width="44" />
        <el-table-column label="产品名称" min-width="180" fixed="left">
          <template #default="{ row }">
            <strong class="product-name">{{ cleanText(row.productName) || '-' }}</strong>
            <p class="operation-muted">{{ cleanText(row.strategyName) || `策略 ${row.strategyId || '-'}` }}</p>
          </template>
        </el-table-column>
        <el-table-column label="产品代码" prop="productCode" min-width="140" show-overflow-tooltip />
        <el-table-column label="产品类型" width="110">
          <template #default="{ row }">{{ productTypeText(row.productType) }}</template>
        </el-table-column>
        <el-table-column label="风险等级" width="105">
          <template #default="{ row }"><el-tag :type="riskType(row.riskLevel)" effect="light">{{ riskText(row.riskLevel) }}</el-tag></template>
        </el-table-column>
        <el-table-column label="产品状态" width="115">
          <template #default="{ row }"><StatusTag :value="row.status" :map="productLabels" /></template>
        </el-table-column>
        <el-table-column label="审核状态" width="115">
          <template #default="{ row }"><StatusTag :value="approvalStatus(row)" :map="approvalLabels" /></template>
        </el-table-column>
        <el-table-column label="成分基金数" width="110">
          <template #default="{ row }">{{ holdingCountMap.get(row.productId) ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="目标客户群体" min-width="130">
          <template #default="{ row }">{{ row.formMetadata?.targetCustomer || row.suitableCustomer || '未设置' }}</template>
        </el-table-column>
        <el-table-column label="成立日期" width="120">
          <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="创建人" width="120">
          <template #default="{ row }">{{ row.creatorName || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="router.push(`/operation/products/${row.productId}`)">查看</el-button>
            <el-button link type="primary" @click="router.push(`/operation/products/${row.productId}/edit`)">编辑</el-button>
            <el-button link type="primary" :disabled="!canAct(row, 'submit')" @click="handleMore('submit', row)">提交审核</el-button>
            <el-dropdown @command="(command: string) => handleMore(command, row)">
              <el-button link type="primary">更多<el-icon class="el-icon--right"><ArrowDown /></el-icon></el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="list" :disabled="!canAct(row, 'list')">上架产品</el-dropdown-item>
                  <el-dropdown-item command="suspend" :disabled="!canAct(row, 'suspend')">暂停产品</el-dropdown-item>
                  <el-dropdown-item command="terminate" :disabled="!canAct(row, 'terminate')">终止产品</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
        </el-table-column>
      </DataTable>

      <div class="product-side">
        <ChartCard
          title="产品状态分布"
          source="/api/portfolio-products 前端聚合"
          :option="metricPieOption('产品状态', statusDistribution, String(total))"
          :empty="statusDistribution.length === 0"
          height="260"
        />
        <ChartCard
          title="风险等级分布"
          source="/api/portfolio-products 前端聚合"
          :option="metricBarOption('风险等级', riskDistribution, false)"
          :empty="riskDistribution.length === 0"
          height="260"
        />
        <el-card class="operation-card" shadow="never">
          <template #header>
            <div class="operation-card-header">
              <div>
                <div class="operation-card-title">运营辅助</div>
              </div>
              <SourceTag source="筛选结果汇总" />
            </div>
          </template>
          <div class="product-assist-grid">
            <button class="assist-item" @click="showStatus('PROCESSING')">
              <strong>{{ pendingApprovalCount }}</strong>
              <small>待审核产品</small>
            </button>
            <button class="assist-item" @click="showStatus('DRAFT')">
              <strong>{{ draftCount }}</strong>
              <small>草稿产品</small>
            </button>
          </div>
          <div class="operation-list recent-list">
            <div v-for="item in recentProducts" :key="item.productId" class="operation-list-row">
              <div>
                <strong>{{ cleanText(item.productName) }}</strong>
                <p class="operation-muted">{{ formatDate(item.createdAt) }}</p>
              </div>
              <StatusTag :value="item.status" :map="productLabels" />
            </div>
            <EmptyState v-if="recentProducts.length === 0" description="暂无最近新增产品" />
          </div>
        </el-card>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { operationCsv } from '@/utils/operationCsv' 
import { collectPages } from '@/utils/searchPages'
import { computed, onScopeDispose, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { PERMISSIONS } from '@/constants/permissions'
import { usePermission } from '@/composables/usePermission'
import { ArrowDown, Box, Check, DocumentChecked, EditPen, Finished, Plus, RefreshRight, Search, Warning, WarningFilled } from '@element-plus/icons-vue'
import ChartCard from '@/components/chart/ChartCard.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import StatusTag from '@/components/common/StatusTag.vue'
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import SearchPanel from '@/components/form/SearchPanel.vue'
import DataTable from '@/components/table/DataTable.vue'
import {
  getPortfolioHoldings,
  getPortfolioProductDetail,
  getPortfolioProducts,
  listPortfolioProduct,
  submitProductApproval,
  suspendPortfolioProduct,
  updatePortfolioProductStatus,
} from '@/api/portfolio'
import { cleanText, formatDate, riskText, riskType, statusText, toNumber } from '@/utils/format'
import { metricBarOption, metricPieOption } from '@/utils/operationChart'
import type { ChartMetricItem } from '@/types/common'
import type { PortfolioProduct } from '@/types/portfolio'

const router = useRouter()
const loading = ref(false)
const processing = ref(false)
let listVersion = 0
const allRows = ref<PortfolioProduct[]>([])
const products = ref<PortfolioProduct[]>([])
const total = ref(0)
const dateRange = ref<[string, string] | []>([])
const holdingCountMap = ref(new Map<number, number|null>())

const filters = reactive({
  keyword: '',
  productType: '',
  riskLevel: '',
  status: '',
  approvalStatus: '',
  listStatus: '',
  managerName: '',
  pageNo: 1,
  pageSize: 10,
})

const productTypeOptions = [
  { label: '策略型组合产品', value: 'STRATEGY_PRODUCT' },
  { label: '基金中基金产品', value: 'FOF_PRODUCT' },
  { label: '大类资产配置产品', value: 'ASSET_ALLOCATION_PRODUCT' },
  { label: '自主配置产品', value: 'CUSTOM_PRODUCT' },
]
const riskOptions = ['LOW', 'MEDIUM_LOW', 'MEDIUM', 'MEDIUM_HIGH', 'HIGH']
const statusOptions = [
  { label: '草稿', value: 'DRAFT' },
  { label: '审核中（已送审）', value: 'PROCESSING' },
  { label: '审核通过', value: 'APPROVED' },
  { label: '审核驳回', value: 'REJECTED' },
  { label: '已上架', value: 'LISTED' },
  { label: '已暂停', value: 'SUSPENDED' },
  { label: '已下架', value: 'OFFLINE' },
  { label: '已终止', value: 'TERMINATED' },
]

const listedCount = computed(() => countByStatus('LISTED'))
const pendingApprovalCount = computed(() => allRows.value.filter(row => approvalStatus(row) === 'PENDING').length)
const draftCount = computed(() => countByStatus('DRAFT'))
const terminatedCount = computed(() => countByStatus('TERMINATED'))
const monthNewCount = computed(() => {
  const month = new Date().toISOString().slice(0, 7)
  return allRows.value.filter((item) => String(item.createdAt || '').startsWith(month)).length
})

const metricCards = computed(() => [
  { title: '组合产品总数', value: total.value, icon: Box },
  { title: '已上架数量', value: listedCount.value, icon: Check, iconColor: '#16a34a' },
  { title: '审核中数量', value: pendingApprovalCount.value, icon: DocumentChecked, iconColor: '#f97316' },
  { title: '草稿数量', value: draftCount.value, icon: EditPen, iconColor: '#5931b5' },
  { title: '已终止数量', value: terminatedCount.value, icon: WarningFilled, iconColor: '#ef4444' },
  { title: '本月新增', value: monthNewCount.value, icon: Finished, iconColor: '#8b5cf6' },
])

const productLabels: Record<string, string> = { SUBMITTED: '已送审', UNDER_REVIEW: '审核中', PENDING_APPROVAL: '已送审', APPROVED: '审核通过', REJECTED: '审核驳回' }
const approvalLabels = { PENDING: '待审核', APPROVED: '审核通过', REJECTED: '审核驳回', DRAFT: '未送审', TERMINATED: '已终止' }
const statusDistribution = computed<ChartMetricItem[]>(() => toDistribution(allRows.value.map((item) => productLabels[item.status || ''] || statusText(item.status))))
const riskDistribution = computed<ChartMetricItem[]>(() => toDistribution(allRows.value.map((item) => riskText(item.riskLevel))))
const recentProducts = computed(() => allRows.value.slice().sort((a, b) => String(b.createdAt || '').localeCompare(String(a.createdAt || ''))).slice(0, 5))

function toDistribution(values: string[]) {
  const bucket = new Map<string, number>()
  values.forEach((name) => bucket.set(name, (bucket.get(name) || 0) + 1))
  return Array.from(bucket.entries()).map(([name, value]) => ({ name, value }))
}

function countByStatus(status: string) {
  return allRows.value.filter((item) => String(item.status || '').toUpperCase() === status).length
}

function productTypeText(value?: string | null) {
  const map: Record<string, string> = {
    AGGRESSIVE: '进取型',
    STABLE: '稳健型',
    BALANCED: '平衡型',
    INDEX: '指数型',
    STRATEGY_PRODUCT: '策略型组合产品',
    FOF_PRODUCT: '基金中基金产品',
    ASSET_ALLOCATION_PRODUCT: '大类资产配置产品',
    CUSTOM_PRODUCT: '自主配置产品',
  }
  return map[String(value || '').toUpperCase()] || cleanText(value || '') || '-'
}



function approvalStatus(row: PortfolioProduct) {
  const status = String(row.status || '').toUpperCase()
  if (['SUBMITTED', 'UNDER_REVIEW', 'PENDING_APPROVAL'].includes(status)) return 'PENDING'
  if (['APPROVED', 'REJECTED', 'TERMINATED'].includes(status)) return status
  if (status === 'LISTED' || status === 'SUSPENDED' || status === 'OFFLINE') return 'APPROVED'
  return 'DRAFT'
}

const { can } = usePermission()
const selected = ref<PortfolioProduct[]>([])
const results = ref<{ code:string; name:string; message:string; success:boolean }[]>([])
const showResults = ref(false)
const okCount = computed(()=>results.value.filter(r=>r.success).length)
onScopeDispose(()=>{++listVersion})

function exportProducts() {
  const rows=selected.value.length?selected.value:allRows.value
  operationCsv('组合产品',['产品代码','产品名称','产品类型','风险等级','状态','审核状态','策略名称','创建日期','创建人'],
    rows.map(p=>[p.productCode,p.productName,productTypeText(p.productType),riskText(p.riskLevel),
      productLabels[p.status||'']||statusText(p.status),approvalLabels[approvalStatus(p) as keyof typeof approvalLabels],
      p.strategyName,p.createdAt,p.creatorName]))
}

type Action='list'|'suspend'
function allowBatch(command:Action) {
  return selected.value.length>0 && selected.value.every(row=>canAct(row,command))
}

async function runBatch(command:Action) {
  if(!allowBatch(command)) return
  const version=listVersion
  const rows=selected.value.slice()
  const label=command==='list'?'上架':'暂停'
  const expected=command==='list'?'LISTED':'SUSPENDED'
  processing.value=true
  try {
    const ok=await ElMessageBox.confirm(
      '确认'+label+'以下 '+rows.length+' 只产品？将逐项执行，请核对结果。'+rows.map(r=>r.productCode+' '+r.productName).join('，'),
      '批量'+label,{type:'warning',confirmButtonText:'确认'+label,cancelButtonText:'取消',closeOnClickModal:false}
    ).then(()=>true,()=>false)
    if(!ok) return
    results.value=[]
    for (const row of rows) {
      const result={code:row.productCode,name:row.productName,message:'',success:false}
      let submitted=false
      try {
        if(version!==listVersion) throw new Error('列表已刷新，跳过本项')
        const current=(await getPortfolioProductDetail(row.productId)).data
        if(version!==listVersion || current?.productId!==row.productId || current.productCode!==row.productCode ||
           current.status!==row.status || current.productName!==row.productName ||
           ('version' in row && 'version' in current && current.version!==row.version)) throw new Error('产品已变化，请刷新后复核')
        submitted=true
        if(command==='list') await listPortfolioProduct(row.productId)
        else await suspendPortfolioProduct(row.productId)
        const after=(await getPortfolioProductDetail(row.productId)).data
        if(after?.productId!==row.productId || after.status!==expected) throw new Error('读取状态与预期不一致')
        result.success=true
        result.message='已'+label
      } catch(e) {
        result.message=(submitted?'需复核，':'未执行，')+(e instanceof Error?e.message:'请求异常')
      }
      results.value.push(result)
    }
    showResults.value=true
    if(version===listVersion) await loadProducts()
  } finally {
    processing.value=false
  }
}

function canAct(row: PortfolioProduct, command: string) {
  if (processing.value || loading.value || !row.productId || !products.value.includes(row)) return false
  const status = row.status || ''
  if (command === 'submit') return can(PERMISSIONS.PORTFOLIO_APPROVAL_SUBMIT) && ['DRAFT','REJECTED'].includes(status)
  if (command === 'list') return can(PERMISSIONS.PORTFOLIO_PRODUCT_LIST) && ['APPROVED','SUSPENDED'].includes(status)
  if (command === 'suspend') return can(PERMISSIONS.PORTFOLIO_PRODUCT_SUSPEND) && status === 'LISTED'
  return command === 'terminate' && can(PERMISSIONS.PORTFOLIO_PRODUCT_STATUS) && status !== 'TERMINATED'
}

async function handleMore(command: string, row: PortfolioProduct) {
  if (!canAct(row, command)) return
  const version = listVersion
  processing.value = true
  try {
    if(command==='terminate' && !(await ElMessageBox.confirm('确认终止 '+row.productCode+' '+row.productName+'？','终止产品',{type:'warning'}).then(()=>true,()=>false))) return
    const current = (await getPortfolioProductDetail(row.productId)).data
    if (version !== listVersion || !products.value.includes(row)) return
    if (current?.productId !== row.productId || current.status !== row.status) {
      ElMessage.warning('产品状态已变化，请重新核对')
    } else {
      if (command === 'submit') await submitProductApproval({ productId: row.productId, opinion: '运营端提交组合产品审核' })
      else if (command === 'list') await listPortfolioProduct(row.productId)
      else if (command === 'suspend') await suspendPortfolioProduct(row.productId)
      else await updatePortfolioProductStatus(row.productId, 'TERMINATED', '运营端终止产品')
      ElMessage.success(command === 'submit' ? '产品已送审，等待审核' : '产品状态已更新')
    }
    await loadProducts()
  } finally {
    processing.value = false
  }
}

function showStatus(status: string) {
  filters.status = status
  filters.approvalStatus = ''
  filters.listStatus = ''
  handleSearch()
}

function resetFilters() {
  filters.keyword = ''
  filters.productType = ''
  filters.riskLevel = ''
  filters.status = ''
  filters.approvalStatus = ''
  filters.listStatus = ''
  filters.managerName = ''
  dateRange.value = []
  filters.pageNo = 1
  loadProducts()
}

function handleSearch() {
  filters.pageNo = 1
  loadProducts()
}

async function loadHoldingCounts(rows: PortfolioProduct[], version: number) {
  const entries = await Promise.all(
    rows.map(async (item) => {
      const res = await getPortfolioHoldings(item.productId).catch(() => null)
      return [item.productId, res?.data?.length ?? null] as const
    }),
  )
  if (version === listVersion) holdingCountMap.value = new Map(entries)
}

async function loadProducts() {
  selected.value=[]
  const version = ++listVersion
  loading.value = true
  try {
    const query = {
      keyword: filters.keyword || undefined,
      productType: filters.productType || undefined,
      riskLevel: filters.riskLevel || undefined,
      pageSize: 200,
    }
    let rows = await collectPages(pageNo => getPortfolioProducts({ ...query, pageNo }))
    if (version !== listVersion) return
    if (filters.status) rows = rows.filter(item => filters.status === 'PROCESSING' ? approvalStatus(item) === 'PENDING' : item.status === filters.status)
    if (filters.listStatus) rows = rows.filter(item => item.status === filters.listStatus)
    if (filters.managerName.trim()) rows = rows.filter(item => item.creatorName?.toLowerCase().includes(filters.managerName.trim().toLowerCase()))
    if (filters.approvalStatus) rows = rows.filter(item => approvalStatus(item) === filters.approvalStatus)
    const [startDate, endDate] = dateRange.value || []
    if (startDate && endDate) {
      rows = rows.filter((item) => {
        const date = formatDate(item.createdAt)
        return date >= startDate && date <= endDate
      })
    }
    allRows.value = rows
    total.value = rows.length
    filters.pageNo = Math.min(filters.pageNo, Math.max(1, Math.ceil(rows.length / filters.pageSize)))
    const offset = (filters.pageNo - 1) * filters.pageSize
    products.value = rows.slice(offset, offset + filters.pageSize)
    await loadHoldingCounts(products.value, version)
  } finally {
    if (version === listVersion) loading.value = false
  }
}

onMounted(loadProducts)
</script>

<style scoped>
.product-list-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 360px;
  gap: 16px;
  align-items: start;
}

.product-side {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.product-name {
  color: #10243e;
}

.product-assist-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 16px;
}

.assist-item {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 4px;
  border: 0;
  padding: 0;
  background: #fff;
  cursor: pointer;
  text-align: left;
}
.assist-item:hover strong { color: var(--fp); }

.assist-item strong {
  color: #0f1f3a;
  font-size: 22px;
}

.assist-item small {
  color: #6b7890;
}

.recent-list {
  margin-top: 4px;
}

@media (max-width: 1380px) {
  .product-list-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
