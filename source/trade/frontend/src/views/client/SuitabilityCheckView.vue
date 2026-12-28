<template>
  <div class="client-flow-page" v-loading="loading">
    <div class="flow-title-row">
      <div>
        <h1>适当性检查</h1>
        <p>购买前请确认你的风险承受能力与所选组合风险等级匹配。</p>
      </div>
      <SourceTag source="/api/suitability-checks/check" />
    </div>

    <StepProcess :steps="['选择组合', '适当性检查', '协议签署', '确认买入']" :active="1" />

    <div class="flow-grid-2">
      <div class="client-flow-page">
        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>您的风险承受能力</span><el-button link type="primary" @click="$router.push('/client/risk-assessment')">重新测评</el-button></div></template>
          <div class="risk-panel">
            <div>
              <h2>{{ riskLabel(customer.riskLevel) }}</h2>
              <p>客户风险等级来自后端客户档案；如需更新，请先完成风险测评。</p>
            </div>
            <RiskLevelScale :value="customer.riskLevel" />
          </div>
        </el-card>

        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>所选产品 / 组合信息</span><SourceTag source="/api/portfolio-products/{id}" /></div></template>
          <div class="product-strip">
            <div class="product-strip__cover" />
            <div>
              <h2>{{ cleanText(product?.productName) || '请选择组合' }}</h2>
              <p>{{ cleanText(product?.description) || '组合说明待补充' }}</p>
              <div class="tag-row">
                <ProductRiskBadge :value="product?.riskLevel" />
                <StatusTag :value="product?.status" />
              </div>
            </div>
            <el-button type="primary" link @click="$router.push(`/portfolios/${productId}`)">查看详情</el-button>
          </div>
        </el-card>

        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>适当性匹配结果</span></div></template>
          <div v-if="checkResult?.passed" class="flow-success">
            <h3>匹配通过</h3>
            <p>您的风险承受能力等级 {{ riskLabel(checkResult.customerRiskLevel) }} 与产品风险等级 {{ riskLabel(checkResult.productRiskLevel) }} 匹配。完成后续核验和签约后方可提交申购。</p>
          </div>
          <div v-else-if="checkResult" class="flow-alert">
            <h3>暂不满足购买条件</h3>
            <p>{{ checkResult.blockingReasons?.[0] || '客户风险等级低于产品风险等级。' }}</p>
            <el-checkbox v-model="confirmedMismatch">我已知晓提示，确认后仍须符合产品风险要求</el-checkbox>
            <el-button class="confirm-btn" type="warning" :loading="checking" @click="runCheck(true)" :disabled="!confirmedMismatch">确认已知悉</el-button>
          </div>
          <EmptyState v-else description="尚未发起适当性检查" hint="请点击下方按钮执行后端适当性检查" />
        </el-card>

        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>重要提示</span></div></template>
          <ul class="notice-list">
            <li>投资有风险，产品历史业绩不代表未来表现。</li>
            <li>若您购买的产品风险等级高于自身风险承受能力，可能导致超过承受能力的损失。</li>
            <li>请确认自身风险承受能力与产品风险等级匹配后再做投资决策。</li>
          </ul>
        </el-card>

        <el-checkbox v-model="confirmedNotice">我已知晓并理解以上内容，确认我的风险承受能力与产品风险等级匹配</el-checkbox>
      </div>

      <div class="flow-side">
        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>购买摘要</span></div></template>
          <div class="summary-row"><span>选择组合</span><strong>{{ cleanText(product?.productName) || '-' }}</strong></div>
          <div class="summary-row"><span>客户风险</span><strong>{{ riskLabel(customer.riskLevel) }}</strong></div>
          <div class="summary-row"><span>产品风险</span><strong>{{ riskLabel(product?.riskLevel) }}</strong></div>
          <div class="summary-row"><span>检查结果</span><strong>{{ checkResult ? (checkResult.passed ? '通过' : '未通过') : '未检查' }}</strong></div>
        </el-card>
        <el-card class="flow-card" shadow="never">
          <template #header><div class="flow-card__header"><span>风险等级说明</span></div></template>
          <RiskLevelScale :value="customer.riskLevel" />
        </el-card>
      </div>
    </div>

    <div class="flow-actions">
      <el-button size="large" @click="$router.back()">上一步</el-button>
      <el-button size="large" :loading="checking" @click="runCheck(false)">执行适当性检查</el-button>
      <el-button size="large" type="primary" :disabled="!canContinue" @click="goAgreement">我已知晓，继续购买</el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import EmptyState from '@/components/common/EmptyState.vue'
import RiskLevelScale from '@/components/common/RiskLevelScale.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import StatusTag from '@/components/common/StatusTag.vue'
import StepProcess from '@/components/common/StepProcess.vue'
import ProductRiskBadge from '@/components/product/ProductRiskBadge.vue'
import { getClientProductDetail } from '@/api/portfolio'
import { runClientSuitabilityCheck } from '@/api/suitability'
import { cleanText } from '@/utils/format'
import { currentCustomerList } from '@/api/currentClient'
import { getQueryNumber, riskLabel } from '@/utils/clientFlow'
import type { Customer } from '@/types/customer'
import type { PortfolioProductDetail } from '@/types/portfolio'
import type { ClientSuitabilityCheckResponse } from '@/types/suitability'

const route = useRoute()
const router = useRouter()
const productId = computed(() => getQueryNumber(route.query.productId, 0))
const loading = ref(false)
const checking = ref(false)
const confirmedNotice = ref(false)
const confirmedMismatch = ref(false)
const customer = ref<Customer>({id:0})
const product = ref<PortfolioProductDetail | null>(null)
const checkResult = ref<ClientSuitabilityCheckResponse | null>(null)
const canContinue = computed(() => checkResult.value?.passed === true && confirmedNotice.value)

async function loadData() {
  if (!Number.isSafeInteger(productId.value)||productId.value<=0) { await router.replace('/portfolios'); return }
  loading.value = true
  try {
    customer.value = (await currentCustomerList()).data.records[0]
    const productRes = await getClientProductDetail(productId.value)
    product.value = productRes.data
  } finally {
    loading.value = false
  }
}

async function runCheck(forceConfirm: boolean) {
  checking.value = true
  try {
    const res = await runClientSuitabilityCheck({
      productId: productId.value,
      tradeScene: 'PURCHASE',
      customerConfirmed: forceConfirm && confirmedMismatch.value,
    })
    checkResult.value = res.data
    customer.value = {
      ...customer.value,
      riskLevel: res.data.customerRiskLevel || customer.value.riskLevel,
    }
  } finally {
    checking.value = false
  }
}

function goAgreement() {
  const routeCustomerId = getQueryNumber(route.query.customerId, 0)
  router.push({
    path: '/client/agreement-sign',
    query: routeCustomerId ? { productId: productId.value, customerId: routeCustomerId } : { productId: productId.value },
  })
}

onMounted(loadData)
</script>

<style scoped>
.risk-panel {
  display: grid;
  grid-template-columns: 260px 1fr;
  gap: 20px;
  align-items: center;
}

.risk-panel h2 {
  color: #211d32;
  font-size: 28px;
}

.tag-row {
  display: flex;
  gap: 8px;
  margin-top: 12px;
}

.notice-list {
  margin: 0;
  color: #64748b;
  line-height: 1.9;
}

.confirm-btn {
  margin-top: 12px;
}

@media (max-width: 1180px) {
  .risk-panel {
    grid-template-columns: 1fr;
  }
}
</style>
