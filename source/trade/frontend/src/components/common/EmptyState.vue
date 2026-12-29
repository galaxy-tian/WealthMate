<template>
  <div class="client-empty">
    <el-empty :description="description">
      <slot />
    </el-empty>
    <div v-if="hint" class="client-empty__hint">{{ hint }}</div>
  </div>
</template>

<script setup lang="ts">
withDefaults(
  defineProps<{
    description?: string
    hint?: string
  }>(),
  {
    description: '暂无数据',
    hint: '',
  },
)
</script>

<style scoped>
.client-empty {
  min-height: 180px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: #94a3b8;
}

.client-empty__hint {
  margin-top: -12px;
  color: #94a3b8;
  font-size: 12px;
}
</style>
