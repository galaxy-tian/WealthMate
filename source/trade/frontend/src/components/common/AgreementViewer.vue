<template>
  <div class="agreement-viewer">
    <div class="agreement-viewer__header">
      <div>
        <strong>{{ title || '协议内容' }}</strong>
        <span>{{ version ? `版本 ${version}` : readonly ? '已签署协议正文' : '请完整阅读后再签署' }}</span>
      </div>
      <slot name="extra" />
    </div>
    <div class="agreement-viewer__body">
      <pre v-if="content">{{ content }}</pre>
      <el-empty v-else description="暂无协议正文" />
    </div>
  </div>
</template>

<script setup lang="ts">
defineProps<{
  title?: string
  version?: string
  content?: string | null
  readonly?: boolean
}>()
</script>

<style scoped>
.agreement-viewer {
  border: 1px solid #e6edf6;
  border-radius: 18px;
  overflow: hidden;
  background: #fff;
}

.agreement-viewer__header {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding: 20px 20px;
  border-bottom: 1px solid #edf2f7;
  background: linear-gradient(180deg, #fbfdff, #f7fbff);
}

.agreement-viewer__header strong,
.agreement-viewer__header span {
  display: block;
}

.agreement-viewer__header strong {
  color: #211d32;
}

.agreement-viewer__header span {
  margin-top: 4px;
  color: #64748b;
  font-size: 12px;
}

.agreement-viewer__body {
  height: 440px;
  overflow-y: auto;
  padding: 24px;
  color: #334155;
  line-height: 1.9;
}

pre {
  margin: 0;
  white-space: pre-wrap;
  font: inherit;
}
</style>

