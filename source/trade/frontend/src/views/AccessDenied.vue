<template>
  <main class="access-denied">
    <el-result icon="warning" title="403" :sub-title="PAGE_DENIED">
      <template #extra><el-button type="primary" @click="$router.replace('/login')">返回我的工作台</el-button></template>
    </el-result>
  </main>
</template>
<script setup lang="ts">
import { PAGE_DENIED } from '@/constants/permissions'
</script>
<style scoped>.access-denied { display: grid; min-height: 100vh; place-items: center; background: #f6f8fb; }</style>
