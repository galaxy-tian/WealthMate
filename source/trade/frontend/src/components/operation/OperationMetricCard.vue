<template>
  <div class="operation-metric-card" :class="{ 'is-compact': compact }">
    <div class="operation-metric-card__body">
      <span class="metric-title">{{ title }}</span>
      <strong :class="valueClass">{{ value }}</strong>
      <small v-if="detail">{{ detail }}</small>
    </div>
  </div>
</template>

<script setup lang="ts">
import type { Component } from 'vue'

defineProps<{
  title: string
  value: string | number
  icon?: Component | string | object
  iconColor?: string
  valueClass?: string
  detail?: string
  compact?: boolean
}>()
</script>

<style scoped>
.operation-metric-card {
  min-width: 0;
  container-type: inline-size;
  text-align: left;
}
.operation-metric-card__body {
  display: grid;
  gap: 6px;
}
.metric-title, small {
  color: var(--muted);
  font-size: 14px;
  line-height: 1.5;
}
strong {
  color: var(--ink);
  font-size: clamp(18px, 10cqw, 24px);
  line-height: 1.3;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  overflow-wrap: anywhere;
}
strong.positive, strong.operation-danger { color: var(--zh-rise); }
strong.negative, strong.operation-success { color: var(--zh-fall); }
strong.operation-warning { color: var(--zh-warning); }
small { font-size: 13px; }
.is-compact strong { font-size: 18px; }
</style>
