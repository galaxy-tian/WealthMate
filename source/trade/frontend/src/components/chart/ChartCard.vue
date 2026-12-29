<template>
  <el-card class="panel-card chart-card" shadow="never">
    <template #header>
      <div class="chart-card__header">
        <div>
          <div class="chart-card__title">{{ title }}</div>
          <div v-if="description" class="chart-card__description">{{ description }}</div>
        </div>
        <div class="chart-card__meta">
        </div>
      </div>
    </template>
    <BaseChart :title="title" :option="option" :empty="empty" :empty-text="emptyText" :height="height" />
  </el-card>
</template>

<script setup lang="ts">
import BaseChart from '@/components/chart/BaseChart.vue'
import type { ChartSourceType } from '@/utils/chartTheme'
import type { EChartsOption } from 'echarts'

withDefaults(
  defineProps<{
    title: string
    description?: string
    source?: string
    sourceType?: ChartSourceType
    mock?: boolean
    option?: EChartsOption | null
    height?: string | number
    empty?: boolean
    emptyText?: string
    refreshable?: boolean
  }>(),
  {
    description: '',
    source: '',
    sourceType: undefined,
    mock: false,
    option: null,
    height: 320,
    empty: false,
    emptyText: '',
    refreshable: false,
  },
)

defineEmits<{
  refresh: []
}>()

</script>

<style scoped>
.chart-card {
  border: 1px solid #e6edf6;
  border-radius: 18px;
  box-shadow: 0 12px 32px rgba(15, 23, 42, 0.05);
}

.chart-card__header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
}

.chart-card__title {
  color: #10243e;
  font-size: 16px;
  font-weight: 800;
}

.chart-card__description {
  margin-top: 4px;
  color: #718096;
  font-size: 13px;
}

.chart-card__meta {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: nowrap;
  justify-content: flex-end;
}
</style>
