<template>
  <el-card class="step-process" shadow="never">
    <el-steps :active="active" align-center finish-status="success">
      <el-step v-for="item in steps" :key="item" :title="item" />
    </el-steps>
  </el-card>
</template>

<script setup lang="ts">
defineProps<{
  steps: string[]
  active: number
}>()
</script>

<style scoped>
.step-process {
  border: 1px solid #e6edf6;
  border-radius: 18px;
  box-shadow: 0 12px 32px rgba(15, 23, 42, 0.05);
}

:deep(.el-step__title) {
  font-weight: 800;
}
</style>

