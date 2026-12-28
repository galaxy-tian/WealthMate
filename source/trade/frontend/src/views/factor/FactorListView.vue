<template>
  <div class="factor-page" v-loading="loading">
    <el-row :gutter="14" class="metric-row">
      <el-col v-for="card in metricCards" :key="card.title" :xl="6" :lg="6" :md="12" :sm="12" :xs="24">
        <el-card class="metric-card" shadow="never">
          <span>{{ card.title }}</span>
          <strong>{{ card.value }}</strong>
          <small>{{ card.subtitle }}</small>
        </el-card>
      </el-col>
    </el-row>

    <el-card class="tool-card" shadow="never">
      <el-form :model="filters" label-width="96px">
        <div class="filter-grid">
          <el-form-item label="名称或编码">
            <el-input v-model="filters.keyword" clearable placeholder="输入因子名称或编码" @keyup.enter="filters.pageNo=1; loadFactors()" />
          </el-form-item>
          <el-form-item label="因子类型">
            <el-select v-model="filters.factorType" clearable placeholder="全部">
              <el-option label="基础因子" value="BASIC" />
              <el-option label="衍生因子" value="DERIVED" />
            </el-select>
          </el-form-item>
          <el-form-item label="所属分类">
            <el-select v-model="filters.category" clearable placeholder="全部">
              <el-option v-for="item in categoryOptions" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="采集方式">
            <el-select v-model="filters.dataSource" clearable placeholder="全部">
              <el-option v-for="item in dataSources" :key="item.id" :label="item.sourceName || '-'" :value="item.sourceName || ''" />
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="filters.status" clearable placeholder="全部">
              <el-option label="已启用" value="ACTIVE" />
              <el-option label="已停用" value="INACTIVE" />
            </el-select>
          </el-form-item>
        </div>
        <div class="actions">
          <el-button type="primary" :icon="Search" @click="filters.pageNo=1; loadFactors()">查询</el-button>
          <el-button :icon="RefreshRight" @click="resetFilters">重置</el-button>
          <el-button plain :icon="Upload" @click="router.push('/factors/import')">导入因子</el-button>
          <el-button plain :icon="Share" @click="router.push('/factor-trees')">因子树</el-button>
        </div>
      </el-form>
    </el-card>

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
        <div class="table-header">
          <div>
            <strong>因子列表</strong>
            <span>来自后端因子库与数据库</span>
          </div>
          <el-button link type="primary" @click="router.push('/factor-import-logs')">查看导入日志</el-button>
        </div>
      </template>
      <el-table-column label="因子编码" prop="factorCode" min-width="150" show-overflow-tooltip />
      <el-table-column label="因子名称" min-width="170" show-overflow-tooltip>
        <template #default="{ row }">
          <el-button link type="primary" @click="router.push(`/factors/${row.factorId}`)">
            {{ cleanText(row.factorName) || '-' }}
          </el-button>
        </template>
      </el-table-column>
      <el-table-column label="类型" width="110">
        <template #default="{ row }">{{ factorTypeText(row.factorType) }}</template>
      </el-table-column>
      <el-table-column label="分类" width="150">
        <template #default="{ row }">{{ factorCategoryText(row.factorCategory) }}</template>
      </el-table-column>
      <el-table-column label="采集方式" prop="dataSource" min-width="140" show-overflow-tooltip />
      <el-table-column label="单位" width="90" prop="valueUnit" />
      <el-table-column label="频率" width="90">
        <template #default="{ row }">{{ calculationFrequencyText(row.calculationFrequency) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 'ACTIVE' ? 'success' : 'info'" effect="light">{{ factorStatusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="最近更新" width="150">
        <template #default="{ row }">{{ formatDateTimeMinute(row.updatedAt || row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="160" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="router.push(`/factors/${row.factorId}`)">详情</el-button>
          <el-button link type="primary" @click="router.push('/factor-trees')">分类位置</el-button>
        </template>
      </el-table-column>
    </DataTable>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { RefreshRight, Search, Share, Upload } from '@element-plus/icons-vue'
