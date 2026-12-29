<template>
  <small v-if="mock || String(sourceType).toLowerCase() === 'mock'" style="color:#915111">示例数据</small>
</template>

<script setup lang="ts">
import type { ChartSourceType } from '@/utils/chartTheme'

defineProps<{
  source?: string | null
  mock?: boolean
  sourceType?: ChartSourceType
}>()
</script>
