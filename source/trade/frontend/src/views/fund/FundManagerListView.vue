<template>
  <div class="research-page">
    <el-card class="research-card" shadow="never">
      <template #header>
        <div class="research-card__header">
          <div>
            <strong>经理列表</strong>
            <span>查看基金经理履历、管理产品与业绩风险表现。</span>
          </div>
        </div>
      </template>
      <div class="filter-row">
        <el-input v-model="filters.keyword" clearable placeholder="搜索姓名、学历或简介" :prefix-icon="Search" @keyup.enter="handleSearch" />
        <el-button type="primary" @click="handleSearch">查询</el-button>
        <el-button @click="handleReset">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="managers" stripe>
        <el-table-column label="姓名" width="120">
          <template #default="{ row }"><strong>{{ cleanText(row.managerName) || '-' }}</strong></template>
        </el-table-column>
        <el-table-column label="履历简介" min-width="260">
          <template #default="{ row }">{{ cleanText(row.profile || row.introduction) || '长期从事基金投研与组合管理。' }}</template>
        </el-table-column>
        <el-table-column label="管理基金数" width="120">
          <template #default="{ row }">{{ row.managedFundCount ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="近 1 年收益" width="130">
          <template #default="{ row }">{{ formatPercent(row.averageReturn1y) }}</template>
        </el-table-column>
        <el-table-column label="最大回撤" width="120">
          <template #default="{ row }">{{ formatPercent(row.averageMaxDrawdown) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="$router.push(`/fund-managers/${row.managerId}`)">查看详情</el-button>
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
          @current-change="loadManagers"
          @size-change="loadManagers"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { Refresh, Search } from '@element-plus/icons-vue'
import { getFundManagerDetail, getFundManagers } from '@/api/fund'
import { cleanText, filterDisplayRecords, formatPercent } from '@/utils/format'
import type { FundManager } from '@/types/fund'

const loading = ref(false)
const total = ref(0)
const managers = ref<FundManager[]>([])
const filters = reactive({
  keyword: '',
  pageNo: 1,
  pageSize: 10,
})

async function loadManagers() {
  loading.value = true
  try {
    const res = await getFundManagers({
      keyword: filters.keyword || undefined,
      pageNo: filters.pageNo,
      pageSize: filters.pageSize,
    })
    total.value = res.data?.total || 0
    const list = filterDisplayRecords(res.data?.records || [], ['managerCode', 'managerName', 'profile'])
    managers.value = await Promise.all(
      list.map(async (item) => {
        try {
          const detailRes = await getFundManagerDetail(item.managerId)
          return { ...item, ...detailRes.data }
        } catch {
          return item
        }
      }),
    )
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  filters.pageNo = 1
  loadManagers()
}

function handleReset() {
  filters.keyword = ''
  filters.pageNo = 1
  loadManagers()
}

onMounted(loadManagers)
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

.research-card__header span {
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
