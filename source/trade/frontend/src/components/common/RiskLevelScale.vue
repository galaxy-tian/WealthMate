<template>
  <div class="risk-scale">
    <div class="risk-scale__line">
      <span v-for="item in levels" :key="item.value" :class="{ active: item.value === normalized }" />
    </div>
    <div class="risk-scale__labels">
      <div v-for="item in levels" :key="item.value" :class="{ active: item.value === normalized }">
        <strong>{{ item.code }}</strong>
        <span>{{ item.label }}</span>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'

const props = defineProps<{
  value?: string | number | null
}>()

const levels = [
  { value: 'LOW', code: 'C1', label: '谨慎型' },
  { value: 'MEDIUM_LOW', code: 'C2', label: '稳健型' },
  { value: 'MEDIUM', code: 'C3', label: '平衡型' },
  { value: 'MEDIUM_HIGH', code: 'C4', label: '进取型' },
  { value: 'HIGH', code: 'C5', label: '激进型' },
]

const normalized = computed(() => {
  const value = String(props.value ?? '').toUpperCase()
  const map: Record<string, string> = {
    C1: 'LOW',
    C2: 'MEDIUM_LOW',
    C3: 'MEDIUM',
    C4: 'MEDIUM_HIGH',
    C5: 'HIGH',
    R1: 'LOW',
    R2: 'MEDIUM_LOW',
    R3: 'MEDIUM',
    R4: 'MEDIUM_HIGH',
    R5: 'HIGH',
  }
  return map[value] || value || 'MEDIUM'
})
</script>

<style scoped>
.risk-scale {
  padding: 8px 2px;
}

.risk-scale__line {
  height: 6px;
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 0;
  overflow: hidden;
  border-radius: 999px;
  background: #edf2f7;
}

.risk-scale__line span:nth-child(1) {
  background: #10b981;
}

.risk-scale__line span:nth-child(2) {
  background: #22c55e;
}

.risk-scale__line span:nth-child(3) {
  background: #5931b5;
}

.risk-scale__line span:nth-child(4) {
  background: #f97316;
}

.risk-scale__line span:nth-child(5) {
  background: #ef4444;
}

.risk-scale__line span.active {
  box-shadow: inset 0 0 0 999px rgba(255, 255, 255, 0.18);
}

.risk-scale__labels {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 8px;
  margin-top: 16px;
  color: #64748b;
  text-align: center;
  font-size: 12px;
}

.risk-scale__labels div {
  padding: 8px 4px;
  border-radius: 10px;
}

.risk-scale__labels strong,
.risk-scale__labels span {
  display: block;
}

.risk-scale__labels .active {
  background: rgba(37, 99, 235, 0.1);
  color: #5931b5;
}
</style>

