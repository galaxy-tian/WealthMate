<template>
  <div class="operation-page" v-loading="loading">
    <el-row :gutter="14" class="operation-row">
      <el-col v-for="card in metricCards" :key="card.title" :xl="4" :lg="8" :md="8" :sm="12" :xs="24">
        <OperationMetricCard v-bind="card" />
      </el-col>
    </el-row>

    <SearchPanel :model="filters" :loading="loading" @search="filters.pageNo=1; loadFactors()" @reset="resetFilters">
      <template #extra>
        <SourceTag source="/api/factors + /api/factor-import-logs + /api/factor-trees" />
      </template>
      <div class="operation-filter-grid">
        <el-form-item label="因子名称/编码">
          <el-input v-model="filters.keyword" clearable placeholder="请输入名称或编码" />
        </el-form-item>
        <el-form-item label="因子类型">
          <el-select v-model="filters.factorType" clearable placeholder="全部">
            <el-option label="基础因子" value="BASIC" />
            <el-option label="衍生因子" value="DERIVED" />
          </el-select>
        </el-form-item>
        <el-form-item label="目标对象">
          <el-select v-model="filters.targetType" clearable placeholder="全部">
            <el-option label="基金" value="FUND" />
            <el-option label="公司" value="COMPANY" />
            <el-option label="组合" value="PORTFOLIO" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filters.status" clearable placeholder="全部">
            <el-option label="启用" value="ACTIVE" />
            <el-option label="停用" value="INACTIVE" />
          </el-select>
        </el-form-item>
        <el-form-item label="来源">
          <el-select v-model="filters.sourceType" clearable placeholder="全部">
            <el-option label="财务数据" value="FINANCE" />
            <el-option label="行情数据" value="MARKET" />
            <el-option label="计算生成" value="DERIVED" />
            <el-option label="人工维护" value="MANUAL" />
            <el-option label="导入文件" value="IMPORT" />
          </el-select>
        </el-form-item>
      </div>
      <template #actions>
        <div class="operation-filter-actions">
          <el-button type="primary" :icon="Search" @click="filters.pageNo=1; loadFactors()">查询</el-button>
          <el-button :icon="RefreshRight" @click="resetFilters">重置</el-button>
          <span class="operation-muted">运营端只读，因子维护由研究员在研究端完成</span>
        </div>
      </template>
    </SearchPanel>

    <div class="factor-main-grid">
      <DataTable
        v-model:page-no="filters.pageNo"
        v-model:page-size="filters.pageSize"
        :rows="factors"
        :total="total"
        row-key="factorId"
        :loading="loading"
        @update:page-no="loadFactors"
        @update:page-size="loadFactors"
      >
        <template #header>
          <div class="operation-card-header">
            <div>
              <div class="operation-card-title">因子列表</div>
            </div>
            <SourceTag source="/api/factors" />
          </div>
        </template>
        <el-table-column label="因子名称" min-width="150">
          <template #default="{ row }">
            <strong>{{ cleanText(row.factorName) || '-' }}</strong>
            <p class="operation-muted">{{ factorCategoryText(row.factorCategory) }}</p>
          </template>
        </el-table-column>
        <el-table-column label="因子类型" width="110">
          <template #default="{ row }"><el-tag effect="light" :type="row.factorType === 'DERIVED' ? 'primary' : 'success'">{{ factorTypeText(row.factorType) }}</el-tag></template>
        </el-table-column>
        <el-table-column label="目标对象" width="110">
          <template #default="{ row }">{{ targetTypeText(row.targetType) }}</template>
        </el-table-column>
        <el-table-column label="来源" width="120">
          <template #default="{ row }">{{ sourceTypeText(row.sourceType) }}</template>
        </el-table-column>
        <el-table-column label="创建时间" width="140">
          <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }"><StatusTag :value="row.status" /></template>
        </el-table-column>
        <el-table-column label="操作" width="210" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="selectFactor(row)">详情</el-button>
            <el-button link type="primary" @click="loadDistribution(row)">查看分布</el-button>
          </template>
        </el-table-column>
      </DataTable>

      <div class="factor-side">
        <ChartCard
          title="因子分布"
          source="/api/factors/{factorId}/distribution"
          :option="metricPieOption('因子分布', distributionData, selectedFactor?.factorName || '因子')"
          :empty="distributionData.length === 0"
          height="260"
        />
        <ChartCard
          title="最近因子更新趋势"
          source="/api/factor-import-logs 聚合"
          :option="trendLineOption('导入成功数', importTrend)"
          :empty="importTrend.length === 0"
          height="260"
        />
      </div>
    </div>

    <div class="factor-bottom-grid">
      <DataTable :rows="importLogs" :total="importLogs.length" row-key="importLogId" :pagination="false" :loading="loading">
        <template #header>
          <div class="operation-card-header">
            <div>
              <div class="operation-card-title">导入任务列表</div>
            </div>

          </div>
        </template>
        <el-table-column label="批次号" prop="batchNo" min-width="150" show-overflow-tooltip />
        <el-table-column label="文件名" prop="fileName" min-width="160" show-overflow-tooltip />
        <el-table-column label="成功/失败" width="120">
          <template #default="{ row }">{{ row.successCount || 0 }} / {{ row.failCount || 0 }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }"><StatusTag :value="row.importStatus" /></template>
        </el-table-column>
      </DataTable>



      <el-card class="operation-card" shadow="never">
        <template #header>
          <div class="operation-card-header">
            <div>
              <div class="operation-card-title">最近操作记录</div>
            </div>
            <SourceTag source="/api/factor-import-logs 聚合" mock />
          </div>
        </template>
        <div v-if="importLogs.length" class="operation-list">
          <div v-for="log in importLogs.slice(0, 5)" :key="log.importLogId" class="operation-list-row">
            <div>
              <strong>{{ log.batchNo || '导入任务' }}</strong>
              <div class="operation-muted">{{ log.fileName || log.factorCode || '-' }}</div>
            </div>
            <span class="operation-muted">{{ formatDate(log.createdAt) }}</span>
          </div>
        </div>
        <EmptyState v-else description="暂无操作记录" />
      </el-card>

      <el-card class="operation-card" shadow="never">
        <template #header>
          <div class="operation-card-header">
            <div>
              <div class="operation-card-title">因子树预览</div>
            </div>
            <SourceTag source="/api/factor-trees/{id}/nodes" />
          </div>
        </template>
        <el-tree v-if="treeNodes.length" :data="treeNodes" node-key="nodeId" :props="{ label: 'nodeName', children: 'children' }" default-expand-all />
        <EmptyState v-else description="暂无因子树节点" />
      </el-card>
    </div>

    <el-dialog v-model="createVisible" title="新增因子" width="560px">
      <el-form :model="createForm" label-width="96px">
        <el-form-item label="因子编码" required><el-input v-model="createForm.factorCode" /></el-form-item>
        <el-form-item label="因子名称" required><el-input v-model="createForm.factorName" /></el-form-item>
        <el-form-item label="因子类型" required>
          <el-select v-model="createForm.factorType">
            <el-option label="基础因子" value="BASIC" />
            <el-option label="衍生因子" value="DERIVED" />
          </el-select>
        </el-form-item>
        <el-form-item label="目标对象" required>
          <el-select v-model="createForm.targetType">
            <el-option label="基金" value="FUND" />
            <el-option label="公司" value="COMPANY" />
          </el-select>
        </el-form-item>
        <el-form-item label="来源"><el-input v-model="createForm.sourceType" placeholder="导入文件 / 人工维护 / 计算生成" /></el-form-item>
        <el-form-item label="公式"><el-input v-model="createForm.formula" /></el-form-item>
        <el-form-item label="描述"><el-input v-model="createForm.description" type="textarea" :rows="3" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitCreate">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { ArrowDown, Collection, Finished, Plus, RefreshRight, Search, Setting, Upload, VideoPlay } from '@element-plus/icons-vue'
