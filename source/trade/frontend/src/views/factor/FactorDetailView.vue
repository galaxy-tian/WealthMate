<template>
  <div class="factor-detail" v-loading="loading">
    <el-card class="summary-card" shadow="never">
      <div class="summary-head">
        <div>
          <div class="page-back-heading">
            <PageBack @click="router.push('/factors')" />
            <h2>{{ cleanText(factor?.factorName) || '因子详情' }}</h2>
          </div>
          <p>{{ factorCategoryText(factor?.factorCategory) }}</p>
        </div>
        <el-tag :type="factor?.status === 'ACTIVE' ? 'success' : 'info'" effect="light">{{ factorStatusText(factor?.status) }}</el-tag>
      </div>
      <el-descriptions :column="4" border>
        <el-descriptions-item label="因子类型">{{ factorTypeText(factor?.factorType) }}</el-descriptions-item>
        <el-descriptions-item label="所属分类">{{ factorCategoryText(factor?.factorCategory) }}</el-descriptions-item>
        <el-descriptions-item label="采集方式">{{ factor?.dataSource || '-' }}</el-descriptions-item>
        <el-descriptions-item label="单位">{{ factor?.valueUnit || '-' }}</el-descriptions-item>
        <el-descriptions-item label="更新频率">{{ calculationFrequencyText(factor?.calculationFrequency) }}</el-descriptions-item>
        <el-descriptions-item label="适用范围">{{ factor?.applicableScope || '-' }}</el-descriptions-item>
        <el-descriptions-item label="最近更新">{{ formatDateTimeMinute(factor?.updatedAt || factor?.createdAt) }}</el-descriptions-item>
        <el-descriptions-item label="最新值数量">{{ factor?.latestValueCount || 0 }}</el-descriptions-item>
      </el-descriptions>
      <div class="description-block">
        <strong>因子说明</strong>
        <p>{{ cleanText(factor?.description) || '暂无说明' }}</p>
      </div>
    </el-card>

    <div class="chart-grid">
      <ChartCard
        title="因子历史趋势"
        description="选取首个基金样本展示近12个月走势"
        source="/api/factors/{id}/chart"
        :option="trendOption"
        :empty="trendSeries.length === 0"
        height="300"
      />
      <ChartCard
        title="基金横向对比"
        description="最新截面基金因子值对比"
        source="/api/factors/{id}/values"
        :option="barOption"
        :empty="comparisonRows.length === 0"
        height="300"
      />
      <ChartCard
        title="因子值分布"
        description="按最新日期分桶统计"
        source="/api/factors/{id}/distribution"
        :option="distributionOption"
        :empty="distributionBuckets.length === 0"
        height="300"
      />
    </div>

    <DataTable :rows="values" :total="valueTotal" row-key="factorValueId" :page-no="valuePage.pageNo" :page-size="valuePage.pageSize" @update:page-no="changeValuePage" @update:page-size="changeValueSize">
      <template #header>
        <div class="table-header">
          <div>
            <strong>历史因子值</strong>
            <span>展示基金名称、编码、日期与来源批次</span>
          </div>
        </div>
      </template>
      <el-table-column label="基金名称" min-width="170" show-overflow-tooltip>
        <template #default="{ row }">{{ cleanText(row.targetName) || '-' }}</template>
      </el-table-column>
      <el-table-column label="基金编码" prop="targetCode" width="130" />
      <el-table-column label="日期" prop="valueDate" width="120" />
      <el-table-column label="因子值" width="140">
        <template #default="{ row }">{{ formatFactorValue(row.factorValue, factor?.valueUnit) }}</template>
      </el-table-column>
      <el-table-column label="来源批次" prop="sourceBatch" min-width="160" show-overflow-tooltip />
    </DataTable>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import ChartCard from '@/components/chart/ChartCard.vue'
