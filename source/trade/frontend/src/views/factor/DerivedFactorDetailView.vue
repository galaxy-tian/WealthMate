<template>
  <div class="derived-detail" v-loading="loading">
    <el-card class="panel" shadow="never">
      <div class="head">
        <div>
          <div class="page-back-heading">
            <PageBack @click="router.push('/derived-factors')" />
            <h2>{{ cleanText(detail?.factorName) }}</h2>
          </div>
          <p>衍生因子 · V{{ detail?.version || 1 }}</p>
        </div>
        <a href="/quant/workspace/researcher/factor-overview?manage=log">计算记录与重算</a>
      </div>
      <el-descriptions :column="4" border>
        <el-descriptions-item label="分类">{{ factorCategoryText(detail?.factorCategory) }}</el-descriptions-item>
        <el-descriptions-item label="标准化">同日百分位（高值优先）</el-descriptions-item>
        <el-descriptions-item label="缺失值">仅完整样本</el-descriptions-item>
        <el-descriptions-item label="样本日期">{{ detail?.scoreDate || "未计算" }}</el-descriptions-item>
        <el-descriptions-item label="计算频率">{{ calculationFrequencyText(detail?.calculationFrequency) }}</el-descriptions-item>
        <el-descriptions-item label="最近计算">{{ formatDateTimeMinute(detail?.latestCalculatedAt) }}</el-descriptions-item>
        <el-descriptions-item label="平均分">{{ formatScore(detail?.averageScore) }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ factorStatusText(detail?.status) }}</el-descriptions-item>
      </el-descriptions>
      <p class="desc">{{ cleanText(detail?.factorDesc) }}</p>
    </el-card>

    <el-row :gutter="16">
      <el-col :span="12"><ChartCard title="组成因子权重" source="/api/derived-factors/{id}" :option="weightOption" :empty="!detail?.items?.length" :height="300" /></el-col>
      <el-col :span="12"><ChartCard title="基金评分Top20" source="/api/derived-factors/{id}/results" :option="topOption" :empty="results.length === 0" :height="300" /></el-col>
      <el-col :span="12"><ChartCard title="评分分布" source="/api/derived-factors/{id}/results" :option="distributionOption" :empty="results.length === 0" :height="300" /></el-col>
      <el-col :span="12"><ChartCard title="历次计算有效基金数" source="/api/derived-factors/{id}/calculations" :option="historyOption" :empty="!detail?.calculations?.length" :height="300" /></el-col>
    </el-row>

    <DataTable :rows="results" :total="resultTotal" :page-no="pageNo" :page-size="pageSize" row-key="resultId" @update:page-no="loadResults" @update:page-size="changeSize">
      <template #header>
        <div class="table-title">
          <strong>基金排名</strong>
          <el-button link type="primary" @click="router.push(`/derived-factors/${factorId}/results`)">查看全部</el-button>
        </div>
      </template>
      <el-table-column label="排名" prop="ranking" width="90" />
      <el-table-column label="基金名称" prop="fundName" min-width="180" />
      <el-table-column label="综合得分" width="120"><template #default="{ row }">{{ formatScore(row.normalizedScore) }}</template></el-table-column>
      <el-table-column label="原始值" width="140"><template #default="{ row }">{{ row.rawScore ?? "—" }}</template></el-table-column>
      <el-table-column label="主要贡献" prop="primaryContribution" min-width="150" />
    </DataTable>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import ChartCard from '@/components/chart/ChartCard.vue'
import DataTable from '@/components/table/DataTable.vue'
import { getDerivedFactorDetail, getDerivedFactorResults } from '@/api/factor'
import { createPieOption } from '@/utils/chartOptions'
import { formatDecimal, calculationFrequencyText, cleanText, factorCategoryText, factorStatusText, formatDateTimeMinute, toNumber } from '@/utils/format'
import type { DerivedFactor, DerivedFactorResult } from '@/types/operation'
import type { EChartsOption } from 'echarts'

const route = useRoute()
const router = useRouter()
const factorId = computed(() => Number(route.params.id))
const loading = ref(false)
const detail = ref<(DerivedFactor & {scoreDate?:string, topFunds?:DerivedFactorResult[], scoreDistribution?:number[]}) | null>(null)
const results = ref<DerivedFactorResult[]>([])
const resultTotal = ref(0)
const pageNo=ref(1), pageSize=ref(20)

const weightOption = computed<EChartsOption>(() =>
  createPieOption(
    '权重',
    (detail.value?.items || []).map((item) => ({ name: cleanText(item.factorName) || '未命名因子', value: item.weight || 0 })),
  ),
)
const topOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 120, right: 18, top: 24, bottom: 24 },
  xAxis: { type: 'value', max: 100 },
  yAxis: { type: 'category', data: (detail.value?.topFunds || []).map((item) => item.fundName).reverse() },
  series: [{ type: 'bar', data: (detail.value?.topFunds || []).map((item) => toNumber(item.normalizedScore)).reverse(), itemStyle: { color: '#547eac' } }],
}))
const distributionOption = computed<EChartsOption>(() => {
  const buckets = detail.value?.scoreDistribution || []
  return { tooltip: { trigger: 'axis' }, xAxis: { type: 'category', data: ['0-20', '20-40', '40-60', '60-80', '80-100'] }, yAxis: { type: 'value' }, series: [{ type: 'bar', data: buckets, itemStyle: { color: '#10b981' } }] }
})
const historyOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 42, right: 18, top: 24, bottom: 34 },
  xAxis: { type: 'category', data: (detail.value?.calculations || []).map((item) => item.calculationDate).reverse() },
  yAxis: { type: 'value' },
  series: [{ type: 'line', smooth: true, data: (detail.value?.calculations || []).map((item) => item.successCount || 0).reverse() }],
}))

function formatScore(value?: number) {
  return value === undefined || value === null ? '-' : formatDecimal(value)
}

async function loadDetail() {
  detail.value = (await getDerivedFactorDetail(factorId.value)).data
}

async function loadResults(page=1) {
  pageNo.value=page
  const result=await getDerivedFactorResults(factorId.value,{pageNo: page, pageSize:pageSize.value,calculationDate:detail.value?.scoreDate})
  results.value=result.data?.records || []
  resultTotal.value=Number(result.data?.total || 0)
}
function changeSize(value:number) {
  pageSize.value=value
  return loadResults(1)
}

onMounted(async () => {
  loading.value = true
  try {
    await loadDetail()
    await loadResults()
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.derived-detail {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.panel,
.derived-detail :deep(.panel-card),
.derived-detail :deep(.chart-card) {
  border: 1px solid #e5edf6;
  border-radius: 0;
}
.head,
.table-title {
  display: flex;
  justify-content: space-between;
  gap: 16px;
}
.head h2 {
  margin: 8px 0 4px;
}
.head p,
.desc {
  color: #64748b;
}
</style>
