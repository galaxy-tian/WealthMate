<template>
  <el-tag :type="riskType(value)" effect="light" round>{{ riskText(value) }}</el-tag>
</template>

<script setup lang="ts">
import { riskText, riskType } from '@/utils/format'

defineProps<{
  value?: string | number | null
}>()
</script>
