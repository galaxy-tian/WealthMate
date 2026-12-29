<template>
  <div class="operation-page disclosure-page" v-loading="loading">
    <SearchPanel :model="filters" :loading="loading" title="信息披露筛选" @search="handleSearch" @reset="resetFilters">
      <template #extra>
        <SourceTag source="基于产品披露接口聚合" />
      </template>
      <div class="operation-filter-grid disclosure-filter-grid">
        <el-form-item label="披露状态">
          <el-select v-model="filters.status" clearable placeholder="全部">
            <el-option v-for="item in disclosureStatusOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="披露类型">
          <el-select v-model="filters.disclosureType" clearable placeholder="全部">
            <el-option v-for="item in disclosureTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="产品状态">
          <el-select v-model="filters.productStatus" clearable placeholder="全部">
            <el-option label="草稿" value="DRAFT" />
            <el-option label="待审核" value="PENDING_APPROVAL" />
            <el-option label="已通过" value="APPROVED" />
            <el-option label="已上架" value="LISTED" />
            <el-option label="已暂停" value="SUSPENDED" />
            <el-option label="已终止" value="TERMINATED" />
          </el-select>
        </el-form-item>
        <el-form-item label="时间范围">
          <el-date-picker v-model="dateRange" type="daterange" range-separator="-" start-placeholder="开始日期" end-placeholder="结束日期" value-format="YYYY-MM-DD" />
        </el-form-item>
        <el-form-item label="适用产品">
          <el-select v-model="filters.productId" clearable filterable placeholder="全部产品">
            <el-option v-for="item in products" :key="item.productId" :label="cleanText(item.productName) || item.productCode" :value="item.productId" />
          </el-select>
        </el-form-item>
        <el-form-item label="名称 / 代码">
          <el-input v-model="filters.keyword" clearable placeholder="产品名称或代码" />
        </el-form-item>
        <el-form-item label="关键词">
          <el-input v-model="filters.contentKeyword" clearable placeholder="披露标题 / 内容关键词" />
        </el-form-item>
      </div>
      <template #actions>
        <div class="operation-filter-actions">
          <el-button :icon="RefreshRight" @click="resetFilters">重置</el-button>
          <el-button type="primary" :icon="Search" @click="handleSearch">搜索</el-button>
          <el-button type="primary" :icon="Plus" :disabled="!can(PERMISSIONS.PORTFOLIO_DISCLOSURE_CREATE)" :title="can(PERMISSIONS.PORTFOLIO_DISCLOSURE_CREATE) ? '' : NO_PERMISSION_TIP" @click="startCreate">新增披露</el-button>
          <el-button @click="exportRows">导出</el-button>
        </div>
      </template>
    </SearchPanel>

    <el-row :gutter="14" class="operation-row">
      <el-col v-for="card in metricCards" :key="card.title" :xl="4" :lg="8" :md="8" :sm="12" :xs="24">
        <OperationMetricCard v-bind="card" />
      </el-col>
    </el-row>

    <div class="disclosure-layout">
      <DataTable
        v-model:page-no="tablePage.pageNo"
        v-model:page-size="tablePage.pageSize"
        :rows="pagedRows"
        :total="filteredRows.length"
        row-key="rowKey"
        :loading="loading"
        @row-click="selectDisclosure"
      >
        <template #header>
          <div class="disclosure-table-head">
            <el-tabs v-model="activeTab" class="disclosure-tabs">
              <el-tab-pane label="全部" name="ALL" />
              <el-tab-pane label="产品公告" name="ANNOUNCEMENT" />
              <el-tab-pane label="月度报告" name="MONTHLY_REPORT" />
              <el-tab-pane label="季度报告" name="QUARTERLY_REPORT" />
              <el-tab-pane label="风险提示" name="RISK_NOTICE" />
              <el-tab-pane label="持仓报告" name="POSITION_REPORT" />
              <el-tab-pane label="调仓通知" name="REBALANCE_NOTICE" />
              <el-tab-pane label="风险揭示" name="RISK_DISCLOSURE" />
              <el-tab-pane label="定期报告" name="PERIODIC_REPORT" />
              <el-tab-pane label="临时公告" name="TEMP_NOTICE" />
              <el-tab-pane label="合规披露" name="COMPLIANCE" />
            </el-tabs>
            <SourceTag source="/api/portfolio-products/{id}/disclosures 聚合" />
          </div>
        </template>
        
        <el-table-column label="披露标题" min-width="230" fixed="left">
          <template #default="{ row }">
            <button class="link-cell" @click.stop="selectDisclosure(row)">
              <strong>{{ cleanText(row.disclosure.title) || '-' }}</strong>
              <span>{{ contentBrief(row.disclosure.content) }}</span>
            </button>
          </template>
        </el-table-column>
        <el-table-column label="产品名称 / 代码" min-width="190">
          <template #default="{ row }">
            <strong>{{ cleanText(row.product.productName) || '-' }}</strong>
            <p class="operation-muted">{{ row.product.productCode }}</p>
          </template>
        </el-table-column>
        <el-table-column label="披露类型" width="120">
          <template #default="{ row }">
            <el-tag effect="light">{{ disclosureTypeText(row.disclosure.disclosureType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="可见范围" width="112">
          <template #default="{row}">{{ scopeName(row.disclosure.visibilityScope) }}</template>
        </el-table-column>
        <el-table-column label="披露编号"  width="165">
          <template #default="{ row }">{{ row.disclosure.disclosureNo || row.disclosure.disclosureId }}</template>
        </el-table-column>
        <el-table-column label="状态" width="105">
          <template #default="{ row }"><StatusTag :value="row.disclosure.status" :map="{ PENDING: '待发布' }" /></template>
        </el-table-column>
        <el-table-column label="拟生效时间" width="130">
          <template #default="{ row }">{{ formatDate(row.disclosure.publishTime) }}</template>
        </el-table-column>
        <el-table-column label="撰写人" width="110">
          <template #default="{ row }">{{ row.disclosure.creatorName || '-' }}</template>
        </el-table-column>
        <el-table-column label="更新时间" width="130">
          <template #default="{ row }">{{ formatDate(row.disclosure.updatedAt || row.disclosure.createdAt || row.disclosure.publishTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="290" fixed="right">
          <template #default="{ row }">
            <div class="table-actions">
              <el-button link type="primary" @click.stop="selectDisclosure(row)">查看</el-button>
              <el-button link type="primary" :disabled="['PUBLISHED','ARCHIVED'].includes(row.disclosure.status) || !can(PERMISSIONS.PORTFOLIO_DISCLOSURE_UPDATE)"  :title="can(PERMISSIONS.PORTFOLIO_DISCLOSURE_UPDATE) ? '' : NO_PERMISSION_TIP" @click.stop="editDisclosure(row)">编辑</el-button>
              <el-button link type="primary" :disabled="['PUBLISHED','ARCHIVED'].includes(row.disclosure.status) || !can(PERMISSIONS.PORTFOLIO_DISCLOSURE_PUBLISH)"  :title="can(PERMISSIONS.PORTFOLIO_DISCLOSURE_PUBLISH) ? '' : NO_PERMISSION_TIP" @click.stop="publishDisclosure(row)">发布</el-button>
              <el-button link type="warning" :disabled="!can(PERMISSIONS.PORTFOLIO_DISCLOSURE_ARCHIVE)" :title="can(PERMISSIONS.PORTFOLIO_DISCLOSURE_ARCHIVE) ? '' : NO_PERMISSION_TIP" @click.stop="archiveDisclosure(row)">归档</el-button>
            </div>
          </template>
        </el-table-column>
      </DataTable>

      <aside class="disclosure-side">
        <el-card class="operation-card side-card" shadow="never">
          <template #header>
            <div class="operation-card-header">
              <div class="operation-card-title">披露基本信息</div>
              <el-button v-if="selectedRow" link type="primary" @click="router.push(`/operation/products/${selectedRow.product.productId}`)">产品详情</el-button>
            </div>
          </template>

          <el-form ref="formRef" :model="form" :rules="rules" label-position="top" :disabled="locked">
            <el-form-item label="适用产品" prop="productId">
              <el-select v-model="form.productId" filterable placeholder="请选择适用产品" :disabled="Boolean(selectedRow && !creating)">
                <el-option v-for="item in products" :key="item.productId" :label="cleanText(item.productName) || item.productCode" :value="item.productId" />
              </el-select>
            </el-form-item>
            <el-form-item label="披露标题" prop="title">
              <el-input v-model="form.title" maxlength="255" show-word-limit placeholder="请输入披露标题" />
            </el-form-item>
            <div class="side-form-grid">
              <el-form-item label="披露类型" prop="disclosureType">
                <el-select v-model="form.disclosureType">
                  <el-option v-for="item in disclosureTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </el-form-item>
              <el-form-item label="披露状态" prop="status">
                <el-select v-model="form.status" disabled>
                  <el-option v-for="item in disclosureStatusOptions" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </el-form-item>
            </div>
            <el-form-item label="可见范围">
              <el-select v-model="form.visibilityScope">
                <el-option label="全部客户" value="PUBLIC" />
                <el-option label="产品持有人（含历史交易客户）" value="PRODUCT_HOLDERS" />
                <el-option label="指定客户" value="TARGET_CUSTOMERS" />
              </el-select>
            </el-form-item>
            <el-form-item v-if="form.visibilityScope==='TARGET_CUSTOMERS'" label="指定客户" required>
              <el-select v-model="form.targetCustomerIds" multiple filterable placeholder="按客户姓名或编号检索">
                <el-option v-for="c in customers" :key="c.id" :label="c.name+' ('+c.code+')'" :value="c.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="拟生效时间（需手动发布）">
              <el-date-picker v-model="form.publishTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" placeholder="请选择拟生效时间" />
            </el-form-item>
            <el-form-item label="附件地址">
              <el-input v-model="form.fileUrl" placeholder="附件链接，可为空" />
            </el-form-item>
            <el-form-item label="披露内容摘要" prop="content">
              <el-input v-model="form.content" type="textarea" :rows="5" maxlength="2000" show-word-limit placeholder="请输入披露内容摘要" />
            </el-form-item>
          </el-form>
        </el-card>

        <el-card class="operation-card side-card" shadow="never">
          <template #header>
            <div class="operation-card-header">
              <div class="operation-card-title">披露流程</div>
              <SourceTag source="披露状态" />
            </div>
          </template>
          <el-timeline>
            <el-timeline-item title="草稿创建" :timestamp="formatDateTime(selectedRow?.disclosure.createdAt)" type="primary">
              <strong>草稿创建</strong>
            </el-timeline-item>
            <el-timeline-item :timestamp="formatDateTime(selectedRow?.disclosure.updatedAt)" :type="isPublished ? 'success' : 'info'">
              <strong>最近更新</strong>
              <p>{{ scopeName(form.visibilityScope) }}</p>
            </el-timeline-item>
            <el-timeline-item :timestamp="formatDateTime(selectedRow?.disclosure.publishTime)" :type="isPublished ? 'success' : 'warning'">
              <strong>发布披露</strong>
              <p>{{ isPublished ? '已发布' : form.status==='ARCHIVED' ? '已归档' : '待发布' }}</p>
            </el-timeline-item>
          </el-timeline>
        </el-card>

        <div class="side-chart-grid">
          <ChartCard
            title="披露完整度"
            source="前端字段完整度聚合"
            :option="metricPieOption('完整度', completenessChart, { value: `${completionRate}%` })"
            height="260"
          />
          <ChartCard
            title="披露类型分布"
            source="/api/portfolio-products/{id}/disclosures 前端聚合"
            :option="metricPieOption('类型分布', typeDistribution)"
            :empty="typeDistribution.length === 0"
            height="260"
          />
        </div>

        <el-card class="operation-card side-card" shadow="never">
          <template #header><div class="operation-card-title">操作区</div></template>
          <div class="disclosure-actions">
            <el-button :loading="saving" :disabled="!canSaveDisclosure" :title="canSaveDisclosure ? '' : NO_PERMISSION_TIP" @click="saveDraft">保存草稿</el-button>
            <el-button type="primary" :loading="saving" :disabled="!canPublishDisclosure" :title="canPublishDisclosure ? '' : NO_PERMISSION_TIP" @click="savePublish">发布披露</el-button>
            <el-button :disabled="!selectedRow || form.status==='ARCHIVED' || !can(PERMISSIONS.PORTFOLIO_DISCLOSURE_ARCHIVE)" :title="can(PERMISSIONS.PORTFOLIO_DISCLOSURE_ARCHIVE) ? '' : NO_PERMISSION_TIP" @click="archiveSelected">归档</el-button>
          </div>
        </el-card>
      </aside>
    </div>
  </div>
</template>

<script setup lang="ts">
import { collectPages } from '@/utils/searchPages'
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { CircleCheck, Clock, EditPen, Finished, Plus, RefreshRight, Search, Upload, Warning } from '@element-plus/icons-vue'
import ChartCard from '@/components/chart/ChartCard.vue'
import DataTable from '@/components/table/DataTable.vue'
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import SearchPanel from '@/components/form/SearchPanel.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import StatusTag from '@/components/common/StatusTag.vue'
import { PERMISSIONS, NO_PERMISSION_TIP } from '@/constants/permissions'
import { usePermission } from '@/composables/usePermission'
import {
  createPortfolioDisclosure,
  getPortfolioDisclosures,
  getPortfolioProductDetail,
  getPortfolioProducts,
  updatePortfolioDisclosure,
  updatePortfolioDisclosureStatus,
} from '@/api/portfolio'
import { cleanText, disclosureTypeText, formatDate } from '@/utils/format'
import { metricPieOption } from '@/utils/operationChart'
import http from '@/api/http'
import type { ApiResponse, ChartMetricItem } from '@/types/common'
import type { PortfolioProduct, ProductDisclosure, ProductDisclosurePayload } from '@/types/portfolio'

interface DisclosureRow {
  rowKey: string
  product: PortfolioProduct
  disclosure: ProductDisclosure
}

const route = useRoute()
const router = useRouter()
const { can } = usePermission()
const loading = ref(false)
const saving = ref(false)
const activeTab = ref('ALL')
const products = ref<PortfolioProduct[]>([])
const rows = ref<DisclosureRow[]>([])
const selectedRow = ref<DisclosureRow | null>(null)
const creating = ref(false)
const dateRange = ref<[string, string] | []>([])
const formRef = ref<FormInstance>()

const filters = reactive({
  status: '',
  disclosureType: '',
  productStatus: '',
  productId: undefined as number | undefined,
  keyword: '',
  contentKeyword: '',
})

const tablePage = reactive({
  pageNo: 1,
  pageSize: 10,
})

interface CustomerOption {id:number;name:string;code:string}
const customers=ref<CustomerOption[]>([])
const form = reactive({
  visibilityScope:'PUBLIC',
  targetCustomerIds:[] as number[],
  disclosureId: undefined as number | undefined,
  productId: undefined as number | undefined,
  title: '',
  disclosureType: 'ANNOUNCEMENT',
  content: '',
  fileUrl: '',
  publishTime: '',
  status: 'DRAFT',
})

const includeTestData = computed(() => Number.isFinite(filters.productId) && Number(filters.productId) > 0)

const disclosureTypeOptions = [
  { label: '产品公告', value: 'ANNOUNCEMENT' },
  { label: '月度报告', value: 'MONTHLY_REPORT' },
  { label: '季度报告', value: 'QUARTERLY_REPORT' },
  { label: '风险提示', value: 'RISK_NOTICE' },
  { label: '持仓报告', value: 'POSITION_REPORT' },
  { label: '调仓通知', value: 'REBALANCE_NOTICE' },
  { label: '风险揭示', value: 'RISK_DISCLOSURE' },
  { label: '定期报告', value: 'PERIODIC_REPORT' },
  { label: '临时公告', value: 'TEMP_NOTICE' },
  { label: '合规披露', value: 'COMPLIANCE' },
]

const disclosureStatusOptions = [
  { label: '草稿', value: 'DRAFT' },
  { label: '待发布', value: 'PENDING' },
  { label: '已发布', value: 'PUBLISHED' },
  { label: '已归档', value: 'ARCHIVED' },
]

const rules: FormRules = {
  productId: [{ required: true, type: 'number', message: '请选择适用产品', trigger: 'change' }],
  title: [{ required: true, message: '请输入披露标题', trigger: 'blur' }],
  disclosureType: [{ required: true, message: '请选择披露类型', trigger: 'change' }],
  content: [{ required: true, message: '请输入披露内容摘要', trigger: 'blur' }],
}

const filteredRows = computed(() => {
  const keyword = filters.keyword.trim().toLowerCase()
  const contentKeyword = filters.contentKeyword.trim().toLowerCase()
  const [startDate, endDate] = dateRange.value || []
  return rows.value.filter((row) => {
    const product = row.product
    const item = row.disclosure
    const publishDate = formatDate(item.publishTime || item.createdAt)
    const matchTab = activeTab.value === 'ALL' || String(item.disclosureType || '').toUpperCase() === activeTab.value
    const matchStatus = !filters.status || String(item.status || '').toUpperCase() === filters.status
    const matchType = !filters.disclosureType || String(item.disclosureType || '').toUpperCase() === filters.disclosureType
    const matchProductStatus = !filters.productStatus || String(product.status || '').toUpperCase() === filters.productStatus
    const matchProduct = !filters.productId || product.productId === filters.productId
    const matchKeyword = !keyword || `${product.productName} ${product.productCode}`.toLowerCase().includes(keyword)
    const matchContent = !contentKeyword || `${item.title || ''} ${item.content || ''}`.toLowerCase().includes(contentKeyword)
    const matchDate = !startDate || !endDate || (publishDate >= startDate && publishDate <= endDate)
    return matchTab && matchStatus && matchType && matchProductStatus && matchProduct && matchKeyword && matchContent && matchDate
  })
})

const pagedRows = computed(() => {
  const start = (tablePage.pageNo - 1) * tablePage.pageSize
  return filteredRows.value.slice(start, start + tablePage.pageSize)
})

const metricCards = computed(() => [
  { title: '待发布', value: countStatus('PENDING'), icon: Upload, iconColor: '#5931b5' },
  { title: '已发布', value: countStatus('PUBLISHED'), icon: CircleCheck, iconColor: '#16a34a' },
  { title: '草稿', value: countStatus('DRAFT'), icon: EditPen, iconColor: '#f97316' },
  { title: '已归档', value: countStatus('ARCHIVED'), icon: Finished, iconColor: '#64748b' },
  { title: '即将生效', value: effectiveSoonCount.value, icon: Clock, iconColor: '#8b5cf6' },
  { title: '异常提醒', value: abnormalCount.value, icon: Warning, iconColor: '#ef4444' },
])

const effectiveSoonCount = computed(() => {
  const now = Date.now()
  const sevenDays = now + 7 * 24 * 36e5
  return filteredRows.value.filter((row) => {
    const time = new Date(row.disclosure.publishTime || '').getTime()
    return Number.isFinite(time) && time >= now && time <= sevenDays
  }).length
})

const abnormalCount = computed(() => filteredRows.value.filter((row) => completionOf(row.disclosure) < 80).length)
const completionRate = computed(() => completionOf(currentDisclosure.value))
const currentDisclosure = computed(() => selectedRow.value?.disclosure || ({
  title: form.title,
  disclosureType: form.disclosureType,
  content: form.content,
  fileUrl: form.fileUrl,
  publishTime: form.publishTime,
  status: form.status,
} as ProductDisclosure))
const completenessChart = computed<ChartMetricItem[]>(() => [
  { name: '已完成', value: completionRate.value },
  { name: '待完善', value: Math.max(0, 100 - completionRate.value) },
])
const typeDistribution = computed<ChartMetricItem[]>(() => toDistribution(filteredRows.value.map((row) => disclosureTypeText(row.disclosure.disclosureType))))
const isPublished = computed(() => String(form.status || selectedRow.value?.disclosure.status || '').toUpperCase() === 'PUBLISHED')
const locked = computed(()=>['ARCHIVED','PUBLISHED'].includes(form.status))
const canSaveDisclosure = computed(() => !locked.value && (creating.value || !form.disclosureId ? can(PERMISSIONS.PORTFOLIO_DISCLOSURE_CREATE) : can(PERMISSIONS.PORTFOLIO_DISCLOSURE_UPDATE)))
const canPublishDisclosure = computed(() => canSaveDisclosure.value && can(PERMISSIONS.PORTFOLIO_DISCLOSURE_PUBLISH))

function countStatus(status: string) {
  return filteredRows.value.filter((row) => String(row.disclosure.status || '').toUpperCase() === status).length
}

function toDistribution(values: string[]) {
  const bucket = new Map<string, number>()
  values.forEach((name) => bucket.set(name, (bucket.get(name) || 0) + 1))
  return Array.from(bucket.entries()).map(([name, value]) => ({ name, value }))
}

function contentBrief(value?: string | null) {
  const text = cleanText(value || '')
  return text ? text.slice(0, 36) : '暂无内容摘要'
}

function completionOf(item?: ProductDisclosure | null) {
  if (!item) return 0
  const checks = [item.title, item.disclosureType, item.publishTime, item.content, item.fileUrl]
  return Math.round((checks.filter(Boolean).length / checks.length) * 100)
}

function formatDateTime(value?: string | null) {
  if (!value) return '-'
  return String(value).replace('T', ' ').slice(0, 16)
}

function exportRows() {
  const escape = (v:unknown) => {
    let value = String(v ?? '')
    if (/^\s*[+@=\-]/.test(value)) value="'"+value
    return '"'+value.replace(/"/g,'""')+'"'
  }
  const lines = [['产品代码','产品名称','披露标题','类型','状态','可见范围','发布时间'], ...filteredRows.value.map(({product,disclosure:d})=>[
    product.productCode, product.productName, d.title, disclosureTypeText(d.disclosureType), d.status, scopeName(d.visibilityScope), d.publishTime
  ])].map(row=>row.map(escape).join(','))
  const a=document.createElement('a')
  a.href=URL.createObjectURL(new Blob(['\uFEFF'+lines.join('\r\n')],{type:'text/csv;charset=UTF-8'}))
  a.download='产品披露.csv'
  a.click()
  setTimeout(()=>URL.revokeObjectURL(a.href),5000)
}

function scopeName(scope?:string) {
  return scope==='TARGET_CUSTOMERS'?'指定客户':scope==='PRODUCT_HOLDERS'?'产品持有人':'全部客户'
}

function requirePermission(code: string) {
  if (can(code)) return true
  ElMessage.warning(NO_PERMISSION_TIP)
  return false
}

function requireSaveDisclosurePermission() {
  if (canSaveDisclosure.value) return true
  ElMessage.warning(NO_PERMISSION_TIP)
  return false
}

function fillForm(row?: DisclosureRow | null) {
  const item = row?.disclosure
  form.disclosureId = item?.disclosureId
  form.visibilityScope=item?.visibilityScope||'PUBLIC'
  form.targetCustomerIds=[...(item?.targetCustomerIds||[])]
  form.productId = row?.product.productId || filters.productId || products.value[0]?.productId
  form.title = item?.title || ''
  form.disclosureType = String(item?.disclosureType || 'ANNOUNCEMENT').toUpperCase()
  form.content = item?.content || ''
  form.fileUrl = item?.fileUrl || ''
  form.publishTime = item?.publishTime ? String(item.publishTime).slice(0, 19) : ''
  form.status = String(item?.status || 'DRAFT').toUpperCase()
}

function selectDisclosure(row: DisclosureRow) {
  selectedRow.value = row
  creating.value = false
  fillForm(row)
}

function editDisclosure(row: DisclosureRow) {
  if (!requirePermission(PERMISSIONS.PORTFOLIO_DISCLOSURE_UPDATE)) return
  selectDisclosure(row)
  ElMessage.info('右侧详情区可直接编辑并保存')
}

function startCreate() {
  if (!requirePermission(PERMISSIONS.PORTFOLIO_DISCLOSURE_CREATE)) return
  selectedRow.value = null
  creating.value = true
  fillForm(null)
  form.status = 'DRAFT'
}

function payload(status: string): ProductDisclosurePayload {
  return {
    visibilityScope:form.visibilityScope,
    targetCustomerIds:form.visibilityScope==='TARGET_CUSTOMERS'?form.targetCustomerIds:[],
    title: form.title.trim(),
    disclosureType: form.disclosureType,
    content: form.content.trim(),
    fileUrl: form.fileUrl.trim() || null,
    publishTime: form.publishTime || null,
    status,
  }
}

async function saveWithStatus(status: string) {
  if (!requireSaveDisclosurePermission()) return
  if (status === 'PUBLISHED' && !requirePermission(PERMISSIONS.PORTFOLIO_DISCLOSURE_PUBLISH)) return
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid || !form.productId) return
  if(form.visibilityScope==='TARGET_CUSTOMERS' && !form.targetCustomerIds.length) return ElMessage.warning('请选择至少一名客户')
  saving.value = true
  try {
    if (form.disclosureId && !creating.value) {
      await updatePortfolioDisclosure(form.disclosureId, payload(status))
    } else {
      await createPortfolioDisclosure(form.productId, payload(status))
    }
    ElMessage.success(status === 'PUBLISHED' ? '披露发布已提交' : '披露保存已提交')
    creating.value = false
    await loadPage()
  } finally {
    saving.value = false
  }
}

async function saveDraft() {
  await saveWithStatus('DRAFT')
}

async function savePublish() {
  await saveWithStatus('PUBLISHED')
}

async function publishDisclosure(row: DisclosureRow) {
  if (!requirePermission(PERMISSIONS.PORTFOLIO_DISCLOSURE_PUBLISH)) return
  await updatePortfolioDisclosureStatus(row.disclosure.disclosureId, { status: 'PUBLISHED' })
  ElMessage.success('披露发布已提交')
  await loadPage()
}

async function archiveDisclosure(row: DisclosureRow) {
  if (!requirePermission(PERMISSIONS.PORTFOLIO_DISCLOSURE_ARCHIVE)) return
  await updatePortfolioDisclosureStatus(row.disclosure.disclosureId, { status: 'ARCHIVED' })
  ElMessage.success('披露归档已提交')
  await loadPage()
}

async function archiveSelected() {
  if (!selectedRow.value) {
    ElMessage.warning('请先选择披露记录')
    return
  }
  await archiveDisclosure(selectedRow.value)
}

function handleSearch() {
  tablePage.pageNo = 1
  loadPage()
}

function resetFilters() {
  filters.status = ''
  filters.disclosureType = ''
  filters.productStatus = ''
  filters.productId = undefined
  filters.keyword = ''
  filters.contentKeyword = ''
  dateRange.value = []
  activeTab.value = 'ALL'
  tablePage.pageNo = 1
  loadPage()
}

async function loadPage() {
  loading.value = true
  try {
    if (filters.productId) {
      const detailRes = await getPortfolioProductDetail(filters.productId)
      products.value = detailRes.data ? [detailRes.data] : []
    } else {
      const productQuery = {
        keyword: filters.keyword || undefined,
        status: filters.productStatus || undefined,
        includeTestData: includeTestData.value,
        pageSize: 50,
      }
      products.value = await collectPages(pageNo => getPortfolioProducts({...productQuery, pageNo}))
    }
    const targetProducts = filters.productId ? products.value.filter((item) => item.productId === filters.productId) : products.value
    const [startDate, endDate] = dateRange.value || []
    const result = await Promise.all(
      targetProducts.map(async (product) => {
        const disclosureQuery = {
          disclosureType: filters.disclosureType || undefined,
          status: filters.status || undefined,
          startDate: startDate || undefined,
          endDate: endDate || undefined,
          includeTestData: includeTestData.value,
          pageSize: 50,
        }
        const entries = await collectPages(pageNo => getPortfolioDisclosures(product.productId, {...disclosureQuery, pageNo}))
        return entries.map((disclosure) => ({
          rowKey: `${product.productId}-${disclosure.disclosureId}`,
          product,
          disclosure,
        }))
      }),
    )
    rows.value = result.flat().sort((a, b) => String(b.disclosure.updatedAt || '').localeCompare(String(a.disclosure.updatedAt || '')))
    const keepSelected = selectedRow.value ? rows.value.find((item) => item.rowKey === selectedRow.value?.rowKey) : null
    if (keepSelected) {
      selectDisclosure(keepSelected)
    } else if (rows.value.length) {
      selectDisclosure(rows.value[0])
    } else {
      startCreate()
    }
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  http.get<unknown,ApiResponse<CustomerOption[]>>('/api/operation/product-data/customers')
    .then(r=>{customers.value=r.data})
  const productId = Number(route.query.productId)
  if (Number.isFinite(productId) && productId > 0) {
    filters.productId = productId
  }
  loadPage()
})
</script>

<style scoped>
.disclosure-filter-grid {
  grid-template-columns: repeat(4, minmax(170px, 1fr));
}

.disclosure-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(460px, 0.42fr);
  gap: 16px;
  align-items: start;
}

.disclosure-table-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  width: 100%;
}

.disclosure-tabs {
  min-width: 0;
  flex: 1;
}

.link-cell {
  display: flex;
  flex-direction: column;
  gap: 4px;
  border: 0;
  padding: 0;
  background: transparent;
  color: #10243e;
  text-align: left;
  cursor: pointer;
}

.link-cell span,
.operation-muted {
  color: #64748b;
  font-size: 12px;
}

.disclosure-side {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.side-card :deep(.el-card__body) {
  padding: 16px;
}

.side-form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.side-chart-grid {
  display: grid;
  grid-template-columns: 1fr;
  gap: 12px;
}

.disclosure-actions {
  display: grid;
  grid-template-columns: 1fr 1fr 1fr;
  gap: 12px;
  margin-bottom: 12px;
}

@media (max-width: 1380px) {
  .disclosure-layout {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 760px) {
  .disclosure-filter-grid,
  .side-form-grid,
  .side-chart-grid,
  .disclosure-actions {
    grid-template-columns: 1fr;
  }
}
</style>