import ChartCard from '@/components/chart/ChartCard.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import StatusTag from '@/components/common/StatusTag.vue'
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import SearchPanel from '@/components/form/SearchPanel.vue'
import DataTable from '@/components/table/DataTable.vue'
import {
  calculateDerivedFactor,
  createFactor,
  getFactorDistribution,
  getFactorImportLogs,
  getFactorTreeNodes,
  getFactorTrees,
  getFactors,
} from '@/api/factor'
import { cleanText, factorCategoryText, factorSourceTypeText, formatDate, toChineseBusinessText, toNumber } from '@/utils/format'
import { metricPieOption, trendLineOption } from '@/utils/operationChart'
import type { ChartMetricItem, ChartTrendItem } from '@/types/common'
import type { Factor, FactorCreatePayload, FactorImportLog, FactorTreeNode } from '@/types/operation'

const loading = ref(false)
const saving = ref(false)
const factors = ref<Factor[]>([])
const importLogs = ref<FactorImportLog[]>([])
const treeNodes = ref<FactorTreeNode[]>([])
const total = ref(0)
const selectedFactor = ref<Factor | null>(null)
const distributionData = ref<ChartMetricItem[]>([])
const createVisible = ref(false)

const filters = reactive({
  keyword: '',
  factorType: '',
  targetType: '',
  status: '',
  sourceType: '',
  pageNo: 1,
  pageSize: 10,
})

