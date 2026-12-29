<template>
  <div class="base-chart" :style="{ height: resolvedEmpty ? `min(${resolvedHeight}, 128px)` : resolvedHeight }">
    <div v-if="resolvedEmpty" class="base-chart__empty">
      <span role="status">{{ resolvedEmptyText }}</span>
    </div>
    <div v-show="!resolvedEmpty" ref="chartRef" class="base-chart__canvas" />
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import type { EChartsOption } from 'echarts'
import { echarts } from '@/plugins/echarts'
import { chartEmptyTexts } from '@/utils/chartData'
import { displayChart } from '@/utils/chartPreview'

const props = withDefaults(
  defineProps<{
    title?: string
    option?: EChartsOption | null
    height?: string | number
    empty?: boolean
    emptyText?: string
  }>(),
  {
    title: '',
    height: 320,
    empty: false,
    emptyText: '',
  },
)

const chartRef = ref<HTMLDivElement | null>(null)
let chart: ReturnType<typeof echarts.init> | null = null
let pending = false
let resizeObserver: ResizeObserver | null = null

const resolvedHeight = computed(() => {
  if (typeof props.height === 'number') {
    return `${props.height}px`
  }
  return /^\d+$/.test(props.height) ? `${props.height}px` : props.height
})
const displayed = computed(() => displayChart(props.option, props.empty))
const resolvedEmpty = computed(() => !displayed.value)
const resolvedEmptyText = computed(() => props.emptyText || chartEmptyTexts.default)

function renderChart() {
  const canvas = chartRef.value
  if (!displayed.value) {
    chart?.dispose()
    chart = null
    return
  }
  pending = !canvas?.clientWidth || !canvas.clientHeight
  if (!canvas || pending) return
  chart ??= echarts.init(canvas)
  chart.setOption({ ...displayed.value,color:['#5931b5','#aa8add','#d69239','#4376b7','#15867d','#bd5685','#938aa5'] }, true)
}

function handleResize() {
  if (!chartRef.value?.clientWidth || !chartRef.value.clientHeight) return
  chart?.resize()
  if (pending || !chart) renderChart()
}

watch(displayed, renderChart, { deep: true, flush: 'post' })

onMounted(() => {
  renderChart()
  if (chartRef.value && 'ResizeObserver' in window) {
    resizeObserver = new ResizeObserver(handleResize)
    resizeObserver.observe(chartRef.value)
  }
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  resizeObserver?.disconnect()
  resizeObserver = null
  chart?.dispose()
  chart = null
})
</script>

<style scoped>
.base-chart {
  width: 100%;
}

.base-chart__canvas,
.base-chart__empty {
  width: 100%;
  height: 100%;
}

.base-chart__empty {
  display: flex;
  align-items: center;
  justify-content: center;
  color: #68768c;
  font-size: 13px;
}
</style>
