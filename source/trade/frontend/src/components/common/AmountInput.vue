<template>
  <div class="amount-input">
    <span>￥</span>
    <el-input-number
      :model-value="modelValue"
      :min="min"
      :max="max"
      :step="step"
      :precision="precision"
      controls-position="right"
      @update:model-value="$emit('update:modelValue', Number($event || 0))"
    />
    <em>元</em>
  </div>
</template>

<script setup lang="ts">
withDefaults(
  defineProps<{
    modelValue: number
    min?: number
    max?: number
    step?: number
    precision?: number
  }>(),
  {
    min: 0,
    max: 999999999,
    step: 1000,
    precision: 2,
  },
)

defineEmits<{
  'update:modelValue': [value: number]
}>()
</script>

<style scoped>
.amount-input {
  height: 56px;
  display: grid;
  grid-template-columns: 34px 1fr 34px;
  align-items: center;
  gap: 8px;
  padding: 0 16px;
  border: 1px solid #dbe6f5;
  border-radius: 14px;
  background: #fff;
}

.amount-input span {
  color: #211d32;
  font-size: 24px;
  font-weight: 900;
}

.amount-input em {
  color: #64748b;
  font-style: normal;
  font-weight: 800;
  text-align: right;
}

:deep(.el-input-number) {
  width: 100%;
}

:deep(.el-input__wrapper) {
  box-shadow: none;
}
</style>