import DataTable from '@/components/table/DataTable.vue'
import { getFactorDataSources, getFactors } from '@/api/factor'
import {
  calculationFrequencyText,
  cleanText,
  factorCategoryText,
  factorStatusText,
  factorTypeText,
  formatDateTimeMinute,
} from '@/utils/format'
import type { Factor, FactorDataSource } from '@/types/operation'

const router = useRouter()
const loading = ref(false)
const factors = ref<Factor[]>([])
const allFactors = ref<Factor[]>([])
const dataSources = ref<FactorDataSource[]>([])
const total = ref(0)

const filters = reactive({
  keyword: '',
  factorType: '',
  category: '',
  dataSource: '',
  status: '',
  pageNo: 1,
  pageSize: 10,
})

const categoryOptions = [
  { label: '收益类', value: 'RETURN' },
  { label: '风险类', value: 'RISK' },
  { label: '风险调整收益类', value: 'RISK_ADJUSTED' },
  { label: '规模与流动性类', value: 'SCALE' },
  { label: '风格类', value: 'STYLE' },
  { label: '持仓与集中度类', value: 'HOLDING' },
  { label: '稳定性类', value: 'STABILITY' },
]

const metricCards = computed(() => {
  const records = allFactors.value
  const activeCount = records.filter((item) => item.status === 'ACTIVE').length
  const categoryCount = new Set(records.map((item) => item.factorCategory).filter(Boolean)).size
  const monthPrefix = new Date().toISOString().slice(0, 7)
  const monthUpdated = records.filter((item) => String(item.updatedAt || item.createdAt || '').startsWith(monthPrefix)).length
  return [
    { title: '因子总数', value: total.value || records.length, subtitle: '基础与衍生因子' },
    { title: '启用因子数', value: activeCount, subtitle: '可用于分析筛选' },
    { title: '因子分类数', value: categoryCount, subtitle: '按业务分类统计' },
    { title: '本月更新数', value: monthUpdated, subtitle: '按更新时间统计' },
  ]
})

function resetFilters() {
  filters.keyword = ''
  filters.factorType = ''
  filters.category = ''
  filters.dataSource = ''
  filters.status = ''
  filters.pageNo = 1
  loadFactors()
}

async function loadFactors() {
  loading.value = true
  try {
    const res = await getFactors({
      keyword: filters.keyword || undefined,
      factorType: filters.factorType || undefined,
      category: filters.category || undefined,
      dataSource: filters.dataSource || undefined,
      status: filters.status || undefined,
      pageNo: filters.pageNo,
      pageSize: filters.pageSize,
    })
    factors.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

async function loadSummary() {
  const [factorRes, sourceRes] = await Promise.all([
    getFactors({ pageNo: 1, pageSize: 200 }).catch(() => null),
    getFactorDataSources({ status: 'ACTIVE', pageNo: 1, pageSize: 50 }).catch(() => null),
  ])
  allFactors.value = factorRes?.data?.records || []
  dataSources.value = sourceRes?.data?.records || []
}

onMounted(async () => {
  await Promise.all([loadFactors(), loadSummary()])
})
</script>

<style scoped>
.factor-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.metric-row {
  row-gap: 16px;
}

.metric-card {
  border: 1px solid #e5edf6;
  border-radius: 8px;
}

.metric-card :deep(.el-card__body) {
  display: grid;
  gap: 8px;
}

.metric-card span,
.metric-card small {
  color: #64748b;
}

.metric-card strong {
  color: #10243e;
  font-size: 28px;
  line-height: 1;
}

.tool-card {
  border: 1px solid #e5edf6;
  border-radius: 8px;
}

.filter-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(160px, 1fr));
  gap: 12px;
}

.actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
}

.table-header {
  width: 100%;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
}

.table-header strong,
.table-header span {
  display: block;
}

.table-header span {
  margin-top: 4px;
  color: #64748b;
  font-size: 13px;
}

@media (max-width: 1280px) {
  .filter-grid {
    grid-template-columns: repeat(2, minmax(160px, 1fr));
  }
}

@media (max-width: 720px) {
  .filter-grid {
    grid-template-columns: 1fr;
  }

  .actions {
    justify-content: flex-start;
    flex-wrap: wrap;
  }
}
</style>
