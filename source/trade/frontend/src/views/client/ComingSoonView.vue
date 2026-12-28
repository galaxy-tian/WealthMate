<template>
  <div class="coming-soon">
    <div class="page-back-heading">
      <PageBack @click="$router.push('/client/home')" />
      <h1>{{ title }} 即将上线</h1>
    </div>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const title = computed(() => String(route.query.name || '功能'))
</script>
