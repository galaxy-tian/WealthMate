<template>
  <el-card class="panel-card data-table" shadow="never">
    <div v-if="$slots.header" class="data-table__header">
      <slot name="header" />
    </div>
    <el-table v-loading="loading" :data="rows" :row-key="rowKey" :height="height" stripe v-bind="$attrs">
      <slot />
    </el-table>
    <div v-if="pagination" class="data-table__pagination">
      <el-pagination
        background
        :current-page="pageNo"
        :page-size="pageSize"
        :page-sizes="pageSizes"
        :layout="paginationLayout"
        :total="total"
        @current-change="$emit('update:pageNo', $event)"
        @size-change="$emit('update:pageSize', $event)"
      />
    </div>
  </el-card>
</template>

<script setup lang="ts">
type RowKey = string | ((row: unknown) => string)

withDefaults(defineProps<{
  rows?: unknown[]
  total?: number
  pageNo?: number
  pageSize?: number
  loading?: boolean
  rowKey?: RowKey
  height?: string | number
  pagination?: boolean
  paginationLayout?: string
  pageSizes?: number[]
}>(), {
  rows: () => [],
  total: 0,
  pageNo: 1,
  pageSize: 10,
  loading: false,
  rowKey: 'id',
  pagination: true,
  paginationLayout: 'total, sizes, prev, pager, next, jumper',
  pageSizes: () => [10, 20, 50, 100],
})

defineEmits<{
  'update:pageNo': [value: number]
  'update:pageSize': [value: number]
}>()
</script>

<style scoped>
.data-table__header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}

.data-table__pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 20px;
}
</style>
