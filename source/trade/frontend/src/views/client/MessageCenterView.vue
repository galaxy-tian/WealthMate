<template>
  <div class="client-flow-page message-center-page" v-loading="loading">
    <div class="flow-title-row">
      <div>
        <h1>消息中心</h1>
        <p>聚合交易通知、资金流水、组合报告与系统提醒，重要事项不漏看。</p>
      </div>
      <div class="title-actions">
        <SourceTag source="/api/client/messages" />
        <el-button type="primary" plain @click="markAllRead">全部标为已读</el-button>
      </div>
    </div>

    <div class="message-stats">
      <el-card v-for="item in statCards" :key="item.label" class="stat-card" shadow="never">
        <div>
          <em>{{ item.label }}</em>
          <strong>{{ item.value }}</strong>
        </div>
      </el-card>
    </div>

    <el-tabs v-model="activeCategory" class="message-tabs">
      <el-tab-pane v-for="item in categories" :key="item.value" :label="item.label" :name="item.value" />
    </el-tabs>

    <div class="message-shell">
      <el-card class="message-list-card flow-card" shadow="never">
        <div class="message-filter">
          <el-input v-model="keyword" clearable :prefix-icon="Search" placeholder="搜索消息标题/内容" />
          <el-select v-model="readFilter" clearable placeholder="全部状态">
            <el-option label="未读" value="unread" />
            <el-option label="已读" value="read" />
          </el-select>
        </div>

        <div class="message-list">
          <button
            v-for="item in filteredMessages"
            :key="item.id"
            class="message-item"
            :class="{ 'is-active': item.id === selectedMessage?.id, 'is-unread': item.unread }"
            @click="selectMessage(item)"
          >
            <span class="message-item__main">
              <strong>{{ item.title }}</strong>
              <small>{{ item.summary }}</small>
              <em>{{ formatDateTime(item.createdAt) }}</em>
            </span>
            <el-tag v-if="item.unread" type="danger" size="small" effect="light" round>未读</el-tag>
          </button>
        </div>

        <EmptyState v-if="filteredMessages.length === 0" description="暂无消息" hint="暂无可展示的消息记录。" />
      </el-card>

      <el-card class="message-detail-card flow-card" shadow="never">
        <template v-if="selectedMessage">
          <div class="detail-toolbar">
            <PageBack @click="selectedMessage = null" />
            <div>
              <el-button v-if="selectedMessage.unread" link type="primary" @click="markRead(selectedMessage)">标为已读</el-button>
              <el-button v-if="selectedMessage.actionPath" link type="primary" @click="goRelated(selectedMessage)">{{ selectedMessage.actionText || '查看详情' }}</el-button>
            </div>
          </div>

          <div class="message-detail-head">
            <div>
              <h2>{{ selectedMessage.title }}</h2>
              <div class="detail-meta">
                <el-tag effect="light" round>{{ categoryLabel(selectedMessage.category) }}</el-tag>
                <el-tag :type="priorityType(selectedMessage.priority)" effect="light" round>{{ priorityLabel(selectedMessage.priority) }}</el-tag>
                <span>{{ formatDateTime(selectedMessage.createdAt) }}</span>
              </div>
            </div>
          </div>

          <p class="message-content">{{ selectedMessage.content }}</p>

          <div v-if="selectedMessage.details?.length" class="message-detail-grid">
            <div v-for="row in selectedMessage.details" :key="row.label">
              <span>{{ row.label }}</span>
              <strong>{{ row.value }}</strong>
            </div>
          </div>

          <div class="recommend-row">
            <div v-for="item in relatedMessages" :key="item.id" class="recommend-card" @click="selectMessage(item)">
              <el-tag size="small" effect="light">{{ categoryLabel(item.category) }}</el-tag>
              <strong>{{ item.title }}</strong>
              <span>{{ formatDateTime(item.createdAt) }}</span>
            </div>
          </div>

          <SourceTag :source="selectedMessage.source" :mock="selectedMessage.sourceMock" />
        </template>
        <EmptyState v-else description="请选择一条消息查看详情" />
      </el-card>
    </div>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { inject } from 'vue'
const refreshUnread = inject<() => Promise<void>>('refreshUnread')
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import EmptyState from '@/components/common/EmptyState.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import { getClientMessages, getClientMessageStats, markAllClientMessagesRead, markClientMessageRead } from '@/api/message'
import { formatDateTimeMinute } from '@/utils/format'
import type { ClientMessage, ClientMessageCategory } from '@/types/message'

const router = useRouter()
const loading = ref(false)
const messages = ref<ClientMessage[]>([])
const selectedMessage = ref<ClientMessage | null>(null)
const activeCategory = ref<ClientMessageCategory>('ALL')
const keyword = ref('')
const readFilter = ref('')

const categories: Array<{ label: string; value: ClientMessageCategory }> = [
  { label: '全部消息', value: 'ALL' },
  { label: '交易通知', value: 'TRADE' },
  { label: '风险提示', value: 'RISK' },
  { label: '调仓提醒', value: 'REBALANCE' },
  { label: '系统公告', value: 'SYSTEM' },
  { label: '投顾报告', value: 'REPORT' },
]

