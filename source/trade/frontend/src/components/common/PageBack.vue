<template>
  <button type="button" class="page-back" @click="emit('click')">
    <el-icon aria-hidden="true"><ArrowLeft /></el-icon>返回
  </button>
</template>

<script setup lang="ts">
import { ArrowLeft } from '@element-plus/icons-vue'
const emit = defineEmits<{ click: [] }>()
</script>

<style scoped>
.page-back {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: none;
  gap: 4px;
  height: 32px;
  padding: 0 8px;
  border: 0;
  border-radius: 6px;
  color: var(--zh-primary);
  background: transparent;
  font: 500 14px/20px var(--zh-font);
  white-space: nowrap;
  cursor: pointer;
}
.page-back .el-icon { font-size: 16px; }
.page-back:hover { text-decoration: underline; text-underline-offset: 4px; }
.page-back:focus-visible { outline: 2px solid var(--zh-primary); outline-offset: 2px; }
</style>
