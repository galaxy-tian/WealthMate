<template>
  <div class="client-flow-page" v-loading="loading">
    <div class="flow-title-row">
      <div>
        <h1>协议签署</h1>
        <p>请阅读并签署投顾服务相关协议，完成身份验证和电子签名后继续买入。</p>
      </div>
      <SourceTag source="/api/client/agreements + /api/client/identity-verification" />
    </div>

    <StepProcess :steps="['协议阅读', '身份验证', '电子签名', '签署完成']" :active="allSigned ? 3 : signStep" />

    <div class="flow-grid-2">
      <el-card class="flow-card" shadow="never">
        <template #header>
          <div class="flow-card__header">
            <span>待签署协议</span>
            <SourceTag source="/api/client/agreements/required" />
          </div>
        </template>
        <div class="agreement-layout">
          <div class="agreement-list">
            <button
              v-for="item in templates"
              :key="item.templateId"
              class="agreement-item"
              :class="{ active: item.templateId === selectedTemplate?.templateId }"
              @click="selectedTemplate = item"
            >
              <strong>{{ cleanText(item.templateName) || item.templateCode }}</strong>
              <span>{{ item.version || 'V1.0' }} | {{ agreementStatusText(item.status) }}</span>
            </button>
            <EmptyState v-if="!templates.length" description="暂无协议模板" />
          </div>
          <AgreementViewer :title="selectedTemplate?.templateName" :version="selectedTemplate?.version" :content="cleanTemplateContent">
            <template #extra>
              <el-tag v-if="selectedTemplate?.signed" type="success" effect="light">已签署</el-tag>
              <el-tag v-else type="warning" effect="light">待签署</el-tag>
            </template>
          </AgreementViewer>
        </div>
      </el-card>

      <div class="flow-side">
        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>安全保障</span></div></template>
          <p class="flow-muted">协议签署记录、身份验证记录和电子签名确认均由后端保存，当前页面不采集真实身份证、银行卡等敏感信息。</p>
          <div class="summary-row"><span>客户</span><strong>{{ customerName }}</strong></div>
          <div class="summary-row"><span>组合</span><strong>{{ productName }}</strong></div>
          <div class="summary-row"><span>身份验证</span><strong>{{ identityVerified ? '已完成' : '待验证' }}</strong></div>
          <div class="summary-row"><span>签署状态</span><strong>{{ allSigned ? '已签署' : '待签署' }}</strong></div>
        </el-card>
        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>签署进度</span></div></template>
          <el-steps direction="vertical" :active="allSigned ? 4 : signStep + 1">
            <el-step title="协议阅读" />
            <el-step title="身份验证" />
            <el-step title="电子签名" />
            <el-step title="签署完成" />
          </el-steps>
        </el-card>
      </div>
    </div>

    <el-checkbox v-model="agreed">我已完整阅读并同意以上协议内容</el-checkbox>

    <div class="flow-actions">
      <el-button size="large" @click="$router.back()">上一步</el-button>
      <el-button size="large" :loading="verifying" :disabled="!agreed || !selectedTemplate || identityVerified" @click="nextStep">下一步：身份验证</el-button>
      <el-button size="large" type="primary" :loading="signing" :disabled="!agreed || !selectedTemplate || !identityVerified || allSigned" @click="sign">确认签署</el-button>
      <el-button size="large" type="success" :disabled="!identityVerified || !allSigned" @click="goNext">继续开户 / 买入</el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import AgreementViewer from '@/components/common/AgreementViewer.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import StepProcess from '@/components/common/StepProcess.vue'
import { getClientIdentityVerificationStatus, getClientRequiredAgreements, signClientAgreement, verifyClientIdentity } from '@/api/agreement'
import { getClientProductDetail } from '@/api/portfolio'
import { agreementStatusText, cleanText } from '@/utils/format'
import { getQueryNumber } from '@/utils/clientFlow'
import type { ClientAgreementResponse } from '@/types/agreement'