import DataTable from '@/components/table/DataTable.vue'
import { getFactorChart, getFactorDetail, getFactorDistribution, getFactorValues } from '@/api/factor'
import { createPieOption } from '@/utils/chartOptions'
import {
  calculationFrequencyText,
  cleanText,
  factorCategoryText,
  factorStatusText,
  factorTypeText,
  formatDateTimeMinute,
  formatFactorValue,
  toNumber,
} from '@/utils/format'
import type { Factor, FactorDistributionBucket, FactorValue } from '@/types/operation'
import type { EChartsOption } from 'echarts'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const factor = ref<Factor | null>(null)
const values = ref<FactorValue[]>([])
const valueTotal = ref(0)
const trendSeries = ref<Array<{ date?: string; value?: number }>>([])
const distributionBuckets = ref<FactorDistributionBucket[]>([])
const valuePage = reactive({ pageNo: 1, pageSize: 10 })

const factorId = computed(() => Number(route.params.id))
const comparisonRows = computed(() => {
  const latestDate = values.value[0]?.valueDate
  return values.value.filter((item) => item.valueDate === latestDate).slice(0, 12)
})

const trendOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 46, right: 20, top: 28, bottom: 40 },
  xAxis: { type: 'category', data: trendSeries.value.map((item) => item.date || '') },
  yAxis: { type: 'value' },
  series: [{ type: 'line', smooth: true, symbolSize: 6, data: trendSeries.value.map((item) => toNumber(item.value)) }],
}))

const barOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 46, right: 20, top: 28, bottom: 58 },
  xAxis: { type: 'category', data: comparisonRows.value.map((item) => item.targetName || item.targetCode || ''), axisLabel: { rotate: 30 } },
  yAxis: { type: 'value' },
  series: [{ type: 'bar', data: comparisonRows.value.map((item) => toNumber(item.factorValue)), itemStyle: { color: '#5931b5' } }],
}))

const distributionOption = computed<EChartsOption>(() =>
  createPieOption(
    '样本数',
    distributionBuckets.value.map((item) => ({ name: item.name || item.label || item.range || '未分类', value: toNumber(item.count ?? item.value) })),
  ),
)

function changeValuePage(pageNo: number) {
  valuePage.pageNo = pageNo
  loadValues()
}

function changeValueSize(pageSize: number) {
  valuePage.pageSize = pageSize
  valuePage.pageNo = 1
  loadValues()
}

async function loadValues() {
  const res = await getFactorValues(factorId.value, {
    pageNo: valuePage.pageNo,
    pageSize: valuePage.pageSize,
  })
  values.value = res.data?.records || []
  valueTotal.value = res.data?.total || 0
}

async function loadCharts() {
  const sample = values.value[0]
  if (sample?.targetType && sample.targetId) {
    const chartRes = await getFactorChart(factorId.value, {
      targetType: sample.targetType,
      targetId: sample.targetId,
      days: 370,
    }).catch(() => null)
    trendSeries.value = chartRes?.data?.series || chartRes?.data?.points || chartRes?.data?.data || []
  }
  const distributionRes = await getFactorDistribution(factorId.value, {
    targetType: sample?.targetType || 'FUND',
    bucketCount: 8,
  }).catch(() => null)
  distributionBuckets.value = distributionRes?.data?.buckets || distributionRes?.data?.data || []
}

onMounted(async () => {
  loading.value = true
  try {
    const detailRes = await getFactorDetail(factorId.value)
    factor.value = detailRes.data
    await loadValues()
    await loadCharts()
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.factor-detail {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.summary-card,
.factor-detail :deep(.panel-card),
.factor-detail :deep(.chart-card) {
  border-radius: 8px;
  border: 1px solid #e5edf6;
}

.summary-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  margin-bottom: 16px;
}

.summary-head h2 {
  margin: 8px 0 4px;
  color: #10243e;
  font-size: 24px;
}

.summary-head p {
  margin: 0;
  color: #64748b;
}

.description-block {
  margin-top: 16px;
  padding: 16px;
  border: 1px solid #edf2f8;
  border-radius: 8px;
  background: #f8fbff;
}

.description-block p {
  margin: 8px 0 0;
  color: #475569;
}

.chart-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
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
  .chart-grid {
    grid-template-columns: 1fr;
  }
}
</style>
