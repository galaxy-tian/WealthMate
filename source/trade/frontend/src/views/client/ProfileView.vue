<template>
  <div class="client-flow-page profile-page" v-loading="loading">
    <el-card class="profile-hero flow-card" shadow="never">
      <div class="profile-user">
        <div>
          <h2>{{ displayName }}</h2>
          <div class="profile-tags">
            <el-tag effect="plain" round>{{ customer?.customerNo || '未绑定客户档案' }}</el-tag>
          </div>
          <p>{{ maskedMobile }} · {{ customer?.email || '邮箱待完善' }}</p>
          <span>{{ customer?.region || '常住地未填写' }} · {{ profile?.activity.joined || '-' }} 加入</span>
        </div>
      </div>
      <div class="profile-risk-grid">
        <div>
          <span>风险等级</span>
          <strong>{{ riskLabel(customer?.riskLevel) }}</strong>
          <el-button link type="primary" @click="$router.push('/client/risk-assessment')">{{ customer?.riskLevel ? '重新测评' : '去测评' }}</el-button>
        </div>
        <div>
          <span>已签协议</span>
          <strong>{{ profile?.signedAgreementCount || 0 }} 份</strong>
          <el-button link type="primary" @click="scrollAgreements">查看协议</el-button>
        </div>
        <div>
          <span>财富账户</span>
          <strong>{{ profile?.accountCount || 0 }} 个</strong>
          <el-button link type="primary" @click="$router.push('/client/assets')">查看资产</el-button>
        </div>
      </div>
    </el-card>

    <el-card class="flow-card" shadow="never">
      <template #header><div class="flow-card__header"><span>常用功能</span></div></template>
      <div class="quick-functions">
        <button v-for="item in quickFunctions" :key="item.title" @click="item.path==='/client/agreement-sign' ? scrollAgreements() : $router.push(item.path)">
          <strong>{{ item.title }}</strong>
          <em>{{ item.description }}</em>
        </button>
      </div>
    </el-card>

    <div class="profile-grid">
      <el-card class="flow-card" shadow="never">
        <template #header><div class="flow-card__header"><span>客户资料</span></div></template>
        <div class="info-list">
          <div v-for="row in accountRows" :key="row.label">
            <span>{{ row.label }}</span>
            <strong>{{ row.value }}</strong>
          </div>
        </div>
        <EmptyState v-if="!customer" description="暂无客户信息" hint="请联系客户服务人员核对客户资料。" />
      </el-card>

      <el-card class="flow-card" shadow="never">
        <template #header><div class="flow-card__header"><span>模拟银行卡</span><ActivityEditor v-if="profile" :activity="profile.activity" mode="cards" @saved="loadProfile" /></div></template>
        <div class="bank-list">
          <p v-if="!bankCards.length">暂无模拟银行卡</p>
          <div v-for="card in bankCards" :key="card.bankName+card.cardNo">
            <div>
              <strong>{{ card.bankName }} 尾号 {{ card.cardNo }}</strong>
              <em>{{ card.description }}</em>
            </div>
            <el-tag type="success" effect="light" round>模拟关联</el-tag>
          </div>
        </div>
      </el-card>

      <el-card class="flow-card" shadow="never">
        <template #header><div class="flow-card__header"><span>协议管理</span></div></template>
        <div class="agreement-list">
          <button
            v-for="item in agreements"
            :key="item.id"
            type="button"
            class="agreement-item"
            @click="openAgreement(item)"
          >
            <el-icon><Document /></el-icon>
            <span class="agreement-item__main">
              <strong>{{ agreementDisplayTitle(item) }}</strong>
              <em>协议编号：{{ item.agreementNo || '-' }} · {{ formatDateTimeMinute(item.signedAt || item.createdAt) }}</em>
            </span>
            <StatusTag :value="item.status" />
          </button>
        </div>
        <div id="signed-history"></div><EmptyState v-if="agreements.length === 0" description="暂无已签协议" />
      </el-card>

      <el-card class="flow-card" shadow="never">
        <template #header><div class="flow-card__header"><span>投资偏好</span><ActivityEditor v-if="profile" :activity="profile.activity" mode="preferences" @saved="loadProfile" /></div></template>
        <div class="info-list">
          <div><span>投资目标</span><strong>{{ profile?.activity.objective || '未设置' }}</strong></div>
          <div><span>投资期限偏好</span><strong>{{ profile?.activity.horizon || '未设置' }}</strong></div>
          <div><span>测评风险等级</span><strong>{{ riskLabel(customer?.riskLevel) }}</strong></div>
          <div><span>关注领域</span><strong>{{ profile?.activity.interests || '未设置' }}</strong></div>
        </div>
      </el-card>

      <el-card class="flow-card" shadow="never">
        <template #header><div class="flow-card__header"><span>更多信息</span></div></template>
        <div class="more-list">
          <button @click="$router.push('/client/messages')">消息中心 <span>›</span></button>
          <button @click="$router.push('/client/watchlist')">我的关注 <span>›</span></button>
          <button @click="$router.push('/client/ai-advisor')">智能投顾助手 <span>›</span></button>
        </div>
      </el-card>
    </div>

    <el-dialog
      v-model="agreementDialogVisible"
      :title="agreementDisplayTitle(selectedAgreement)"
      width="720px"
      destroy-on-close
    >
      <AgreementViewer
        :title="agreementDisplayTitle(selectedAgreement)"
        :version="selectedAgreement?.version"
        :content="agreementContent(selectedAgreement)"
        readonly
      />
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import ActivityEditor from './ActivityEditor.vue' 
import { computed, onMounted, ref } from 'vue'
import { Document } from '@element-plus/icons-vue'
import AgreementViewer from '@/components/common/AgreementViewer.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import StatusTag from '@/components/common/StatusTag.vue'
import { getClientProfileSummary } from '@/api/profile'
import { maskMobile, riskLabel } from '@/utils/clientFlow'
import { formatDateTimeMinute } from '@/utils/format'
import type { ClientProfileSummary } from '@/types/profile'
import type { InvestmentAgreement } from '@/types/agreement'

