<template>
  <div class="research-page" v-loading="loading">
    <div class="breadcrumb-row page-back-heading">
      <PageBack @click="$router.push('/fund-managers')" />
      <strong>{{ managerName }}</strong>
    </div>

    <el-card class="hero-card" shadow="never">
      <div>
        <h1>{{ managerName }}</h1>
        <p>{{ cleanText(manager?.profile || manager?.introduction) || '长期从事基金投研与组合管理。' }}</p>
      </div>
      <div class="hero-metrics">
        <div><span>管理基金</span><strong>{{ manager?.managedFundCount || 0 }}</strong></div>
        <div><span>近 1 年收益</span><strong>{{ formatPercent(manager?.averageReturn1y) }}</strong></div>
        <div><span>最大回撤</span><strong>{{ formatPercent(manager?.averageMaxDrawdown) }}</strong></div>
        <div><span>夏普比率</span><strong>{{ manager?.averageSharpeRatio ?? '-' }}</strong></div>
      </div>
    </el-card>

    <el-row :gutter="16">
      <el-col :xl="12" :lg="12" :md="24" :sm="24" :xs="24">
        <ChartCard title="管理产品类型分布" :option="typeChartOption" :empty="currentFunds.length === 0" height="320" />
      </el-col>
      <el-col :xl="12" :lg="12" :md="24" :sm="24" :xs="24">
        <ChartCard title="管理产品风险分布" :option="riskChartOption" :empty="currentFunds.length === 0" height="320" />
      </el-col>
    </el-row>

    <el-card class="research-card" shadow="never">
      <template #header><strong>当前管理基金</strong></template>
      <el-table :data="currentFunds" stripe>
        <el-table-column label="基金名称" min-width="220">
          <template #default="{ row }">{{ cleanText(row.fundName) || '-' }}</template>
        </el-table-column>
        <el-table-column label="基金代码" prop="fundCode" width="120" />
        <el-table-column label="类型" width="120">
          <template #default="{ row }">{{ fundTypeText(row.fundType) || '-' }}</template>
        </el-table-column>
        <el-table-column label="风险等级" width="140">
          <template #default="{ row }"><ProductRiskBadge :value="row.riskLevel" /></template>
        </el-table-column>
        <el-table-column label="操作" width="120">
          <template #default="{ row }">
            <el-button link type="primary" @click="$router.push(`/funds/${row.fundId}`)">查看基金</el-button>
          </template>
        </el-table-column>
      </el-table>
      <EmptyState v-if="currentFunds.length === 0" description="暂无当前管理基金" />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import ChartCard from '@/components/chart/ChartCard.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import ProductRiskBadge from '@/components/product/ProductRiskBadge.vue'
import { getFundManagerDetail } from '@/api/fund'
import { createPieOption } from '@/utils/chartOptions'
import { cleanText, formatPercent, fundTypeText, riskText } from '@/utils/format'
import type { FundListItem, FundManager } from '@/types/fund'
import type { EChartsOption } from 'echarts'

const route = useRoute()
const loading = ref(false)
const manager = ref<FundManager | null>(null)
const managerId = computed(() => Number(route.params.id))
const managerName = computed(() => cleanText(manager.value?.managerName) || '基金经理详情')
const currentFunds = computed<FundListItem[]>(() => manager.value?.currentFunds || [])

const fundTypeGroups = computed(() => groupBy(currentFunds.value, (item) => fundTypeText(item.fundType) || '其他'))
const riskGroups = computed(() => groupBy(currentFunds.value, (item) => riskText(item.riskLevel)))

const typeChartOption = computed<EChartsOption>(() => createPieOption('基金数量', fundTypeGroups.value))

const riskChartOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 70, right: 24, top: 24, bottom: 36 },
  xAxis: { type: 'value' },
  yAxis: { type: 'category', data: riskGroups.value.map((item) => item.name) },
  series: [{ type: 'bar', data: riskGroups.value.map((item) => item.value), itemStyle: { color: '#5931b5', borderRadius: [0, 8, 8, 0] } }],
}))

function groupBy<T>(items: T[], getName: (item: T) => string) {
  const map = new Map<string, number>()
  for (const item of items) {
    const name = getName(item)
    map.set(name, (map.get(name) || 0) + 1)
  }
  return Array.from(map.entries()).map(([name, value]) => ({ name, value }))
}

async function loadDetail() {
  if (!managerId.value) return
  loading.value = true
  try {
    const res = await getFundManagerDetail(managerId.value)
    manager.value = res.data || null
  } finally {
    loading.value = false
  }
}

watch(() => route.params.id, loadDetail)
onMounted(loadDetail)
</script>

<style scoped>
.research-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.breadcrumb-row {
  display: flex;
  align-items: center;
  gap: 12px;
  color: #64748b;
}


.hero-card,
.research-card {
  border: 1px solid #e6edf6;
  border-radius: 8px;
}

.hero-card h1 {
  margin: 0;
  color: #211d32;
  font-size: 28px;
}

.hero-card p {
  margin: 8px 0 0;
  color: #64748b;
  line-height: 1.8;
}

.hero-metrics {
  display: grid;
  grid-template-columns: repeat(4, minmax(120px, 1fr));
  gap: 12px;
  margin-top: 20px;
}

.hero-metrics div {
  padding: 12px;
  border: 1px solid #edf2f7;
  border-radius: 8px;
  background: #f8fafc;
}

.hero-metrics span {
  display: block;
  color: #64748b;
  font-size: 13px;
}

.hero-metrics strong {
  display: block;
  margin-top: 8px;
  color: #211d32;
  font-size: 20px;
}
</style>