const createForm = reactive<FactorCreatePayload>({
  factorCode: '',
  factorName: '',
  factorType: 'BASIC',
  targetType: 'FUND',
  sourceType: 'IMPORT',
  formula: '',
  description: '',
  status: 'ACTIVE',
})

const today = new Date().toISOString().slice(0, 10)

const metricCards = computed(() => {
  const base = factors.value.filter((item) => ['BASIC', 'BASE'].includes(String(item.factorType))).length
  const derived = factors.value.filter((item) => item.factorType === 'DERIVED').length
  const active = factors.value.filter((item) => item.status === 'ACTIVE').length
  const todayUpdated = factors.value.filter((item) => String(item.createdAt || '').startsWith(today)).length
  return [
    { title: '因子总数', value: total.value, icon: Collection },
    { title: '基础因子', value: base, icon: Finished, iconColor: '#16a34a' },
    { title: '衍生因子', value: derived, icon: Setting, iconColor: '#8b5cf6' },
    { title: '启用中', value: active, icon: VideoPlay, iconColor: '#5931b5' },
    { title: '今日更新', value: todayUpdated, icon: Upload, iconColor: '#0891b2' },
    { title: '待计算任务', value: 0, icon: Setting, iconColor: '#f97316' },
  ]
})

const importTrend = computed<ChartTrendItem[]>(() => {
  const bucket = new Map<string, number>()
  importLogs.value.forEach((log) => {
    const date = String(log.createdAt || '').slice(0, 10)
    if (!date) return
    bucket.set(date, (bucket.get(date) || 0) + toNumber(log.successCount))
  })
  return Array.from(bucket.entries()).map(([date, value]) => ({ date, value }))
})

function factorTypeText(value?: string) {
  return value === 'DERIVED' ? '衍生因子' : ['BASIC', 'BASE'].includes(String(value)) ? '基础因子' : toChineseBusinessText(value)
}

function targetTypeText(value?: string) {
  const map: Record<string, string> = { FUND: '基金', COMPANY: '公司', PORTFOLIO: '组合' }
  return map[String(value || '')] || toChineseBusinessText(value)
}

function sourceTypeText(value?: string) {
  const map: Record<string, string> = { FINANCE: '财务数据', MARKET: '行情数据', CALC: '计算生成', DERIVED: '计算生成', MANUAL: '人工维护', IMPORT: '导入文件' }
  return map[String(value || '')] || factorSourceTypeText(value)
}