const loading = ref(false)
const profile = ref<ClientProfileSummary | null>(null)

const customer = computed(() => profile.value?.customer || null)
const agreements = computed(() => profile.value?.agreements || [])
const agreementDialogVisible = ref(false)
const selectedAgreement = ref<InvestmentAgreement | null>(null)
const displayName = computed(() => customer.value?.customerName || '投资者')
const maskedMobile = computed(() => maskMobile(customer.value?.mobile))

const accountRows = computed(() => [
  { label: '客户编号', value: customer.value?.customerNo || '未绑定' },
  { label: '手机号', value: maskedMobile.value },
  { label: '邮箱', value: customer.value?.email || '待完善' },
  { label: '年龄', value: customer.value?.age ? `${customer.value.age} 岁` : '-' },
  { label: '常住地区', value: customer.value?.region || '-' },
  { label: '账户类型', value: '个人投资者' },
])

const quickFunctions = computed(() => [
  { title: '财富账户', description: `${profile.value?.accountCount || 0} 个账户`, path: '/client/assets' },
  { title: '风险测评', description: riskLabel(customer.value?.riskLevel), path: '/client/risk-assessment' },
  { title: '协议管理', description: `${agreements.value.length} 份协议`, path: '/client/agreement-sign' },
  { title: '我的关注', description: `${profile.value?.activity.follows || 0} 项关注`, path: '/client/watchlist' },
  { title: '消息中心', description: '业务消息聚合', path: '/client/messages' },
  { title: '智能投顾助手', description: '智能分析', path: '/client/ai-advisor' },
])

const bankCards = computed(() => profile.value?.activity.cards || [])

function localizeAgreementText(value?: string | null) {
  return String(value || '')
    .replace(/\bPURCHASE\b/gi, '申购')
    .replace(/\bREDEMPTION\b/gi, '赎回')
    .replace(/\bREDEEM\b/gi, '赎回')
    .replace(/\bBUY\b/gi, '买入')
    .replace(/\bSELL\b/gi, '卖出')
    .replace(/\bREBALANCE\b/gi, '调仓')
    .replace(/\bSIGNED\b/gi, '已签署')
    .replace(/\bACTIVE\b/gi, '有效')
    .replace(/\bSUCCESS\b/gi, '成功')
}

