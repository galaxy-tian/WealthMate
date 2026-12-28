<template>
  <div class="research-page" v-loading="loading">
    <div class="breadcrumb-row page-back-heading">
      <PageBack @click="$router.push('/fund-companies')" />
      <strong>{{ companyName }}</strong>
    </div>

    <el-card class="hero-card" shadow="never">
      <div>
        <h1>{{ companyName }}</h1>
        <p>{{ cleanText(company?.description) || '长期服务公募基金管理与多资产配置业务。' }}</p>
      </div>
      <div class="hero-metrics">
        <div><span>旗下基金</span><strong>{{ detail?.fundCount || 0 }}</strong></div>
        <div><span>管理规模</span><strong>{{ formatMoney(company?.manageScale) }} 亿</strong></div>
        <div><span>成立时间</span><strong>{{ formatDate(company?.establishDate) }}</strong></div>
      </div>
    </el-card>

    <el-row :gutter="16">
      <el-col :xl="12" :lg="12" :md="24" :sm="24" :xs="24">
        <ChartCard title="基金类型分布" :option="typeChartOption" :empty="typeDistribution.length === 0" height="320" />
      </el-col>
      <el-col :xl="12" :lg="12" :md="24" :sm="24" :xs="24">
        <ChartCard title="风险等级分布" :option="riskChartOption" :empty="riskDistribution.length === 0" height="320" />
      </el-col>
    </el-row>

    <el-card class="research-card" shadow="never">
      <template #header><strong>旗下代表基金</strong></template>
      <el-table :data="funds" stripe>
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
      <EmptyState v-if="funds.length === 0" description="暂无旗下基金数据" />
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
import { getFundCompanyDetail } from '@/api/fund'
import { createPieOption } from '@/utils/chartOptions'
import { cleanText, formatDate, formatMoney, fundTypeText, riskText, toNumber } from '@/utils/format'
import type { FundCompanyDetail, FundListItem } from '@/types/fund'
import type { EChartsOption } from 'echarts'

const route = useRoute()
const loading = ref(false)
const detail = ref<FundCompanyDetail | null>(null)
const companyId = computed(() => Number(route.params.id))
const company = computed(() => detail.value?.company || null)
const companyName = computed(() => cleanText(company.value?.companyName) || '基金公司详情')
const funds = computed<FundListItem[]>(() => detail.value?.funds || [])
const typeDistribution = computed(() => detail.value?.fundTypeDistribution || [])
const riskDistribution = computed(() => detail.value?.riskLevelDistribution || [])

const typeChartOption = computed<EChartsOption>(() =>
  createPieOption(
    '基金数量',
    typeDistribution.value.map((item) => ({ name: fundTypeText(item.name || item.code) || '未分类', value: toNumber(item.value) })),
  ),
)

const riskChartOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 70, right: 24, top: 24, bottom: 36 },
  xAxis: { type: 'value' },
  yAxis: { type: 'category', data: riskDistribution.value.map((item) => riskText(item.name || item.code)) },
  series: [{ type: 'bar', data: riskDistribution.value.map((item) => toNumber(item.value)), itemStyle: { color: '#5931b5', borderRadius: [0, 8, 8, 0] } }],
}))

async function loadDetail() {
  if (!companyId.value) return
  loading.value = true
  try {
    const res = await getFundCompanyDetail(companyId.value)
    detail.value = res.data || null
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

.hero-card :deep(.el-card__body) {
  display: flex;
  justify-content: space-between;
  gap: 20px;
  align-items: center;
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
  grid-template-columns: repeat(3, minmax(120px, 1fr));
  gap: 12px;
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
