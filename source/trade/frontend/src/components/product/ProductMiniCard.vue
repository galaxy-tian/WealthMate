<template>
  <el-card class="product-mini-card" shadow="never">
    <div class="product-mini-card__header">
      <div>
        <div class="product-mini-card__name">{{ title }}</div>
        <div class="product-mini-card__code">{{ code }}</div>
      </div>
      <ProductRiskBadge :value="risk" />
    </div>
    <div class="product-mini-card__return" :class="{ 'is-positive': returnValue != null && returnValue >= 0, 'is-negative': returnValue != null && returnValue < 0 }">
      {{ returnValue == null ? '暂无数据' : formatPercent(returnValue) }}
    </div>
    <div class="product-mini-card__meta">{{ meta }}</div>
    <el-button class="product-mini-card__button" plain type="primary" @click="$emit('detail')">查看详情</el-button>
  </el-card>
</template>

<script setup lang="ts">
import ProductRiskBadge from '@/components/product/ProductRiskBadge.vue'
import { formatPercent } from '@/utils/format'

withDefaults(
  defineProps<{
    title: string
    code?: string
    risk?: string | number | null
    returnValue?: number | null
    meta?: string
  }>(),
  {
    code: '',
    risk: '',
    returnValue: null,
    meta: '近 1 年收益率',
  },
)

defineEmits<{
  detail: []
}>()
</script>

<style scoped>
.product-mini-card {
  width: 100%;
  height: 212px;
  min-height: 212px;
  border: 1px solid rgba(15, 23, 42, 0.07);
  border-radius: 16px;
  background: linear-gradient(180deg, #fff 0%, #f8fbff 100%);
}

.product-mini-card :deep(.el-card__body) {
  display: flex;
  flex-direction: column;
  height: 100%;
  padding: 16px;
}

.product-mini-card__header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  min-height: 60px;
}

.product-mini-card__header > div:first-child {
  flex: 1 1 auto;
  min-width: 0;
}

.product-mini-card__name {
  min-height: 38px;
  overflow: hidden;
  color: #211d32;
  font-weight: 800;
  line-height: 1.35;
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.product-mini-card__code {
  margin-top: 3px;
  color: #64748b;
  font-size: 12px;
  line-height: 18px;
}

.product-mini-card__return {
  margin-top: 8px;
  font-size: 26px;
  font-weight: 800;
  line-height: 1.15;
}

.product-mini-card__meta {
  margin-top: 3px;
  color: #94a3b8;
  font-size: 12px;
  line-height: 18px;
}

.product-mini-card__button {
  width: 100%;
  margin-top: auto;
}

.is-positive {
  color: #ef4444;
}

.is-negative {
  color: #10b981;
}
</style>
