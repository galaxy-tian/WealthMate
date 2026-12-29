<template>
  <div class="result-page">
    <PageBack @click="$router.push(`/derived-factors/${$route.params.id}`)" />
    <DataTable :rows="rows" :total="total" row-key="resultId" :page-no="query.pageNo" :page-size="query.pageSize" @update:page-no="changePage" @update:page-size="changeSize">
      <template #header>
        <div class="head-row">
          <div>
            <strong>结果排名</strong>
            <span>{{ detail?.factorName }}</span>
          </div>
          <el-input v-model="query.keyword" clearable placeholder="基金名称或代码" style="width: 220px" @change="query.pageNo=1; loadData()" />
        </div>
      </template>
      <el-table-column label="排名" prop="ranking" width="90" />
      <el-table-column label="基金代码" prop="fundCode" width="120" />
      <el-table-column label="基金名称" prop="fundName" min-width="180" />
      <el-table-column label="类型" width="100"><template #default="{ row }">{{ fundTypeText(row.fundType) }}</template></el-table-column>
      <el-table-column label="风险等级" width="110"><template #default="{ row }">{{ riskText(row.riskLevel) }}</template></el-table-column>
      <el-table-column label="综合得分" width="120"><template #default="{ row }">{{ formatScore(row.normalizedScore) }}</template></el-table-column>
      <el-table-column label="百分位" width="120"><template #default="{ row }">{{ formatScore(row.percentileRank) }}</template></el-table-column>
      <el-table-column label="主要贡献" prop="primaryContribution" min-width="150" />
    </DataTable>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import DataTable from '@/components/table/DataTable.vue'
import { getDerivedFactorDetail, getDerivedFactorResults } from '@/api/factor'
import { formatDecimal, fundTypeText, riskText } from '@/utils/format'
import type { DerivedFactor, DerivedFactorResult } from '@/types/operation'

const route = useRoute()
const id = Number(route.params.id)
const detail = ref<DerivedFactor | null>(null)
const rows = ref<DerivedFactorResult[]>([])
const total = ref(0)
const query = reactive({ keyword: '', pageNo: 1, pageSize: 10 })

function formatScore(value?: number) {
  return value === undefined || value === null ? '-' : formatDecimal(value)
}
async function loadData() {
  const res = await getDerivedFactorResults(id, query)
  rows.value = res.data?.records || []
  total.value = res.data?.total || 0
}
function changePage(pageNo: number) { query.pageNo = pageNo; loadData() }
function changeSize(pageSize: number) { query.pageSize = pageSize; query.pageNo = 1; loadData() }
onMounted(async () => {
  detail.value = (await getDerivedFactorDetail(id)).data
  await loadData()
})
</script>

<style scoped>
.result-page :deep(.panel-card) {
  border: 1px solid #e5edf6;
  border-radius: 8px;
}
.head-row {
  width: 100%;
  display: flex;
  justify-content: space-between;
  gap: 16px;
}
.head-row strong,
.head-row span {
  display: block;
}
.head-row span {
  margin-top: 4px;
  color: #64748b;
}
</style>
