<template>
  <div class="research-page">
    <el-card class="research-card" shadow="never">
      <template #header>
        <div class="research-card__header">
          <div>
            <strong>公司列表</strong>
            <span>查看基金公司规模、产品覆盖和旗下基金结构。</span>
          </div>
        </div>
      </template>
      <div class="filter-row">
        <el-input
          v-model="filters.keyword"
          clearable
          placeholder="搜索公司名称或简介"
          :prefix-icon="Search"
          @keyup.enter="handleSearch"
        />
        <el-button type="primary" @click="handleSearch">查询</el-button>
        <el-button @click="handleReset">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="companies" stripe>
        <el-table-column label="公司名称" min-width="220">
          <template #default="{ row }">
            <strong>{{ cleanText(row.companyName) || '-' }}</strong>
            <p class="muted">{{ cleanText(row.description) || '专注基金产品管理与投研服务。' }}</p>
          </template>
        </el-table-column>
        <el-table-column label="成立时间" width="130">
          <template #default="{ row }">{{ formatDate(row.establishDate) }}</template>
        </el-table-column>
        <el-table-column label="管理规模" width="140">
          <template #default="{ row }">{{ formatMoney(row.manageScale) }} 亿</template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="$router.push(`/fund-companies/${row.companyId}`)">查看详情</el-button>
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
          @current-change="loadCompanies"
          @size-change="loadCompanies"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { Refresh, Search } from '@element-plus/icons-vue'
import { getFundCompanies } from '@/api/fund'
import { cleanText, filterDisplayRecords, formatDate, formatMoney } from '@/utils/format'
import type { FundCompany } from '@/types/fund'

const loading = ref(false)
const total = ref(0)
const companies = ref<FundCompany[]>([])
const filters = reactive({
  keyword: '',
  pageNo: 1,
  pageSize: 10,
})

async function loadCompanies() {
  loading.value = true
  try {
    const res = await getFundCompanies({
      keyword: filters.keyword || undefined,
      pageNo: filters.pageNo,
      pageSize: filters.pageSize,
    })
    companies.value = filterDisplayRecords(res.data?.records || [], ['companyCode', 'companyName', 'description'])
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  filters.pageNo = 1
  loadCompanies()
}

function handleReset() {
  filters.keyword = ''
  filters.pageNo = 1
  loadCompanies()
}

onMounted(loadCompanies)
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

@media (max-width: 760px) {
  .research-card__header,
  .filter-row {
    display: flex;
    flex-direction: column;
    align-items: stretch;
  }
}
</style>
