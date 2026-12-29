<template>
  <div class="derived-list">
    <el-card class="filter-card" shadow="never">
      <el-form :inline="true" :model="query">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" clearable placeholder="编码或名称" />
        </el-form-item>
        <el-form-item label="分类">
          <el-select v-model="query.category" clearable placeholder="全部" style="width: 160px">
            <el-option label="区间收益" value="cat-3" />
            <el-option label="风险收益" value="cat-4" />
            <el-option label="复合评分" value="cat-5" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="query.pageNo=1; loadData()">查询</el-button>
          <a href="/quant/workspace/researcher/derived-factor?new=1">新建</a>
        </el-form-item>
      </el-form>
    </el-card>

    <DataTable :rows="rows" :total="total" row-key="derivedFactorId" :page-no="query.pageNo" :page-size="query.pageSize" @update:page-no="changePage" @update:page-size="changeSize">
      <template #header>
        <div class="table-title">
          <strong>衍生因子列表</strong>
          <span>共 {{ total }} 个</span>
        </div>
      </template>
      <el-table-column label="编码" prop="factorCode" width="110" />
      <el-table-column label="名称" min-width="170">
        <template #default="{ row }">
          <el-button link type="primary" @click="router.push(`/derived-factors/${row.derivedFactorId}`)">{{ cleanText(row.factorName) }}</el-button>
        </template>
      </el-table-column>
      <el-table-column label="分类" width="130">
        <template #default="{ row }">{{ factorCategoryText(row.factorCategory) }}</template>
      </el-table-column>
      <el-table-column label="组成" width="90">
        <template #default="{ row }">{{ row.itemCount || 0 }} 项</template>
      </el-table-column>
      <el-table-column label="标准化" width="130">
        <template #default="{ row }">{{ normalizationMethodText(row.normalizationMethod) }}</template>
      </el-table-column>
      <el-table-column label="版本" width="80">
        <template #default="{ row }">V{{ row.version || 1 }}</template>
      </el-table-column>
      <el-table-column label="最近计算" width="150">
        <template #default="{ row }">{{ formatDateTimeMinute(row.latestCalculatedAt) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }"><el-tag effect="light">{{ factorStatusText(row.status) }}</el-tag></template>
      </el-table-column>
      <el-table-column label="操作" width="220" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="router.push(`/derived-factors/${row.derivedFactorId}`)">查看</el-button>
          <el-button link type="primary" @click="router.push(`/derived-factors/${row.derivedFactorId}/results`)">排名</el-button>
          <a href="/quant/workspace/researcher/factor-overview?manage=log">计算记录与重算</a>
        </template>
      </el-table-column>
    </DataTable>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import DataTable from '@/components/table/DataTable.vue'
import { calculateDerivedFactorV2, getDerivedFactors } from '@/api/factor'
import { cleanText, factorCategoryText, factorStatusText, formatDateTimeMinute, normalizationMethodText } from '@/utils/format'
import type { DerivedFactor } from '@/types/operation'

const router = useRouter()
const rows = ref<DerivedFactor[]>([])
const total = ref(0)
const query = reactive({ keyword: '', category: '', pageNo: 1, pageSize: 10 })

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
.derived-list {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.filter-card,
.derived-list :deep(.panel-card) {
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