const route = useRoute()
const router = useRouter()
const routeProductId = computed(() => getQueryNumber(route.query.productId, 0))
const routeCustomerId = computed(() => getQueryNumber(route.query.customerId, 0))
const loading = ref(false)
const signing = ref(false)
const verifying = ref(false)
const agreed = ref(false)
const signStep = ref(0)
const templates = ref<ClientAgreementResponse[]>([])
const selectedTemplate = ref<ClientAgreementResponse | null>(null)
const identityVerified = ref(false)
const customerName = ref('当前登录客户')
const productName = ref('投顾组合')
const productId = ref(routeProductId.value)

const allSigned = computed(() => templates.value.length > 0 && templates.value.every((item) => item.signed))
const cleanTemplateContent = computed(() => {
  const content = cleanText(selectedTemplate.value?.content)
  return content || '协议正文尚未加载，暂不可签署。'
})

async function refreshAgreements() {
  const agreementRes = await getClientRequiredAgreements(productId.value)
  templates.value = agreementRes.data || []
  selectedTemplate.value = templates.value.find((item) => !item.signed) || templates.value[0] || null
}

async function loadData() {
  if (!Number.isSafeInteger(productId.value)||productId.value<=0) { await router.replace('/portfolios'); return }
  loading.value = true
  try {
    productId.value = routeProductId.value
    const [productRes, identityRes] = await Promise.all([
      getClientProductDetail(productId.value),
      getClientIdentityVerificationStatus(productId.value, 'PURCHASE').catch(() => null),
    ])
    productName.value = cleanText(productRes.data?.productName) || productName.value
    identityVerified.value = Boolean(identityRes?.data?.verified)
    signStep.value = identityVerified.value ? 2 : 0
    await refreshAgreements()
    if (allSigned.value) {
      agreed.value = true
      signStep.value = 3
    }
  } finally {
    loading.value = false
  }
}

async function nextStep() {
  if (!productId.value) return
  verifying.value = true
  try {
    const res = await verifyClientIdentity({ productId: productId.value, tradeScene: 'PURCHASE' })
    identityVerified.value = Boolean(res.data?.verified)
    signStep.value = identityVerified.value ? 2 : signStep.value
    ElMessage.success('实训身份验证已完成')
  } finally {
    verifying.value = false
  }
}

async function sign() {
  if (!productId.value || !identityVerified.value) return
  signing.value = true
  try {
    const unsigned = templates.value.filter((item) => !item.signed && item.templateId)
    if (!unsigned.length || unsigned.some(item=>!item.content?.trim() || !item.version)) return ElMessage.warning('缺少协议正文或版本，请刷新')
    for (const item of unsigned) {
      const res = await signClientAgreement(item.templateId, {
        productId: productId.value,
        tradeScene: 'PURCHASE',
        version:item.version,
        confirmed: true,
      })
      const signedAt = res.data?.signedAt
      item.signed = true
      item.status = 'SIGNED'
      item.signedAt = signedAt
      if (selectedTemplate.value?.templateId === item.templateId) {
        selectedTemplate.value = { ...item }
      }
    }
    await refreshAgreements()
    signStep.value = 3
    agreed.value = true
    ElMessage.success('协议签署已完成')
  } finally {
    signing.value = false
  }
}

function goNext() {
  const query: Record<string, number> = { productId: productId.value }
  if (routeCustomerId.value) {
    query.customerId = routeCustomerId.value
  }
  router.push({ path: '/client/open-account', query })
}

onMounted(loadData)
</script>

<style scoped>
.agreement-layout {
  display: grid;
  grid-template-columns: 240px 1fr;
  gap: 16px;
}

.agreement-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.agreement-item {
  padding: 16px;
  border: 1px solid #dbe6f5;
  border-radius: 14px;
  background: #fff;
  text-align: left;
  cursor: pointer;
}

.agreement-item.active {
  border-color: #5931b5;
  background: rgba(37, 99, 235, 0.06);
}

.agreement-item strong,
.agreement-item span {
  display: block;
}

.agreement-item span {
  margin-top: 8px;
  color: #64748b;
  font-size: 12px;
}

@media (max-width: 1180px) {
  .agreement-layout {
    grid-template-columns: 1fr;
  }
}
</style>
