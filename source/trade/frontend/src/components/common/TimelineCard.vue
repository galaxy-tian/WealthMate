<template>
  <el-card class="timeline-card" shadow="never">
    <template #header>
      <div class="timeline-card__title">{{ title }}</div>
    </template>
    <el-timeline>
      <el-timeline-item
        v-for="item in items"
        :key="item.title"
        :type="item.type || 'primary'"
        :timestamp="item.time || ''"
        placement="top"
      >
        <strong>{{ item.title }}</strong>
        <p>{{ item.description }}</p>
      </el-timeline-item>
    </el-timeline>
  </el-card>
</template>

<script setup lang="ts">
defineProps<{
  title: string
  items: Array<{
    title: string
    description?: string
    time?: string
    type?: 'primary' | 'success' | 'warning' | 'danger' | 'info'
  }>
}>()
</script>

<style scoped>
.timeline-card {
  border: 1px solid #e6edf6;
  border-radius: 18px;
}

.timeline-card__title {
  color: #10243e;
  font-weight: 900;
}

p {
  margin: 8px 0 0;
  color: #64748b;
}
</style>

