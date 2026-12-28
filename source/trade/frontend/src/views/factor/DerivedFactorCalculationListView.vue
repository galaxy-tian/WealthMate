<template>
  <div class="factor-calculations">
    <DataTable :rows="rows" :total="total" row-key="derivedFactorId" :page-no="query.pageNo" :page-size="query.pageSize" @update:page-no="changePage" @update:page-size="changeSize">
      <template #header>
        <div class="table-title">
          <strong>计算记录</strong>
          <span>按衍生因子汇总最新计算状态</span>
        </div>
      </template>
      <el-table-column label="因子编码" prop="factorCode" width="120" />
      <el-table-column label="因子名称" min-width="180">
        <template #default="{ row }">
          <el-button link type="primary" @click="router.push(`/derived-factors/${row.derivedFactorId}`)">{{ cleanText(row.factorName) }}</el-button>
        </template>
      </el-table-column>
      <el-table-column label="组成因子" width="110">
        <template #default="{ row }">{{ row.itemCount || 0 }} 项</template>
      </el-table-column>
      <el-table-column label="最新状态" width="120">
        <template #default="{ row }"><el-tag effect="light">{{ factorStatusText(row.latestCalculationStatus || row.status) }}</el-tag></template>
      </el-table-column>
      <el-table-column label="最近计算" width="160">
        <template #default="{ row }">{{ formatDateTimeMinute(row.latestCalculatedAt) }}</template>
      </el-table-column>
      <el-table-column label="平均得分" width="110">
        <template #default="{ row }">{{ formatScore(row.averageScore) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="160" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="router.push(`/derived-factors/${row.derivedFactorId}/results`)">结果排名</el-button>
        </template>
      </el-table-column>
    </DataTable>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import DataTable from '@/components/table/DataTable.vue'
import { getDerivedFactors } from '@/api/factor'
import { formatDecimal, cleanText, factorStatusText, formatDateTimeMinute } from '@/utils/format'
import type { DerivedFactor } from '@/types/operation'

const router = useRouter()
const rows = ref<DerivedFactor[]>([])
const total = ref(0)
const query = reactive({ pageNo: 1, pageSize: 10 })

function formatScore(value?: number) {
  return value === undefined || value === null ? '-' : formatDecimal(value)
}

async function loadData() {
  const res = await getDerivedFactors(query)
  rows.value = res.data?.records || []
  total.value = res.data?.total || 0
}

function changePage(pageNo: number) {
  query.pageNo = pageNo
  loadData()
}

function changeSize(pageSize: number) {
  query.pageSize = pageSize
  query.pageNo = 1
  loadData()
}

onMounted(loadData)
</script>

<style scoped>
.factor-calculations {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.factor-calculations :deep(.panel-card) {
  border: 1px solid #e5edf6;
  border-radius: 8px;
}

.table-title strong,
.table-title span {
  display: block;
}

.table-title span {
  margin-top: 4px;
  color: #64748b;
  font-size: 13px;
}
</style>
