<template>
  <div class="client-flow-page disclosure-detail-page" v-loading="loading">
    <div class="breadcrumb-row page-back-heading">
      <PageBack @click="$router.push(listLocation)" />
      <strong>披露详情</strong>
      <SourceTag source="/api/client/disclosures/{id}" />
    </div>

    <el-card class="flow-card detail-head" shadow="never">
      <div>
        <el-tag effect="light">{{ detail?.disclosureTypeLabel }}</el-tag>
        <el-tag v-if="detail?.important" type="warning" effect="light">重要</el-tag>
      </div>
      <h1>{{ cleanText(detail?.title) }}</h1>
      <div class="detail-meta">
        <span>{{ cleanText(detail?.productName) }}</span>
        <span>{{ formatDateTimeMinute(detail?.publishTime) }}</span>
        <span>{{ detail?.visibilityScopeLabel }}</span>
        <span>{{ detail?.riskLevelLabel }}</span>
      </div>
      <p>{{ cleanText(detail?.summary) }}</p>
    </el-card>

    <el-row :gutter="16">
      <el-col :xl="17" :lg="16">
        <el-card class="flow-card" shadow="never">
          <template #header>
            <div class="flow-card__header">
              <span>披露正文</span>
              <SourceTag source="/api/client/disclosures/{id}" />
            </div>
          </template>
          <article class="content-block">{{ plainContent }}</article>
        </el-card>

        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>相关信息</span></div></template>
          <div class="related-grid">
            <div>
              <strong>相关持仓</strong>
              <p v-for="item in detail?.relatedHoldings || []" :key="item">{{ item }}</p>
            </div>
            <div>
              <strong>相关调仓</strong>
              <p v-for="item in detail?.relatedRebalances || []" :key="item">{{ item }}</p>
            </div>
          </div>
        </el-card>
      </el-col>

      <el-col :xl="7" :lg="8">
        <el-card v-if="detail?.productId" class="flow-card side-card" shadow="never">
          <template #header><div class="flow-card__header"><span>操作</span></div></template>
          <div class="side-actions">
            <el-button type="primary" :icon="View" @click="router.push(`/portfolios/${detail.productId}`)">查看产品详情</el-button>
          </div>
        </el-card>

        <el-card class="flow-card side-card" shadow="never">
          <template #header><div class="flow-card__header"><span>上一篇 / 下一篇</span></div></template>
          <div class="neighbor-list">
            <button :disabled="!detail?.previousId" @click="goNeighbor(detail?.previousId)">
              <span>上一篇</span>
              <strong>{{ detail?.previousTitle || '没有上一篇' }}</strong>
            </button>
            <button :disabled="!detail?.nextId" @click="goNeighbor(detail?.nextId)">
              <span>下一篇</span>
              <strong>{{ detail?.nextTitle || '没有下一篇' }}</strong>
            </button>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { View } from '@element-plus/icons-vue'
import SourceTag from '@/components/common/SourceTag.vue'
import { getClientDisclosureDetail } from '@/api/clientDisclosureReport'
import { cleanText, formatDateTimeMinute } from '@/utils/format'
import type { ClientDisclosureDetail } from '@/types/clientDisclosureReport'

const route = useRoute()
const router = useRouter()
const listLocation = computed(() => ({ path: '/client/disclosures', query: route.query }))
const loading = ref(false)
const detail = ref<ClientDisclosureDetail | null>(null)

const disclosureId = computed(() => Number(route.params.id))
const plainContent = computed(() => cleanText(detail.value?.content).replace(/<[^>]+>/g, '').replace(/[#*_`>-]/g, '').trim())

async function loadDetail() {
  if (!disclosureId.value) return
  loading.value = true
  try {
    const res = await getClientDisclosureDetail(disclosureId.value)
    detail.value = res.data
  } finally {
    loading.value = false
  }
}

function goNeighbor(id?: number) {
  if (id) router.push({ path: `/client/disclosures/${id}`, query: route.query })
}

watch(() => route.params.id, loadDetail)
onMounted(loadDetail)
</script>

<style scoped>
.disclosure-detail-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.breadcrumb-row,
.detail-meta,
.detail-head > div:first-child {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}


.detail-head h1 {
  margin: 16px 0 12px;
  color: #211d32;
  font-size: 28px;
}

.detail-head p,
.detail-meta {
  color: #64748b;
}

.content-block {
  min-height: 320px;
  color: #1f2937;
  font-size: 15px;
  line-height: 2;
  white-space: pre-line;
}

.related-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.related-grid div {
  padding: 16px;
  border-radius: 12px;
  background: #f8fbff;
}

.related-grid strong {
  color: #211d32;
}

.side-actions {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(135px, 1fr));
  gap: 12px;
}

.side-actions .el-button {
  width: 100%;
  height: 40px;
  margin: 0;
  border-radius: 10px;
  font-weight: 600;
}

.neighbor-list {
  display: grid;
  gap: 12px;
}

.neighbor-list button {
  padding: 16px;
  border: 1px solid #e6edf6;
  border-radius: 12px;
  background: #fff;
  text-align: left;
  cursor: pointer;
}

.neighbor-list button:disabled {
  cursor: not-allowed;
  opacity: 0.55;
}

.neighbor-list span,
.neighbor-list strong {
  display: block;
}

.neighbor-list span {
  color: #64748b;
  font-size: 12px;
}

.neighbor-list strong {
  margin-top: 8px;
  color: #211d32;
}

.side-card {
  margin-bottom: 16px;
}

@media (max-width: 960px) {
  .related-grid {
    grid-template-columns: 1fr;
  }
}
</style>
