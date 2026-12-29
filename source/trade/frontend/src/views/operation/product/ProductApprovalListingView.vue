<template>
  <div class="operation-page approval-page" v-loading="loading || processing">
    <SearchPanel align-actions :model="filters" :loading="loading" @search="handleSearch" @reset="resetFilters">
      <template #extra>
        <SourceTag source="/api/portfolio-products + /api/product-approvals 前端聚合检查清单" />
      </template>
      <div class="operation-filter-grid" @keyup.enter="handleSearch">
        <el-form-item label="审核状态">
          <el-select v-model="filters.approvalStatus" clearable placeholder="全部">
            <el-option label="待审核" value="PENDING" />
            <el-option label="审核通过" value="APPROVED" />
            <el-option label="审核驳回" value="REJECTED" />
          </el-select>
        </el-form-item>
        <el-form-item label="产品状态">
          <el-select v-model="filters.productStatus" clearable placeholder="全部">
            <el-option v-for="item in productStatusOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="风险等级">
          <el-select v-model="filters.riskLevel" clearable placeholder="全部">
            <el-option v-for="item in riskOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="申请时间">
          <el-date-picker v-model="dateRange" type="daterange" range-separator="-" start-placeholder="开始日期" end-placeholder="结束日期" value-format="YYYY-MM-DD" />
        </el-form-item>
        <el-form-item label="名称 / 代码">
          <el-input v-model="filters.keyword" clearable placeholder="请输入产品名称或代码" />
        </el-form-item>
      </div>
      <template #actions>
        <div class="operation-filter-actions">
          <el-button text @click="resetFilters">重置</el-button>
          <el-button type="primary" :loading="loading" @click="handleSearch">查询</el-button>
          <el-button :disabled="loading || !tabRows.length" @click="exportApprovals">导出当前选项卡</el-button>
        </div>
      </template>
    </SearchPanel>

    <div class="approval-metrics">
      <OperationMetricCard v-for="card in metricCards" :key="card.title" v-bind="card" />
    </div>

    <div class="approval-layout">
      <DataTable
        v-model:page-no="filters.pageNo"
        v-model:page-size="filters.pageSize"
        :rows="tabRows"
        :total="tabRows.length"
        row-key="product.productId"
        highlight-current-row
        :current-row-key="selectedTask?.product.productId ?? -1"
        :loading="loading"
        :pagination="false"
        @row-click="selectTask"
      >
        <template #header>
          <div class="approval-table-head">
            <el-tabs v-model="activeTab" class="approval-tabs">
              <el-tab-pane label="全部" name="ALL" />
              <el-tab-pane label="待审核" name="PENDING" />
              <el-tab-pane label="审核中" name="PROCESSING" />
              <el-tab-pane label="审核通过" name="APPROVED" />
              <el-tab-pane label="审核驳回" name="REJECTED" />
              <el-tab-pane label="已上架" name="LISTED" />
              <el-tab-pane label="已下架 / 暂停 / 终止" name="CLOSED" />
            </el-tabs>
            <SourceTag source="/api/product-approvals + 产品状态前端聚合" />
          </div>
        </template>
        <el-table-column label="产品名称 / 代码" min-width="166" fixed="left">
          <template #default="{ row }">
            <button class="link-cell" @click.stop="router.push(`/operation/products/${row.product.productId}`)">
              <strong>{{ cleanText(row.product.productName) || '-' }}</strong>
              <span>{{ row.product.productCode || '-' }}</span>
            </button>
          </template>
        </el-table-column>
        <el-table-column label="风险等级" width="88">
          <template #default="{ row }">
            <el-tag :type="riskType(row.product.riskLevel)" effect="light">{{ riskLabel(row.product.riskLevel) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="申请状态" width="94">
          <template #default="{ row }"><StatusTag :value="row.approvalStatus" :map="approvalLabels" /></template>
        </el-table-column>
        <el-table-column label="申请时间" width="152">
          <template #default="{ row }">{{ formatDateTime(row.submittedAt) }}</template>
        </el-table-column>
        <el-table-column label="申请人" width="80">
          <template #default="{ row }">{{ row.approval?.submitterName || row.product.creatorName || '—' }}</template>
        </el-table-column>
        <el-table-column label="当前节点" width="94">
          <template #default="{ row }">{{ currentNode(row) }}</template>
        </el-table-column>
        <el-table-column label="停留时长" width="94">
          <template #default="{ row }">{{ row.approvalStatus === 'PENDING' ? stayDuration(row.submittedAt) : '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="256" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click.stop="selectTask(row)">查看</el-button>
            <el-button link type="primary" @click.stop="router.push(`/operation/products/${row.product.productId}/edit`)">编辑</el-button>
            <el-button link type="primary" :disabled="!canReview(row)" :title="can(PERMISSIONS.PORTFOLIO_APPROVAL_DECISION) ? '' : NO_PERMISSION_TIP" @click.stop="decide(row, 'APPROVED')">通过</el-button>
            <el-button link type="danger" :disabled="!canReview(row)" :title="can(PERMISSIONS.PORTFOLIO_APPROVAL_DECISION) ? '' : NO_PERMISSION_TIP" @click.stop="decide(row, 'REJECTED')">驳回</el-button>
            <el-dropdown @command="(command: string) => handleStatusCommand(command, row)">
              <el-button link type="primary">更多<el-icon class="el-icon--right"><ArrowDown /></el-icon></el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item :disabled="!canChangeStatus('list', row)" command="list">上架</el-dropdown-item>
                  <el-dropdown-item :disabled="!canChangeStatus('suspend', row)" command="suspend">暂停</el-dropdown-item>
                  <el-dropdown-item :disabled="!canChangeStatus('offline', row)" command="offline">下架</el-dropdown-item>
                  <el-dropdown-item :disabled="!canChangeStatus('terminate', row)" command="terminate">终止</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
        </el-table-column>
      </DataTable>

      <aside class="approval-side">
        <el-card class="operation-card side-card" shadow="never">
          <template #header>
            <div class="operation-card-header">
              <div class="operation-card-title">产品基本信息</div>
              <el-button v-if="selectedTask" link type="primary" @click="router.push(`/operation/products/${selectedTask.product.productId}`)">查看详情</el-button>
            </div>
          </template>
          <template v-if="selectedTask">
            <h3>{{ cleanText(selectedTask.product.productName) }}</h3>
            <div class="side-detail-list">
              <div v-if="detail?.formMetadata"><span>组合管理人</span><strong>{{ detail.formMetadata.managerName || '未设置' }}</strong></div>
              <div v-if="detail?.formMetadata"><span>业绩基准</span><strong>{{ detail.formMetadata.benchmark || '未设置' }}</strong></div>
              <div v-if="detail?.formMetadata"><span>披露频率</span><strong>{{ detail.formMetadata.disclosureFrequency || '未设置' }}</strong></div>
              <div><span>产品代码</span><strong>{{ selectedTask.product.productCode }}</strong></div>
              <div><span>风险等级</span><strong>{{ riskLabel(selectedTask.product.riskLevel) }}</strong></div>
              <div><span>策略类型</span><strong>{{ cleanText(selectedTask.product.strategyName) || `策略 ${selectedTask.product.strategyId || '-'}` }}</strong></div>
              <div><span>申请人</span><strong>{{ selectedTask.approval?.submitterName || selectedTask.product.creatorName || '—' }}</strong></div>
              <div v-if="selectedTask.approval?.auditorName"><span>审核人</span><strong>{{ selectedTask.approval.auditorName }}</strong></div>
              <div v-if="selectedTask.product.productCode?.startsWith('PF-')"><span>投研来源</span>
                <el-button link type="primary" @click="router.push({path:'/operation/handoff',query:{productId:selectedTask.product.productId}})">查看原始配权与回测</el-button>
              </div>
              <div v-if="selectedTask.approval"><span>申请编号</span><strong>{{ selectedTask.approval.auditNo || selectedTask.approval.approvalId }}</strong></div>
              <div><span>申请时间</span><strong>{{ formatDateTime(selectedTask.submittedAt) }}</strong></div>
              <div><span>产品状态</span><StatusTag :value="selectedTask.product.status" :map="productLabels" /></div>
            </div>
          </template>
          <EmptyState v-else description="请选择审核任务" />
        </el-card>

        <el-card class="operation-card side-card" shadow="never">
          <template #header>
            <div class="operation-card-header">
              <div class="operation-card-title">审核流程</div>
              <SourceTag source="/api/product-approvals + 前端节点口径" />
            </div>
          </template>
          <el-timeline v-if="approvalTimeline.length">
            <el-timeline-item
              v-for="item in approvalTimeline"
              :key="item.title"
              :type="item.type"
              :timestamp="item.time"
            >
              <strong>{{ item.title }}</strong>
              <p>{{ item.desc }}</p>
            </el-timeline-item>
          </el-timeline>
          <EmptyState v-else description="暂无流程" />
        </el-card>

        <el-card class="operation-card side-card" shadow="never">
          <template #header>
            <div class="operation-card-header">
              <div>
                <div class="operation-card-title">审核清单</div>
                <div v-if="detail" class="operation-card-subtitle">完整度：{{ checklistProgress }}%</div>
              </div>
              <SourceTag source="前端聚合检查清单" />
            </div>
          </template>
          <div v-if="selectedTask && detail" class="checklist">
            <div v-for="item in checklist" :key="item.label" class="check-item">
              <el-icon :class="item.done ? 'is-pass' : 'is-warn'"><component :is="item.done ? CircleCheck : Warning" /></el-icon>
              <span>{{ item.label }}</span>
              <em>{{ item.done ? '已完成' : item.remark }}</em>
            </div>
          </div>
          <EmptyState v-else description="暂无清单" />
        </el-card>

        <el-card class="operation-card side-card" shadow="never">
          <template #header><div class="operation-card-title">审批意见</div></template>
          <p v-if="selectedTask?.approvalStatus === 'PENDING' && selectedTask.approval?.opinion" style="overflow-wrap:anywhere">送审说明：{{ selectedTask.approval.opinion }}</p>
          <p v-if="selectedTask?.approvalStatus !== 'PENDING' && selectedTask?.approval?.opinion">{{ selectedTask.approval.opinion }}</p>
          <el-input v-model="approvalOpinion" :disabled="!reviewReady" type="textarea" :rows="4" maxlength="500" show-word-limit :placeholder="reviewReady ? '请输入审批意见，驳回时必须填写原因' : '请选择可处理的待审核申请'" />
          <div class="approval-actions">
            <el-button :disabled="!reviewReady || !approvalOpinion.trim()" @click="decide(selectedTask,'REJECTED')">驳回</el-button>
            <el-button :disabled="!reviewReady || !approvalOpinion.trim() || !can(PERMISSIONS.PORTFOLIO_PRODUCT_LIST)" type="primary" @click="decide(selectedTask,'APPROVED',true)">通过并上架</el-button>
          </div>
        </el-card>
      </aside>
    </div>
  </div>
</template>

<script setup lang="ts">
import { operationCsv } from '@/utils/operationCsv' 
import { collectPages } from '@/utils/searchPages'
import { computed, onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowDown, CircleCheck, Clock, Finished, SwitchButton, Upload, Warning } from '@element-plus/icons-vue'
import DataTable from '@/components/table/DataTable.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import SearchPanel from '@/components/form/SearchPanel.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import StatusTag from '@/components/common/StatusTag.vue'
import { PERMISSIONS, NO_PERMISSION_TIP } from '@/constants/permissions'
import { usePermission } from '@/composables/usePermission'
import {
  decideProductApproval,
  getPortfolioDisclosures,
  getPortfolioHoldings,
  getPortfolioPerformanceSummary,
  getPortfolioProductDetail,
  getPortfolioProducts,
  getPortfolioRule,
  getProductApprovals,
  listPortfolioProduct,
  suspendPortfolioProduct,
  updatePortfolioProductStatus,
} from '@/api/portfolio'
import { cleanText, formatDate, riskText, riskType, statusText, toNumber } from '@/utils/format'
import type { ElementStatusType } from '@/utils/format'
import type {
  PortfolioHolding,
  PortfolioPerformanceSummary,
  PortfolioProduct,
  PortfolioProductDetail,
  PortfolioProductRule,
  ProductApproval,
  ProductDisclosure,
} from '@/types/portfolio'

interface ApprovalTask {
  product: PortfolioProduct
  approval?: ProductApproval | null
  approvalStatus: string
  submittedAt?: string | null
  approvedAt?: string | null
}

interface ApprovalTimelineItem {
  title: string
  desc: string
  time: string
  type: ElementStatusType
}

const router = useRouter()
const route = useRoute()
const { can } = usePermission()
const loading = ref(false)
const activeTab = ref('ALL')
const approvalOpinion = ref('')
const processing = ref(false)
let listVersion = 0
let detailVersion = 0
const tasks = ref<ApprovalTask[]>([])
const selectedTask = ref<ApprovalTask | null>(null)
const detail = ref<PortfolioProductDetail | null>(null)
const holdings = ref<PortfolioHolding[]>([])
const rule = ref<PortfolioProductRule | null>(null)
const disclosures = ref<ProductDisclosure[]>([])
const summary = ref<PortfolioPerformanceSummary | null>(null)
const dateRange = ref<[string, string] | []>([])

const filters = reactive({
  approvalStatus: '',
  productStatus: '',
  riskLevel: '',
  keyword: String(route.query.productCode || ''),
  pageNo: 1,
  pageSize: 30,
})

const riskOptions = [
  { label: '低风险', value: 'LOW' },
  { label: '中低风险', value: 'MEDIUM_LOW' },
  { label: '中风险', value: 'MEDIUM' },
  { label: '中高风险', value: 'MEDIUM_HIGH' },
  { label: '高风险', value: 'HIGH' },
]
const productStatusOptions = [
  { label: '草稿', value: 'DRAFT' },
  { label: '审核中（已送审）', value: 'PROCESSING' },
  { label: '审核通过', value: 'APPROVED' },
  { label: '审核驳回', value: 'REJECTED' },
  { label: '已上架', value: 'LISTED' },
  { label: '已暂停', value: 'SUSPENDED' },
  { label: '已下架', value: 'OFFLINE' },
  { label: '已终止', value: 'TERMINATED' },
]

const productLabels = { SUBMITTED: '已送审', UNDER_REVIEW: '审核中', PENDING_APPROVAL: '已送审', APPROVED: '审核通过', REJECTED: '审核驳回' }
const approvalLabels = { PENDING: '待审核', APPROVED: '审核通过', REJECTED: '审核驳回', DRAFT: '未送审', UNKNOWN: '无申请记录' }
const inReview = (status?: string | null) => ['SUBMITTED', 'UNDER_REVIEW', 'PENDING_APPROVAL'].includes(status || '')

function shouldIncludeTestData(value?: string | null) {
  const normalized = String(value || '').trim().toLowerCase()
  return normalized.includes('e2e_') || normalized.includes('portfolio product') || normalized.includes('smoke test product')
}

const filteredRows = computed(() => {
  const keyword = filters.keyword.trim().toLowerCase()
  const [startDate, endDate] = dateRange.value || []
  return tasks.value.filter((item) => {
    const product = item.product
    const productStatus = String(product.status || '').toUpperCase()
    const applyDate = formatDate(item.submittedAt)
    const matchKeyword = !keyword || `${product.productName} ${product.productCode}`.toLowerCase().includes(keyword)
    const matchApproval = !filters.approvalStatus || item.approvalStatus === filters.approvalStatus
    const matchProduct = !filters.productStatus || (filters.productStatus === 'PROCESSING' ? inReview(productStatus) : productStatus === filters.productStatus)
    const matchRisk = !filters.riskLevel || riskText(product.riskLevel) === riskText(filters.riskLevel)
    const matchDate = !startDate || !endDate || (item.submittedAt && applyDate >= startDate && applyDate <= endDate)
    return matchKeyword && matchApproval && matchProduct && matchRisk && matchDate
  })
})

function rowsFor(tab: string) {
  if (tab === 'ALL') return filteredRows.value
  if (tab === 'PROCESSING') return filteredRows.value.filter(item => inReview(item.product.status))
  if (tab === 'LISTED') return filteredRows.value.filter(item => item.product.status === 'LISTED')
  if (tab === 'CLOSED') return filteredRows.value.filter(item => ['OFFLINE', 'SUSPENDED', 'TERMINATED'].includes(item.product.status || ''))
  return filteredRows.value.filter(item => item.approvalStatus === tab)
}
const tabRows = computed(() => rowsFor(activeTab.value))
const metricCards = computed(() => [
  { title: '待审核申请', value: rowsFor('PENDING').length, icon: Clock, iconColor: '#f97316' },
  { title: '审核中产品', value: rowsFor('PROCESSING').length, icon: SwitchButton, iconColor: '#5931b5' },
  { title: '审核通过申请', value: rowsFor('APPROVED').length, icon: CircleCheck, iconColor: '#16a34a' },
  { title: '审核驳回申请', value: rowsFor('REJECTED').length, icon: Warning, iconColor: '#ef4444' },
  { title: '已上架数量', value: rowsFor('LISTED').length, icon: Upload, iconColor: '#8b5cf6' },
  { title: '下架 / 暂停 / 终止', value: rowsFor('CLOSED').length, icon: Finished, iconColor: '#64748b' },
])

const checklist = computed(() => [
  { label: '产品基本信息', done: Boolean(detail.value?.productId), remark: '待完善' },
  { label: '成分基金配置', done: holdings.value.length > 0, remark: '待完善' },
  { label: '交易规则配置', done: Boolean(rule.value?.ruleId), remark: '待完善' },
  { label: '产品风险分级', done: Boolean(detail.value?.riskLevel), remark: '待完善' },
  { label: '成分权重合计 100%', done: Math.abs(holdings.value.reduce((sum,h) => sum + Number(h.targetWeight || 0), 0) - 1) < 0.000001, remark: '待核对' },
  { label: '信息披露材料', done: disclosures.value.length > 0, remark: '待完善' },
  ...(summary.value?.latestDate ? [{ label: '历史业绩数据', done: true, remark: '' }] : []),
])

const checklistProgress = computed(() => {
  if (!checklist.value.length) return 0
  return Math.round((checklist.value.filter((item) => item.done).length / checklist.value.length) * 100)
})

const approvalTimeline = computed<ApprovalTimelineItem[]>(() => {
  const task = selectedTask.value
  if (!task?.approval) return []
  const items: ApprovalTimelineItem[] = [
    { title: '提交申请', desc: task.approval.submitterName || '已送审', time: formatDateTime(task.submittedAt), type: 'primary' },
  ]
  if (task.approvalStatus === 'PENDING') {
    items.push({ title: '待审核', desc: '等待审批意见', time: '', type: 'primary' })
  } else if (['APPROVED', 'REJECTED'].includes(task.approvalStatus)) {
    const approved = task.approvalStatus === 'APPROVED'
    items.push({title: approved ? '审核通过' : '审核驳回', desc: task.approval.auditorName || '', time: formatDateTime(task.approvedAt), type: approved ? 'success' : 'danger'})
  }
  if (task.product.status === 'LISTED') items.push({title: '上架发布', desc: '已上架', time: formatDateTime(detail.value?.listedTime), type: 'success'})
  return items
})

function riskLabel(value?: string | number | null) {
  return riskText(value)
}

function latestApproval(approvals: ProductApproval[], productId: number) {
  return approvals.filter(item => item.productId === productId).sort((a, b) => b.approvalId - a.approvalId)[0] || null
}

function approvalStatus(product: PortfolioProduct, approval?: ProductApproval | null) {
  if (product.status === 'DRAFT') return 'DRAFT'
  if (approval?.status === 'PENDING' && !inReview(product.status)) return 'UNKNOWN'
  return approval?.status || 'UNKNOWN'
}

function currentNode(row: ApprovalTask) {
  const productStatus = String(row.product.status || '').toUpperCase()
  if (productStatus === 'LISTED') return '已上架'
  if (productStatus === 'SUSPENDED') return '已暂停'
  if (productStatus === 'OFFLINE') return '已下架'
  if (productStatus === 'TERMINATED') return '已终止'
  const status = row.approvalStatus
  if (status === 'PENDING') return '已送审'
  if (status === 'APPROVED') return '待上架'
  if (status === 'REJECTED') return '已驳回'
  return statusText(row.product.status)
}

function stayDuration(value?: string | null) {
  if (!value) return '-'
  const time = new Date(value).getTime()
  if (!Number.isFinite(time)) return '-'
  const hours = Math.max(0, Math.round((Date.now() - time) / 36e5))
  if (hours === 0) return '不足 1 小时'
  if (hours < 24) return `${hours}小时`
  return `${Math.floor(hours / 24)}天${hours % 24}小时`
}

function formatDateTime(value?: string | null) {
  if (!value) return '-'
  return String(value).replace('T', ' ').slice(0, 16)
}

function exportApprovals() {
  operationCsv('产品审核任务', ['审核编号','产品代码','产品名称','风险等级','申请人','申请日期','审核状态','当前节点','审批日期'],
    tabRows.value.map(row=>[row.approval?.auditNo||row.approval?.approvalId,row.product.productCode,row.product.productName,
      riskLabel(row.product.riskLevel),row.approval?.submitterName||row.product.creatorName,formatDateTime(row.submittedAt),
      approvalLabels[row.approvalStatus as keyof typeof approvalLabels] || row.approvalStatus,currentNode(row),formatDateTime(row.approvedAt)]))
}

function clearSelection() {
  ++detailVersion
  selectedTask.value = null
  approvalOpinion.value = ''
  detail.value = null
  holdings.value = []
  rule.value = null
  disclosures.value = []
  summary.value = null
}

watch([filters, dateRange, activeTab], clearSelection, { deep: true, flush: 'sync' })
watch([() => filters.approvalStatus, () => filters.productStatus], () => { activeTab.value = 'ALL' }, { flush: 'sync' })
watch(() => route.query.productCode, code => {
  filters.keyword = String(code || '')
  activeTab.value = 'ALL'
  handleSearch()
})

function visibleTask(row: ApprovalTask) {
  return !loading.value && row.product.productId > 0 && tabRows.value.includes(row)
}

function pendingApprovalId(row: ApprovalTask) {
  const approval = row.approval
  return inReview(row.product.status) && approval?.productId === row.product.productId && approval.status === 'PENDING' &&
    Number.isSafeInteger(approval.approvalId) && approval.approvalId > 0 ? approval.approvalId : 0
}

function canReview(row: ApprovalTask) {
  return !processing.value && visibleTask(row) && !!pendingApprovalId(row) && can(PERMISSIONS.PORTFOLIO_APPROVAL_DECISION)
}
const reviewReady = computed(() => !!selectedTask.value && canReview(selectedTask.value)
  && detail.value?.productId === selectedTask.value.product.productId && inReview(detail.value.status))

async function selectTask(row: ApprovalTask) {
  if (processing.value || !visibleTask(row) || selectedTask.value === row && detail.value) return
  clearSelection()
  selectedTask.value = row
  await loadTaskDetail(row.product.productId, detailVersion)
}

async function decide(row: ApprovalTask | null, decision: 'APPROVED' | 'REJECTED', list = false) {
  if (!row || !canReview(row) || list && !can(PERMISSIONS.PORTFOLIO_PRODUCT_LIST)) return
  if (selectedTask.value !== row) await selectTask(row)
  if (selectedTask.value !== row || !reviewReady.value) return
  const opinion = approvalOpinion.value.trim()
  if (!opinion && (decision === 'REJECTED' || list || row.product.productCode?.startsWith('PF-'))) {
    ElMessage.warning(decision === 'REJECTED' ? '请为当前申请填写驳回原因' : '请为当前申请填写复核意见')
    return
  }
  const approvalId = pendingApprovalId(row)
  const productId = row.product.productId
  const version = detailVersion
  const action = list ? '通过并上架' : decision === 'APPROVED' ? '通过' : '驳回'
  const valid = () => version === detailVersion && selectedTask.value === row && visibleTask(row)
    && pendingApprovalId(row) === approvalId
  processing.value = true
  try {
    const confirmed = await ElMessageBox.confirm(
      '确认' + action + '「' + row.product.productName + '」的申请 ' + (row.approval?.auditNo || approvalId) + '？',
      '确认审批', { confirmButtonText: action, cancelButtonText: '取消' }).then(() => true, () => false)
    if (!confirmed || !valid()) return
    const [current, records] = await Promise.all([getPortfolioProductDetail(productId), getProductApprovals(productId)])
    if (!valid()) return
    const latest = latestApproval(records.data || [], productId)
    const productVersion = (current.data as (PortfolioProductDetail & { version?: number }) | null)?.version
    if (current.data?.productId !== productId || current.data.status !== row.product.status ||
        (productVersion != null && latest?.productVersion != null && productVersion !== latest.productVersion) ||
        latest?.approvalId !== approvalId || latest.status !== 'PENDING' || latest.productVersion !== row.approval?.productVersion) {
      ElMessage.warning('申请或产品状态已变化，请重新核对')
      await loadPage()
      return
    }
    await decideProductApproval({ approvalId, decision, opinion: opinion || '审核通过' })
    if (list && !valid()) {
      ElMessage.warning('审核已通过，当前选择已变化，尚未上架')
      await loadPage()
      return
    }
    if (list) {
      try {
        await listPortfolioProduct(productId)
      } catch {
        ElMessage.warning('审核已通过，上架未完成，请核对产品状态')
        await loadPage()
        return
      }
    }
    ElMessage.success('已' + action)
    await loadPage()
  } finally {
    processing.value = false
  }
}

function canChangeStatus(command: string, row: ApprovalTask) {
  if (processing.value || !visibleTask(row)) return false
  const status = row.product.status || ''
  if (command === 'list') return ['APPROVED', 'SUSPENDED'].includes(status) && can(PERMISSIONS.PORTFOLIO_PRODUCT_LIST)
  if (command === 'suspend') return status === 'LISTED' && can(PERMISSIONS.PORTFOLIO_PRODUCT_SUSPEND)
  if (command === 'offline') return ['LISTED', 'SUSPENDED'].includes(status) && can(PERMISSIONS.PORTFOLIO_PRODUCT_STATUS)
  return command === 'terminate' && status !== 'TERMINATED' && can(PERMISSIONS.PORTFOLIO_PRODUCT_STATUS)
}

async function handleStatusCommand(command: string, row: ApprovalTask) {
  if (!canChangeStatus(command, row)) return
  const id = row.product.productId
  processing.value = true
  try {
    const current = (await getPortfolioProductDetail(id)).data
    if (!visibleTask(row) || current?.productId !== id || current.status !== row.product.status) {
      ElMessage.warning('产品状态已变化，请重新核对')
    } else {
      if (command === 'list') await listPortfolioProduct(id)
      else if (command === 'suspend') await suspendPortfolioProduct(id)
      else if (command === 'offline') await updatePortfolioProductStatus(id, 'OFFLINE', '运营端下架产品')
      else await updatePortfolioProductStatus(id, 'TERMINATED', '运营端终止产品')
      ElMessage.success('产品状态已更新')
    }
    await loadPage()
  } finally {
    processing.value = false
  }
}

function handleSearch() {
  filters.pageNo = 1
  loadPage()
}

function resetFilters() {
  filters.approvalStatus = ''
  filters.productStatus = ''
  filters.riskLevel = ''
  filters.keyword = ''
  dateRange.value = []
  activeTab.value = 'ALL'
  handleSearch()
}

async function loadTaskDetail(productId: number, version: number) {
  const [detailRes, holdingRes, ruleRes, disclosureRes, summaryRes] = await Promise.all([
    getPortfolioProductDetail(productId).catch(() => null),
    getPortfolioHoldings(productId).catch(() => null),
    getPortfolioRule(productId).catch(() => null),
    getPortfolioDisclosures(productId, { pageNo: 1, pageSize: 5 }).catch(() => null),
    getPortfolioPerformanceSummary(productId).catch(() => null),
  ])
  if (version !== detailVersion || selectedTask.value?.product.productId !== productId || detailRes?.data?.productId !== productId) return
  detail.value = detailRes.data
  holdings.value = holdingRes?.data || detailRes?.data?.holdings || []
  rule.value = ruleRes?.data || null
  disclosures.value = disclosureRes?.data?.records || []
  summary.value = summaryRes?.data || null
}

async function loadPage() {
  const version = ++listVersion
  clearSelection()
  tasks.value = []
  loading.value = true
  try {
    // Keep one complete result set so clearing a filter also restores the other tabs.
    const query = { includeTestData: shouldIncludeTestData(filters.keyword), pageSize: filters.pageSize }
    const products = await collectPages(pageNo => getPortfolioProducts({ ...query, pageNo }))
    if (version !== listVersion) return
    const rows = await Promise.all(products.map(async product => {
      const res = await getProductApprovals(product.productId).catch(() => null)
      const approval = latestApproval(res?.data || [], product.productId)
      return {
        product, approval, approvalStatus: approvalStatus(product, approval),
        submittedAt: approval?.submittedAt, approvedAt: approval?.approvedAt,
      }
    }))
    if (version === listVersion) tasks.value = rows
  } finally {
    if (version === listVersion) loading.value = false
  }
}

function refreshOnFocus() {
  if (!document.hidden && !processing.value && !loading.value && !approvalOpinion.value &&
      !['INPUT', 'TEXTAREA'].includes(document.activeElement?.tagName || '')) void loadPage()
}
onMounted(loadPage)
window.addEventListener('focus', refreshOnFocus)
onUnmounted(() => {
  ++listVersion
  clearSelection()
  window.removeEventListener('focus', refreshOnFocus)
})
</script>

<style scoped>
.approval-metrics {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 16px;
  padding-top: 16px;
  border-top: 1px solid var(--rule);
}
@media (min-width: 950px) {
  .approval-page :deep(.search-panel__form.operation-query-grid) { grid-template-columns: repeat(3, minmax(0, 1fr)); }
}
@media (max-width: 1080px) {
  .approval-metrics { grid-template-columns: repeat(3, minmax(0, 1fr)); }
}
@media (max-width: 580px) {
  .approval-page :deep(.el-table .el-table-fixed-column--left),
  .approval-page :deep(.el-table .el-table-fixed-column--right) { position: static !important; }
  .approval-metrics { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
.approval-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 330px;
  gap: 16px;
  align-items: start;
}

.approval-layout :deep(.el-table .el-table__cell .cell) { padding:0 8px; }
.approval-layout :deep(.el-table .el-button + .el-button) { margin-left:8px; }
.approval-table-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  width: 100%;
}

.approval-tabs {
  min-width: 0;
  flex: 1;
}

.link-cell {
  font: inherit;
  word-break: break-all;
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

.link-cell span {
  color: #64748b;
  font-size: 12px;
}

.approval-side {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.side-card :deep(.el-card__body) {
  padding: 16px;
}

.side-card h3 {
  margin: 0 0 12px;
  color: #10243e;
  font-size: 16px;
}

.side-detail-list,
.checklist {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.side-detail-list div {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 12px;
  border-bottom: 1px solid #edf2f8;
}

.side-detail-list span,
.operation-muted {
  color: #64748b;
}

.side-detail-list strong {
  color: #0f1f3a;
  text-align: right;
}

.check-item {
  display: grid;
  grid-template-columns: 20px minmax(0, 1fr) auto;
  gap: 8px;
  align-items: center;
  color: #334155;
}

.check-item em {
  color: #94a3b8;
  font-style: normal;
  font-size: 12px;
}

.is-pass {
  color: #16a34a;
}

.is-warn {
  color: #f97316;
}

.approval-actions {
  display: grid;
  grid-template-columns: 1fr 1.3fr;
  gap: 12px;
  margin: 12px 0 8px;
}

@media (max-width: 1438px) {
  .approval-layout {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
