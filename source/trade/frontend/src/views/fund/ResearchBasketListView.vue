<template>
  <div class="research-page">
    <el-card class="research-card" shadow="never">
      <template #header>
        <div class="research-card__header">
          <div>
            <strong>组合列表</strong>
            <span>把筛选出的基金暂存为投研组合，便于后续策略分析。</span>
          </div>
          <el-button type="primary" :icon="Plus" @click="openCreateDialog">新建研究组合</el-button>
        </div>
      </template>
      <div class="filter-row">
        <el-input v-model="filters.keyword" clearable placeholder="搜索组合名称" :prefix-icon="Search" @keyup.enter="handleSearch" />
        <el-button type="primary" @click="handleSearch">查询</el-button>
        <el-button @click="handleReset">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="baskets" stripe>
        <el-table-column label="组合名称" min-width="220">
          <template #default="{ row }">
            <strong>{{ cleanText(row.basketName) || '-' }}</strong>
            <p class="muted">{{ cleanText(row.description) || '用于投研暂存和基金筛选复盘。' }}</p>
          </template>
        </el-table-column>
        <el-table-column label="基金数量" width="120">
          <template #default="{ row }">{{ row.fundCount || 0 }}</template>
        </el-table-column>
        <el-table-column label="创建时间" width="150">
          <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="$router.push(`/research-baskets/${row.basketId}`)">查看详情</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrap">
        <el-pagination
          v-model:current-page="filters.pageNo"
          v-model:page-size="filters.pageSize"
          background
          layout="total, sizes, prev, pager, next, jumper"
          :page-sizes="[10, 20, 50]"
          :total="total"
          @current-change="loadBaskets"
          @size-change="loadBaskets"
        />
      </div>
    </el-card>

    <el-dialog v-model="dialogVisible" title="新建研究组合" width="720px">
      <el-form label-width="92px">
        <el-form-item label="组合名称">
          <el-input v-model="createForm.basketName" placeholder="例如：低波动红利研究组合" />
        </el-form-item>
        <el-form-item label="组合说明">
          <el-input v-model="createForm.description" type="textarea" :rows="2" placeholder="填写研究目标或筛选逻辑" />
        </el-form-item>
        <el-form-item label="选择基金">
          <el-select v-model="createForm.fundIds" multiple filterable placeholder="选择加入组合的基金" style="width: 100%">
            <el-option v-for="fund in fundOptions" :key="fund.fundId" :label="fundLabel(fund)" :value="fund.fundId" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveBasket">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import { createResearchBasket, getFunds, getResearchBaskets } from '@/api/fund'
import { cleanText, filterDisplayRecords, formatDate, fundTypeText } from '@/utils/format'
import type { FundListItem, ResearchBasket } from '@/types/fund'

const loading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const total = ref(0)
const baskets = ref<ResearchBasket[]>([])
const fundOptions = ref<FundListItem[]>([])
const filters = reactive({
  keyword: '',
  pageNo: 1,
  pageSize: 10,
})
const createForm = reactive({
  basketName: '',
  description: '',
  fundIds: [] as number[],
})

async function loadBaskets() {
  loading.value = true
  try {
    const res = await getResearchBaskets({
      keyword: filters.keyword || undefined,
      pageNo: filters.pageNo,
      pageSize: filters.pageSize,
    })
    baskets.value = filterDisplayRecords(res.data?.records || [], ['basketName', 'description'])
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

async function loadFundOptions() {
  const res = await getFunds({ pageNo: 1, pageSize: 80 })
  fundOptions.value = filterDisplayRecords(res.data?.records || [], ['fundCode', 'fundName', 'companyName'])
}

function fundLabel(fund: FundListItem) {
  return `${cleanText(fund.fundName) || fund.fundCode} · ${fundTypeText(fund.fundType)} · ${fund.fundCode}`
}

function openCreateDialog() {
  createForm.basketName = '稳健收益研究组合'
  createForm.description = '用于跟踪低波动、回撤控制和稳定收益风格基金。'
  createForm.fundIds = fundOptions.value.slice(0, 3).map((fund) => fund.fundId)
  dialogVisible.value = true
}

async function saveBasket() {
  if (!createForm.basketName.trim()) {
    ElMessage.warning('请输入组合名称')
    return
  }
  if (createForm.fundIds.length === 0) {
    ElMessage.warning('请选择基金')
    return
  }
  saving.value = true
  try {
    await createResearchBasket({
      basketName: createForm.basketName.trim(),
      description: createForm.description.trim() || undefined,
      fundIds: createForm.fundIds,
    })
    ElMessage.success('研究组合已保存')
    dialogVisible.value = false
    await loadBaskets()
  } finally {
    saving.value = false
  }
}

function handleSearch() {
  filters.pageNo = 1
  loadBaskets()
}

function handleReset() {
  filters.keyword = ''
  filters.pageNo = 1
  loadBaskets()
}

onMounted(() => {
  loadBaskets()
  loadFundOptions()
})
</script>

<style scoped>
.research-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.research-card__header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
}

.research-card__header strong,
.research-card__header span {
  display: block;
}

.research-card__header strong {
  color: #211d32;
  font-size: 16px;
  font-weight: 800;
}

.research-card__header span,
.muted {
  margin-top: 8px;
  color: #64748b;
}

.research-card {
  border: 1px solid #e6edf6;
  border-radius: 8px;
}

.filter-row {
  display: grid;
  grid-template-columns: minmax(260px, 420px) auto auto 1fr;
  gap: 12px;
  align-items: center;
  margin-bottom: 16px;
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
