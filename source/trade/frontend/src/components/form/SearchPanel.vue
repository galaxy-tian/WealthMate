<template>
  <el-card class="panel-card search-panel" shadow="never">
    <div v-if="title || description" class="search-panel__header">
      <div>
        <div v-if="title" class="search-panel__title">{{ title }}</div>
        <div v-if="description" class="search-panel__description">{{ description }}</div>
      </div>
      <div v-if="$slots.extra" class="search-panel__extra">
        <slot name="extra" />
      </div>
    </div>
    <el-form class="search-panel__form" :class="{ 'operation-query-grid': alignActions }" :model="model"
             :label-position="alignActions ? 'top' : undefined" :label-width="alignActions ? undefined : labelWidth" @submit.prevent>
      <slot />
      <div v-if="$slots.actions || showDefaultActions" class="search-panel__actions">
        <slot name="actions">
          <el-button :loading="loading" type="primary" :icon="searchIcon" @click="$emit('search')">
            查询
          </el-button>
          <el-button :icon="resetIcon" @click="$emit('reset')">重置</el-button>
        </slot>
      </div>
    </el-form>
  </el-card>
</template>

<script setup lang="ts">
import { Search, RefreshRight } from '@element-plus/icons-vue'

defineProps({
  title: { type: String, default: '' },
  description: { type: String, default: '' },
  model: { type: Object, default: () => ({}) },
  labelWidth: { type: String, default: '92px' },
  loading: { type: Boolean, default: false },
  showDefaultActions: { type: Boolean, default: true },
  alignActions: { type: Boolean, default: false },
})

defineEmits<{
  search: []
  reset: []
}>()

const searchIcon = Search
const resetIcon = RefreshRight
</script>

<style scoped>
.search-panel__header {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 20px;
}

.search-panel__title {
  font-size: 18px;
  font-weight: 700;
  color: #10243e;
}

.search-panel__description {
  margin-top: 8px;
  color: #718096;
  font-size: 13px;
}

.search-panel__form {
  display: block;
}

.search-panel__actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  flex-wrap: wrap;
}

/* Let the action slot occupy the next filter cell, preserving the slot's key handlers. */
.search-panel:has(.operation-query-grid) { container-type: inline-size; }
.search-panel__form.operation-query-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  align-items: end;
  gap: 16px 20px;
}
.operation-query-grid :deep(.operation-filter-grid) { display: contents; }
.operation-query-grid :deep(.el-form-item) { min-width: 0; margin: 0; }
.operation-query-grid :deep(.el-select) { width: 100%; }
.operation-query-grid .search-panel__actions { justify-content: flex-start; gap: 12px; }
@container (max-width: 900px) {
  .search-panel__form.operation-query-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@container (max-width: 500px) {
  .search-panel__form.operation-query-grid { grid-template-columns: minmax(0, 1fr); }
}
</style>
