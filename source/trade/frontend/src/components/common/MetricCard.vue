<template>
  <el-card class="client-metric-card" shadow="never">
    <div class="client-metric-card__top">
      <span>{{ title }}</span>
      <div class="client-metric-card__icon" :style="{ background: iconBg, color: iconColor }">
        <el-icon><component :is="icon" /></el-icon>
      </div>
    </div>
    <div class="client-metric-card__value" :class="{ 'is-positive': trend === 'up', 'is-negative': trend === 'down' }">
      {{ value }}
    </div>
    <div class="client-metric-card__footer">
      <span>{{ subtitle }}</span>
      <el-icon v-if="action" aria-hidden="true"><ArrowRight /></el-icon>
      <strong v-if="extra" :class="{ 'is-positive': trend === 'up', 'is-negative': trend === 'down' }">{{ extra }}</strong>
    </div>
    <button v-if="action" class="client-metric-card__action" type="button" :aria-label="title" @click="action()" />
  </el-card>
</template>

<script setup lang="ts">
import type { Component } from 'vue'
import { ArrowRight, Wallet } from '@element-plus/icons-vue'

withDefaults(
  defineProps<{
    title: string
    value: string | number
    action?: () => void
    subtitle?: string
    extra?: string
    trend?: 'up' | 'down' | 'flat'
    icon?: Component | string | object | null
    iconBg?: string
    iconColor?: string
  }>(),
  {
    subtitle: '',
    extra: '',
    trend: 'flat',
    icon: Wallet,
    iconBg: 'rgba(37, 99, 235, 0.1)',
    iconColor: '#5931b5',
  },
)
</script>

<style scoped>
.client-metric-card__action {
  position: absolute;
  inset: 0;
  width: 100%;
  border: 0;
  border-radius: inherit;
  cursor: pointer;
  background: transparent;
}

.client-metric-card__action:hover {
  box-shadow: inset 0 0 0 1px #a5c7f8;
}

.client-metric-card__action:focus-visible {
  outline: 2px solid var(--zh-primary);
  outline-offset: -3px;
}

.client-metric-card {
  position: relative;
  min-height: 138px;
  border: 1px solid rgba(15, 23, 42, 0.07);
  border-radius: 18px;
  background:
    radial-gradient(circle at 86% 18%, rgba(37, 99, 235, 0.09), transparent 26%),
    #fff;
  box-shadow: 0 12px 32px rgba(15, 23, 42, 0.05);
}

.client-metric-card__top,
.client-metric-card__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  color: #64748b;
}

.client-metric-card__icon {
  width: 36px;
  flex-shrink: 0;
  height: 36px;
  display: grid;
  place-items: center;
  border-radius: 50%;
}

.client-metric-card__value {
  margin-top: 16px;
  color: #111827;
  font-size: 26px;
  font-weight: 800;
  letter-spacing: -0.02em;
}

.client-metric-card__footer {
  margin-top: 16px;
  font-size: 13px;
}

.is-positive {
  color: #10b981;
}

.is-negative {
  color: #ef4444;
}
</style>