const stats = computed(() => getClientMessageStats(messages.value))
const statCards = computed(() => [
  { label: '未读消息', value: stats.value.unread },
  { label: '风险提醒', value: stats.value.risk },
  { label: '交易通知', value: stats.value.trade },
  { label: '调仓提醒', value: stats.value.rebalance },
])

const filteredMessages = computed(() => {
  const searchText = keyword.value.trim().toLowerCase()
  return messages.value.filter((item) => {
    const categoryMatched = activeCategory.value === 'ALL' || item.category === activeCategory.value
    const readMatched = !readFilter.value || (readFilter.value === 'unread' ? item.unread : !item.unread)
    const keywordMatched = !searchText || `${item.title}${item.summary}${item.content}`.toLowerCase().includes(searchText)
    return categoryMatched && readMatched && keywordMatched
  })
})

const relatedMessages = computed(() => messages.value.filter((item) => item.id !== selectedMessage.value?.id && item.relatedId != null && item.relatedType !== 'NONE' && item.relatedId === selectedMessage.value?.relatedId && item.relatedType === selectedMessage.value?.relatedType).slice(0, 3))

function categoryLabel(value?: string) {
  return categories.find((item) => item.value === value)?.label || '消息'
}

function priorityLabel(value?: string) {
  const map: Record<string, string> = { HIGH: '高优先级', MEDIUM: '中优先级', LOW: '普通' }
  return map[String(value || '')] || '普通'
}

function priorityType(value?: string) {
  if (value === 'HIGH') return 'danger'
  if (value === 'MEDIUM') return 'warning'
  return 'info'
}

const formatDateTime = formatDateTimeMinute

function selectMessage(item: ClientMessage) {
  selectedMessage.value = item
}

async function markRead(item: ClientMessage) {
  await markClientMessageRead(item.id)
  item.unread = false
  await refreshUnread?.()
  ElMessage.success('已标记为已读')
}

async function markAllRead() {
  await markAllClientMessagesRead()
  messages.value.forEach((item) => {
    item.unread = false
  })
  await refreshUnread?.()
  ElMessage.success('已全部标记为已读')
}

function goRelated(item: ClientMessage) {
  if (item.actionPath) {
    router.push(item.actionPath)
  }
}

async function loadMessages() {
  loading.value = true
  try {
    messages.value = await getClientMessages()
    selectedMessage.value = messages.value[0] || null
  } finally {
    loading.value = false
  }
}

onMounted(loadMessages)
</script>

<style scoped>
.title-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.message-stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.stat-card em,
.stat-card strong {
  display: block;
}

.stat-card em {
  color: #64748b;
  font-style: normal;
}

.stat-card strong {
  margin-top: 8px;
  color: #211d32;
  font-size: 26px;
}

.message-tabs :deep(.el-tabs__header) {
  margin-bottom: 0;
}

.message-shell {
  display: grid;
  grid-template-columns: 380px minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}

.message-filter {
  display: grid;
  grid-template-columns: 1fr 128px;
  gap: 12px;
  margin-bottom: 16px;
}

.message-list {
  max-height: 780px;
  overflow-y: auto;
}

.message-item {
  width: 100%;
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 12px;
  align-items: center;
  padding: 16px 12px;
  border: none;
  border-bottom: 1px solid #eef2f7;
  background: transparent;
  text-align: left;
  cursor: pointer;
}

.message-item:hover,
.message-item.is-active {
  background: var(--paper);
}
.message-item.is-active { box-shadow: inset 3px 0 var(--fp); }
.message-item__main { overflow-wrap: anywhere; }

.message-item__main strong,
.message-item__main small,
.message-item__main em {
  display: block;
}

.message-item__main strong {
  color: #211d32;
}

.message-item__main small {
  margin-top: 3px;
  color: #64748b;
}

.message-item__main em {
  margin-top: 4px;
  color: #94a3b8;
  font-style: normal;
  font-size: 12px;
}

.detail-toolbar,
.detail-meta {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
}

.message-detail-head {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 16px;
  align-items: center;
  padding: 24px 0;
  border-bottom: 1px solid #eef2f7;
}

.message-detail-head h2 {
  margin: 0 0 12px;
  color: #211d32;
  font-size: 22px;
}

.detail-meta {
  justify-content: flex-start;
  color: #64748b;
}

.message-content {
  margin: 24px 0;
  color: #334155;
  font-size: 15px;
  line-height: 2;
}

.message-detail-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  padding: 16px 0;
  border-top: 1px solid var(--rule);
}

.message-detail-grid span,
.message-detail-grid strong {
  display: block;
}

.message-detail-grid span {
  color: #64748b;
}

.message-detail-grid strong {
  margin-top: 8px;
  color: #211d32;
}

.recommend-row {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
  margin: 20px 0;
}

.recommend-card {
  padding: 12px 0;
  cursor: pointer;
}

.recommend-card strong,
.recommend-card span {
  display: block;
}

.recommend-card strong {
  margin-top: 12px;
  color: #211d32;
}

.recommend-card span {
  margin-top: 8px;
  color: #94a3b8;
}

@media (max-width: 920px) {
  .message-shell, .recommend-row, .message-detail-grid { grid-template-columns: minmax(0, 1fr); }
  .message-list { max-height: 340px; }
}
@media (max-width: 560px) {
  .message-stats { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .message-filter { grid-template-columns: minmax(0, 1fr) 116px; }
  .detail-meta { flex-wrap: wrap; }
}
</style>