function agreementDisplayTitle(item: InvestmentAgreement | null) {
  if (!item) return '协议内容'
  return localizeAgreementText(item.templateName || item.remark || '投顾服务协议')
}

function scrollAgreements(){ document.getElementById('signed-history')?.scrollIntoView({block:'center'}) }
function agreementContent(item: InvestmentAgreement | null) {
  return item?.content || '历史签署记录未附正文快照，请联系运营核对。'
}

function openAgreement(item: InvestmentAgreement) {
  selectedAgreement.value = item
  agreementDialogVisible.value = true
}

async function loadProfile() {
  loading.value = true
  try {
    profile.value = await getClientProfileSummary()
  } finally {
    loading.value = false
  }
}

onMounted(loadProfile)
</script>

<style scoped>
.profile-hero :deep(.el-card__body) {
  display: grid;
  grid-template-columns: minmax(0, 0.9fr) minmax(560px, 1.2fr);
  gap: 32px;
  align-items: center;
}

.profile-user {
  display: flex;
  align-items: center;
  gap: 20px;
}

.profile-user h2 {
  margin: 0;
  color: #211d32;
  font-size: 24px;
}

.profile-tags {
  display: flex;
  gap: 8px;
  margin: 8px 0;
}

.profile-user p,
.profile-user span {
  margin: 8px 0 0;
  color: #64748b;
}

.profile-risk-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.profile-risk-grid span,
.profile-risk-grid strong {
  display: block;
}

.profile-risk-grid span {
  color: #64748b;
}

.profile-risk-grid strong {
  margin: 12px 0;
  color: #211d32;
  font-size: 22px;
}

.quick-functions {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 12px;
}

.quick-functions button {
  padding: 0;
  border: none;
  background: transparent;
  text-align: left;
  font: inherit;
  font-size: 14px;
  cursor: pointer;
}
.quick-functions button:hover strong { text-decoration: underline; }

.quick-functions strong,
.quick-functions em {
  display: block;
}

.quick-functions strong {
  font-weight: 500;
  color: var(--fp);
}

.quick-functions em {
  margin-top: 4px;
  color: #64748b;
  font-style: normal;
  font-size: 12px;
}

.profile-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.info-list > div,
.bank-list > div,
.agreement-list .agreement-item {
  display: grid;
  grid-template-columns: minmax(100px, 0.8fr) minmax(0, 1.2fr);
  gap: 12px;
  align-items: center;
  padding: 12px 0;
  border-bottom: 1px solid #eef2f7;
}

.info-list span {
  color: #64748b;
}

.info-list strong {
  color: #211d32;
  text-align: right;
}

.agreement-list .agreement-item {
  grid-template-columns: 22px minmax(0, 1fr) auto;
}
.bank-list > div { grid-template-columns: minmax(0, 1fr) auto; }

.bank-list strong {
  display: block;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}


.bank-list strong,
.agreement-list span {
  color: #211d32;
}

.bank-list em,
.agreement-list em {
  display: block;
  margin-top: 4px;
  color: #94a3b8;
  font-style: normal;
  font-size: 12px;
}

.agreement-list .agreement-item {
  width: 100%;
  border: 0;
  border-bottom: 1px solid #eef2f7;
  background: transparent;
  color: inherit;
  text-align: left;
  cursor: pointer;
  font: inherit;
}

.agreement-list .agreement-item:hover {
  background: #f8fbff;
}

.agreement-item__main {
  min-width: 0;
}

.more-list {
  display: flex;
  flex-direction: column;
}

.more-list button {
  display: flex;
  justify-content: space-between;
  padding: 16px 0;
  border: none;
  border-bottom: 1px solid #eef2f7;
  background: transparent;
  color: #334155;
  text-align: left;
  cursor: pointer;
}

.more-list span {
  color: #5931b5;
}

@media (max-width: 1050px) {
  .profile-hero :deep(.el-card__body),
  .profile-grid { grid-template-columns: minmax(0, 1fr); }
  .quick-functions { grid-template-columns: repeat(3, minmax(0, 1fr)); }
}
@media (max-width: 560px) {
  .quick-functions { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .profile-risk-grid { gap: 8px; font-size: 14px; }
  .profile-risk-grid strong { font-size: 18px; }
  .info-list strong { overflow-wrap: anywhere; }
}
</style>
