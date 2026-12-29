<template>
  <div class="research-page" v-loading="loading">
    <div class="breadcrumb-row page-back-heading">
      <PageBack @click="$router.push('/research-baskets')" />
      <strong>{{ basketName }}</strong>
    </div>

    <el-card class="hero-card" shadow="never">
      <div>
        <h1>{{ basketName }}</h1>
        <p>{{ cleanText(basket?.description) || '用于投研暂存和基金筛选复盘。' }}</p>
      </div>
      <el-button :loading="converting" @click="convertPool">转为模拟组合</el-button>
      <el-button type="primary" :icon="Plus" @click="openAddDialog">加入基金</el-button>
    </el-card>

    <el-row :gutter="16">
      <el-col :xl="12" :lg="12" :md="24" :sm="24" :xs="24">
        <ChartCard title="组合基金类型" :option="typeChartOption" :empty="funds.length === 0" height="300" />
      </el-col>
      <el-col :xl="12" :lg="12" :md="24" :sm="24" :xs="24">
        <ChartCard title="组合风险分布" :option="riskChartOption" :empty="funds.length === 0" height="300" />
      </el-col>
    </el-row>

    <el-card class="research-card" shadow="never">
      <template #header><strong>组合基金</strong></template>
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
        <el-table-column label="操作" width="180">
          <template #default="{ row }">
            <el-space>
              <el-button link type="primary" @click="$router.push(`/funds/${row.fundId}`)">查看</el-button>
              <el-button link type="danger" @click="removeFund(row.fundId)">移除</el-button>
            </el-space>
          </template>
        </el-table-column>
      </el-table>
      <EmptyState v-if="funds.length === 0" description="暂无基金，请加入基金" />
    </el-card>

    <el-dialog v-model="dialogVisible" title="加入基金" width="680px">
      <el-select v-model="selectedFundIds" multiple filterable placeholder="选择基金" style="width: 100%">
        <el-option v-for="fund in availableFunds" :key="fund.fundId" :label="fundLabel(fund)" :value="fund.fundId" />
      </el-select>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="addFunds">加入</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import http from '@/api/http'
import { ElMessageBox, ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import ChartCard from '@/components/chart/ChartCard.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import ProductRiskBadge from '@/components/product/ProductRiskBadge.vue'
import { addFundsToResearchBasket, getFunds, getResearchBasketDetail, removeFundFromResearchBasket } from '@/api/fund'
import { createPieOption } from '@/utils/chartOptions'
import { cleanText, filterDisplayRecords, fundTypeText, riskText } from '@/utils/format'
import type { FundListItem, ResearchBasket } from '@/types/fund'
import type { EChartsOption } from 'echarts'

const route = useRoute()
const loading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const basket = ref<ResearchBasket | null>(null)
const fundOptions = ref<FundListItem[]>([])
const selectedFundIds = ref<number[]>([])
const basketId = computed(() => Number(route.params.id))
const basketName = computed(() => cleanText(basket.value?.basketName) || '研究组合详情')
const funds = computed<FundListItem[]>(() => basket.value?.funds || [])
const availableFunds = computed(() => {
  const selected = new Set(funds.value.map((fund) => fund.fundId))
  return fundOptions.value.filter((fund) => !selected.has(fund.fundId))
})

const fundTypeGroups = computed(() => groupBy(funds.value, (item) => fundTypeText(item.fundType) || '其他'))
const riskGroups = computed(() => groupBy(funds.value, (item) => riskText(item.riskLevel)))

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

function fundLabel(fund: FundListItem) {
  return `${cleanText(fund.fundName) || fund.fundCode} · ${fundTypeText(fund.fundType)} · ${fund.fundCode}`
}

async function loadDetail() {
  if (!basketId.value) return
  loading.value = true
  try {
    const res = await getResearchBasketDetail(basketId.value)
    basket.value = res.data || null
  } finally {
    loading.value = false
  }
}

async function loadFundOptions() {
  const res = await getFunds({ pageNo: 1, pageSize: 80 })
  fundOptions.value = filterDisplayRecords(res.data?.records || [], ['fundCode', 'fundName', 'companyName'])
}

function openAddDialog() {
  selectedFundIds.value = availableFunds.value.slice(0, 2).map((fund) => fund.fundId)
  dialogVisible.value = true
}

async function addFunds() {
  if (selectedFundIds.value.length === 0) {
    ElMessage.warning('请选择基金')
    return
  }
  saving.value = true
  try {
    const res = await addFundsToResearchBasket(basketId.value, selectedFundIds.value)
    basket.value = res.data || basket.value
    ElMessage.success('基金已加入')
    dialogVisible.value = false
  } finally {
    saving.value = false
  }
}

const converting = ref(false)
async function convertPool() {
  if (converting.value) return
  if (funds.value.length < 2) return ElMessage.warning('请至少选择两只基金')
  if (!await ElMessageBox.confirm('将当前研究池另存为等权模拟组合。请在“我的研究”核对权重并正式发布。', '转为模拟组合').catch(() => false)) return
  converting.value = true
  try {
    await http.post('/api/me/simulations/from-pool/' + basketId.value)
    ElMessage.success('已保存到我的研究 · 模拟组合')
  } finally { converting.value = false }
}
async function removeFund(fundId: number) {
  const res = await removeFundFromResearchBasket(basketId.value, fundId)
  basket.value = res.data || basket.value
  ElMessage.success('基金已移除')
}

watch(() => route.params.id, loadDetail)
onMounted(() => {
  loadDetail()
  loadFundOptions()
})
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
  align-items: center;
  gap: 16px;
}

.hero-card h1 {
  margin: 0;
  color: #211d32;
  font-size: 28px;
}

.hero-card p {
  margin: 8px 0 0;
  color: #64748b;
}
</style>
