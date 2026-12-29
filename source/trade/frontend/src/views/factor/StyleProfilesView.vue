<template>
  <div class="style-profiles">
    <el-card class="filter-card" shadow="never">
      <el-form :inline="true" :model="query">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" clearable placeholder="基金名称或编码" />
        </el-form-item>
        <el-form-item label="主风格">
          <el-select v-model="query.primaryStyle" clearable placeholder="全部" style="width: 140px">
            <el-option v-for="item in styleOptions" :key="item" :label="item" :value="item" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="query.pageNo=1; loadData()">查询</el-button>
          <a href="/quant/workspace/researcher/factor-overview?manage=log">计算记录与重算</a>
        </el-form-item>
      </el-form>
    </el-card>

    <el-row :gutter="16">
      <el-col :xl="8" :lg="8" :md="24" :sm="24" :xs="24">
        <ChartCard title="风格雷达（可用三维）" source="/api/style-profiles" :option="radarOption" :empty="!selectedProfile" :height="320" />
      </el-col>
      <el-col :xl="8" :lg="8" :md="24" :sm="24" :xs="24">
        <ChartCard title="风格得分" source="/api/style-profiles" :option="scoreOption" :empty="!selectedProfile" :height="320" />
      </el-col>
      <el-col :xl="8" :lg="8" :md="24" :sm="24" :xs="24">
        <ChartCard title="风格分布" source="/api/style-profiles" :option="distributionOption" :empty="rows.length === 0" :height="320" />
      </el-col>
    </el-row>

    <DataTable
      :rows="rows"
      :total="total"
      row-key="profileId"
      :page-no="query.pageNo"
      :page-size="query.pageSize"
      @update:page-no="changePage"
      @update:page-size="changeSize"
      @row-click="selectRow"
    >
      <template #header>
        <div class="table-title">
          <strong>基金风格画像</strong>
          <span>{{ allRows[0]?.profileDate || "未计算" }} · 当日有完整画像的基金 {{ total }} 只</span>
        </div>
      </template>
      <el-table-column label="基金编码" prop="fundCode" width="110" />
      <el-table-column label="基金名称" min-width="180">
        <template #default="{ row }">
          <el-button link type="primary" @click.stop="router.push(`/funds/${row.fundId}`)">{{ cleanText(row.fundName) }}</el-button>
        </template>
      </el-table-column>
      <el-table-column label="主风格" width="110">
        <template #default="{ row }"><el-tag>{{ styleNameText(row.primaryStyle) }}</el-tag></template>
      </el-table-column>
      <el-table-column label="次风格" width="110">
        <template #default="{ row }">{{ styleNameText(row.secondaryStyle) }}</template>
      </el-table-column>
      <el-table-column label="动量" width="90"><template #default="{ row }">{{ formatScore(row.growthScore) }}</template></el-table-column>
      <el-table-column label="均衡" width="90"><template #default="{ row }">{{ formatScore(row.balancedScore) }}</template></el-table-column>
      <el-table-column label="稳健" width="90"><template #default="{ row }">{{ formatScore(row.defensiveScore) }}</template></el-table-column>
      <el-table-column label="画像日期" width="120" prop="profileDate" />
    </DataTable>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import ChartCard from '@/components/chart/ChartCard.vue'
import DataTable from '@/components/table/DataTable.vue'
import { getStyleProfiles } from '@/api/factor'
import { createPieOption } from '@/utils/chartOptions'
import { formatDecimal, cleanText, styleNameText, toNumber } from '@/utils/format'
import type { FundStyleProfile } from '@/types/operation'
import type { EChartsOption } from 'echarts'

const router = useRouter()
const rows = ref<FundStyleProfile[]>([])
const total = ref(0)
const selectedProfile = ref<FundStyleProfile | null>(null)
const query = reactive({ keyword: '', primaryStyle: '', pageNo: 1, pageSize: 10 })

const allRows=ref<FundStyleProfile[]>([])
const styleOptions=ref<string[]>([])
const styleLabels = ['动量', '均衡', '稳健']
const selectedScores = computed(() => [
  toNumber(selectedProfile.value?.growthScore),
  toNumber(selectedProfile.value?.balancedScore),
  toNumber(selectedProfile.value?.defensiveScore),
])

const radarOption = computed<EChartsOption>(() => ({
  tooltip: {},
  radar: {
    indicator: styleLabels.map((name) => ({ name, max: 100 })),
    radius: '68%',
  },
  series: [{ type: 'radar', data: [{ value: selectedScores.value, name: cleanText(selectedProfile.value?.fundName) || '基金画像' }], areaStyle: { opacity: 0.16 } }],
}))

const scoreOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 42, right: 20, top: 24, bottom: 34 },
  xAxis: { type: 'category', data: styleLabels },
  yAxis: { type: 'value', max: 100 },
  series: [{ type: 'bar', data: selectedScores.value, itemStyle: { color: '#547eac', borderRadius: 0 } }],
}))

const distributionOption = computed<EChartsOption>(() => {
  const counts = new Map<string, number>()
  allRows.value.forEach((item) => {
    const style = styleNameText(item.primaryStyle)
    counts.set(style, (counts.get(style) || 0) + 1)
  })
  const data = Array.from(counts.entries()).map(([name, value]) => ({ name, value }))
  return createPieOption('风格分布', data)
})

function formatScore(value?: number) {
  return value === undefined || value === null ? '-' : formatDecimal(value)
}

function selectRow(row: FundStyleProfile) {
  selectedProfile.value = row
}

function refreshPage() {
  const start=(query.pageNo-1)*query.pageSize
  rows.value=allRows.value.slice(start,start+query.pageSize)
  selectedProfile.value=rows.value[0]||null
}
async function loadData() {
  const list: FundStyleProfile[]=[]
  for(let i=1; ;i++) {
    const res=await getStyleProfiles({...query,pageNo:i,pageSize:200})
    const batch=res.data?.records||[]
    list.push(...batch)
    if(!batch.length || list.length>=Number(res.data?.total||0))break
  }
  if(!query.keyword&&!query.primaryStyle)
    styleOptions.value=[...new Set(list.map(item=>item.primaryStyle).filter((name):name is string=>!!name))]
  total.value=list.length
  allRows.value=list
  refreshPage()
}


function changePage(pageNo: number) {
  query.pageNo = pageNo
  refreshPage()
}

function changeSize(pageSize: number) {
  query.pageSize = pageSize
  query.pageNo = 1
  refreshPage()
}

onMounted(loadData)
</script>

<style scoped>
.style-profiles {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.filter-card,
.style-profiles :deep(.panel-card),
.style-profiles :deep(.chart-card) {
  border: 1px solid #e5edf6;
  border-radius: 0;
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
