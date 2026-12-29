<template>
  <div class="approval-action-bar">
    <div class="approval-action-bar__input">
      <span>{{ label }}</span>
      <el-input
        :model-value="modelValue"
        type="textarea"
        :rows="2"
        :placeholder="placeholder"
        @update:model-value="$emit('update:modelValue', String($event))"
      />
    </div>
    <div class="approval-action-bar__actions">
      <slot />
    </div>
  </div>
</template>

<script setup lang="ts">
withDefaults(
  defineProps<{
    modelValue: string
    label?: string
    placeholder?: string
  }>(),
  {
    label: '审批意见',
    placeholder: '请输入处理意见',
  },
)

defineEmits<{
  'update:modelValue': [value: string]
}>()
</script>

<style scoped>
.approval-action-bar {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 16px;
  align-items: flex-end;
  padding-top: 16px;
  border-top: 1px solid #edf2f8;
}

.approval-action-bar__input span {
  display: block;
  margin-bottom: 8px;
  color: #334155;
  font-weight: 800;
}

.approval-action-bar__actions {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

@media (max-width: 900px) {
  .approval-action-bar {
    grid-template-columns: 1fr;
  }

  .approval-action-bar__actions {
    justify-content: flex-end;
  }
}
</style>
