<template>
  <el-tag :type="tagType" effect="light" round>{{ label }}</el-tag>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { statusText } from '@/utils/format'

const props = defineProps<{
  value?: string | number | null
  map?: Record<string, string>
}>()

const label = computed(() => {
  if (props.value === null || props.value === undefined || props.value === '') {
    return '未知'
  }
  return props.map?.[String(props.value)] || statusText(props.value)
})

const tagType = computed(() => {
  const normalized = String(props.value ?? '').toUpperCase()
  if (['ACTIVE', 'LISTED', 'OPEN', 'SUCCESS', 'APPROVED', 'CONFIRMED', 'COMPLETED', '1'].includes(normalized)) return 'success'
  if (['PENDING', 'PENDING_APPROVAL', 'DRAFT', 'CREATED', 'SUBMITTED', 'UNDER_REVIEW', 'ORDER_GENERATED', 'EXECUTING', 'PARTIAL_SUCCESS', 'PARTIAL_CONFIRMED'].includes(normalized)) return 'warning'
  if (['REJECTED', 'FAILED', 'TERMINATED', 'CANCELLED', 'CANCELED', '0'].includes(normalized)) return 'danger'
  return 'info'
})
</script>
