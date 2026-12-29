<template>
  <div class="style-factor-detail" v-loading="loading">
    <el-card class="panel" shadow="never">
      <div class="head">
        <div>
          <div class="page-back-heading">
            <PageBack @click="router.push('/style-factors')" />
            <h2>{{ styleNameText(detail?.styleName || detail?.styleCode) }}</h2>
          </div>
          <p>{{ styleNameText(detail?.styleName || detail?.styleCode) }}风格因子 · {{ factorStatusText(detail?.status) }}</p>
        </div>
        <a href="/quant/workspace/researcher/factor-overview?manage=log">计算记录与重算</a>
      </div>
      <el-descriptions :column="4" border>
        <el-descriptions-item label="组成因子">{{ detail?.factorCount || detail?.items?.length || 0 }}</el-descriptions-item>
        <el-descriptions-item label="覆盖基金">{{ detail?.fundCount || 0 }}</el-descriptions-item>
        <el-descriptions-item label="展示顺序">{{ detail?.displayOrder || '-' }}</el-descriptions-item>
        <el-descriptions-item label="更新时间">{{ formatDateTimeMinute(detail?.updatedAt) }}</el-descriptions-item>
      </el-descriptions>
      <p class="desc">{{ cleanText(detail?.styleDesc) }}</p>
    </el-card>

    <el-row :gutter="16">
      <el-col :xl="12" :lg="12" :md="24" :sm="24" :xs="24">
        <ChartCard title="组成权重" source="/api/style-factors/{id}" :option="weightOption" :empty="!detail?.items?.length" :height="300" />
      </el-col>
      <el-col :xl="12" :lg="12" :md="24" :sm="24" :xs="24">
        <ChartCard title="覆盖基金风格分布" source="/api/style-profiles" :option="distributionOption" :empty="profiles.length === 0" :height="300" />
      </el-col>
    </el-row>

    <DataTable :rows="detail?.items || []" :total="detail?.items?.length || 0" row-key="itemId" :pagination="false">
      <template #header><strong>风格组成明细</strong></template>
      <el-table-column label="来源类型" width="120">
        <template #default="{ row }">{{ sourceFactorTypeText(row.sourceType) }}</template>
      </el-table-column>
      <el-table-column label="因子名称" min-width="180">
        <template #default="{ row }">{{ factorName(row) }}</template>
      </el-table-column>
      <el-table-column label="方向" width="100">
        <template #default="{ row }">{{ factorDirectionText(row.direction) }}</template>
      </el-table-column>
      <el-table-column label="权重" width="120">
        <template #default="{ row }">{{ formatDecimal(row.weight || 0) }}%</template>
      </el-table-column>
    </DataTable>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import ChartCard from '@/components/chart/ChartCard.vue'
import DataTable from '@/components/table/DataTable.vue'
import { calculateStyleFactor, getStyleFactorDetail, getStyleProfiles } from '@/api/factor'
import { formatDecimal, businessEnumText, cleanText, factorDirectionText, factorStatusText, formatDateTimeMinute, sourceFactorTypeText, styleNameText, toNumber } from '@/utils/format'
import { createPieOption } from '@/utils/chartOptions'
import type { FundStyleProfile, StyleFactor } from '@/types/operation'
import type { EChartsOption } from 'echarts'

const route = useRoute()
const router = useRouter()
const styleId = computed(() => Number(route.params.id))
const loading = ref(false)
const detail = ref<StyleFactor | null>(null)
const profiles = ref<FundStyleProfile[]>([])

const weightOption = computed<EChartsOption>(() => ({
  ...createPieOption('组成权重', (detail.value?.items || []).map((item) => ({ name: factorName(item), value: item.weight || 0 }))),
}))

const distributionOption = computed<EChartsOption>(() => {
  const counts = new Map<string, number>()
  profiles.value.forEach((item) => {
    const key = styleNameText(item.primaryStyle) || '未分类'
    counts.set(key, (counts.get(key) || 0) + 1)
  })
  const entries = Array.from(counts.entries())
  return {
    tooltip: { trigger: 'axis' },
    grid: { left: 76, right: 24, top: 24, bottom: 24 },
    xAxis: { type: 'value' },
    yAxis: { type: 'category', data: entries.map(([name]) => name) },
    series: [{ type: 'bar', data: entries.map(([, count]) => toNumber(count)), itemStyle: { color: '#5931b5', borderRadius: [0, 8, 8, 0] } }],
  }
})

function factorName(row: { sourceName?: string | null; sourceCode?: string | null }) {
  return cleanText(row.sourceName) || businessEnumText(row.sourceCode, '未命名因子')
}

async function loadData() {
  const [detailRes, profileRes] = await Promise.all([
    getStyleFactorDetail(styleId.value),
    getStyleProfiles({ pageNo: 1, pageSize: 100 }),
  ])
  detail.value = detailRes.data || null
  profiles.value = profileRes.data?.records || []
}


onMounted(async () => {
  loading.value = true
  try {
    await loadData()
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.style-factor-detail {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.panel,
.style-factor-detail :deep(.panel-card),
.style-factor-detail :deep(.chart-card) {
  border: 1px solid #e5edf6;
  border-radius: 8px;
}

.head {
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