function showComingSoon(name: string) {
  ElMessage.info(`${name}后端能力后续开放，当前不伪造操作结果`)
}

function openCreate() {
  createVisible.value = true
}

function resetFilters() {
  filters.keyword = ''
  filters.factorType = ''
  filters.targetType = ''
  filters.status = ''
  filters.sourceType = ''
  filters.pageNo = 1
  loadFactors()
}

function selectFactor(row: Factor) {
  selectedFactor.value = row
  loadDistribution(row)
}

async function loadDistribution(row?: Factor) {
  const factor = row || selectedFactor.value || factors.value[0]
  if (!factor?.factorId) {
    distributionData.value = []
    return
  }
  selectedFactor.value = factor
  const res = await getFactorDistribution(factor.factorId, { targetType: factor.targetType, bucketCount: 6 }).catch(() => null)
  const buckets = res?.data?.buckets || res?.data?.data || []
  distributionData.value = buckets.map((item) => ({
    name: item.name || item.label || item.range || '未分桶',
    value: toNumber(item.count ?? item.value),
  }))
}

async function calculateSelected() {
  const factor = selectedFactor.value || factors.value.find((item) => item.factorType === 'DERIVED')
  if (!factor?.factorId) {
    ElMessage.warning('请先选择一个衍生因子')
    return
  }
  if (factor.factorType !== 'DERIVED') {
    ElMessage.warning('基础因子暂无计算任务，请选择衍生因子')
    return
  }
  const res = await calculateDerivedFactor(factor.factorId, { targetType: factor.targetType || 'FUND', targetIds: [], valueDate: today }).catch(() => null)
  if (res?.data) {
    ElMessage.success(`计算请求已提交，成功 ${res.data.successCount || 0} 条，失败 ${res.data.failCount || 0} 条`)
  }
}

async function submitCreate() {
  if (!createForm.factorCode || !createForm.factorName) {
    ElMessage.warning('请填写因子编码和名称')
    return
  }
  saving.value = true
  try {
    await createFactor(createForm)
    ElMessage.success('新增因子已提交')
    createVisible.value = false
    await loadFactors()
  } finally {
    saving.value = false
  }
}

async function loadFactors() {
  loading.value = true
  try {
    const [factorRes, logRes] = await Promise.all([
      getFactors({
        keyword: filters.keyword || undefined,
        factorType: filters.factorType || undefined,
        targetType: filters.targetType || undefined,
        status: filters.status || undefined,
        sourceType: filters.sourceType || undefined,
        pageNo: filters.pageNo,
        pageSize: filters.pageSize,
      }),
      getFactorImportLogs({ pageNo: 1, pageSize: 6 }).catch(() => null),
    ])
    factors.value = factorRes.data?.records || []
    total.value = factorRes.data?.total || 0
    importLogs.value = logRes?.data?.records || []
    if (!selectedFactor.value && factors.value.length) {
      selectedFactor.value = factors.value[0]
      await loadDistribution(selectedFactor.value)
    }
  } finally {
    loading.value = false
  }
}

async function loadTree() {
  const treeRes = await getFactorTrees({ pageNo: 1, pageSize: 1 }).catch(() => null)
  const firstTree = treeRes?.data?.records?.[0]
  if (!firstTree?.treeId) return
  const nodeRes = await getFactorTreeNodes(firstTree.treeId).catch(() => null)
  treeNodes.value = nodeRes?.data || []
}

onMounted(async () => {
  await Promise.all([loadFactors(), loadTree()])
})
</script>

<style scoped>
.factor-main-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 360px;
  gap: 16px;
}

.factor-side {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.factor-bottom-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(280px, 0.85fr) minmax(280px, 0.85fr) minmax(280px, 0.85fr);
  gap: 16px;
}

@media (max-width: 1420px) {
  .factor-main-grid,
  .factor-bottom-grid {
    grid-template-columns: 1fr;
  }
}
</style>
