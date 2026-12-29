<template>
  <el-card class="task-detail-panel" shadow="never">
    <template #header>
      <div class="operation-card-header">
        <div>
          <div class="operation-card-title">{{ title }}</div>
          <div v-if="subtitle" class="operation-card-subtitle">{{ subtitle }}</div>
        </div>
        <slot name="extra" />
      </div>
    </template>
    <slot />
  </el-card>
</template>

<script setup lang="ts">
defineProps<{
  title: string
  subtitle?: string
}>()
</script>

<style scoped>
.task-detail-panel {
  border: 1px solid #e3ebf6;
  border-radius: 8px;
  box-shadow: 0 10px 28px rgba(15, 35, 70, 0.05);
}
</style>
