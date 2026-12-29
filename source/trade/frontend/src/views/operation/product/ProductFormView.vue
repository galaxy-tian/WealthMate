<template>
  <div class="operation-page product-form-page" v-loading="loading">
    <el-card class="operation-card form-topbar" shadow="never">
      <div>
        <div class="page-back-heading">
          <PageBack @click="cancel" />
          <h2>{{ isEdit ? '组合产品编辑' : '组合产品创建' }}</h2>
        </div>
      </div>
      <div class="operation-actions">
        <el-button type="primary" plain :loading="saving" :icon="FolderChecked" @click="saveDraft(false)">保存草稿</el-button>
        <el-button type="primary" :loading="saving" :icon="DocumentChecked" @click="saveDraft(true)">提交审核</el-button>
      </div>
    </el-card>

    <p v-if="investmentLocked" class="operation-card-subtitle">
      该产品已绑定研究配权和回测，可修改产品说明并重新送审。若要更换策略、基金或权重，请从研究端提交新方案并重新回测。
    </p>
    <div class="product-form-grid">
      <div class="product-form-main">
        <el-card class="operation-card" shadow="never">
          <template #header><div class="operation-card-title">基础信息</div></template>
          <el-form ref="baseFormRef" :model="form" :rules="rules" label-position="top">
            <div class="form-grid">
              <el-form-item label="产品名称" prop="productName">
                <el-input v-model="form.productName" maxlength="128" show-word-limit placeholder="请输入产品名称" />
              </el-form-item>
              <el-form-item label="产品代码" prop="productCode">
                <el-input v-model="form.productCode" :disabled="investmentLocked" maxlength="64" show-word-limit placeholder="请输入产品代码" />
              </el-form-item>
              <el-form-item label="产品类型" prop="productType">
                <el-select v-model="form.productType" :disabled="investmentLocked" placeholder="请选择">
                  <el-option v-if="form.productType && !productTypeOptions.some(item => item.value === form.productType)"
                    :value="form.productType" :label="productTypeText(form.productType)" disabled />
                  <el-option v-for="item in productTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </el-form-item>
              <el-form-item label="组合管理人">
                <el-input v-model="metadata.managerName" placeholder="请输入组合管理人" />
              </el-form-item>
              <el-form-item label="风险等级" prop="riskLevel">
                <el-input v-if="investmentLocked" :model-value="riskText(form.riskLevel)" disabled />
                <el-segmented v-else v-model="form.riskLevel" :options="riskOptions" />
              </el-form-item>
              <el-form-item label="目标客户群体">
                <el-select v-model="metadata.targetCustomer" :disabled="investmentLocked" placeholder="请选择目标客户群体">
                  <el-option label="稳健保守客户" value="稳健保守客户" />
                  <el-option label="均衡配置客户" value="均衡配置客户" />
                  <el-option label="成长进取客户" value="成长进取客户" />
                </el-select>
              </el-form-item>
              <el-form-item label="业绩比较基准">
                <el-input v-model="metadata.benchmark" placeholder="请输入业绩比较基准" />
              </el-form-item>
              <el-form-item label="投资期限" prop="investPeriod">
                <el-select v-model="form.investPeriod" :disabled="investmentLocked" clearable placeholder="请选择">
                  <el-option label="短期" value="SHORT" />
                  <el-option label="中期" value="MID" />
                  <el-option label="长期" value="LONG" />
                </el-select>
              </el-form-item>
              <el-form-item label="关联策略" prop="strategyId">
                <el-select v-model="form.strategyId" :disabled="investmentLocked" clearable filterable placeholder="可选，未选择时按自主配置保存">
                  <el-option v-if="form.strategyId && !strategies.some(item => item.strategyId === form.strategyId)"
                    :value="form.strategyId" :label="detail?.strategyName || String(form.strategyId)" disabled />
                  <el-option v-for="item in strategies" :key="item.strategyId" :label="cleanText(item.strategyName) || String(item.strategyId)" :value="item.strategyId" />
                </el-select>
              </el-form-item>
              <el-form-item label="产品状态">
                <el-input :model-value="isEdit ? statusText(detail?.status) : '草稿'" disabled />
              </el-form-item>
              <el-form-item label="产品标签" class="form-grid__wide">
                <el-tag v-for="tag in metadata.tags" :key="tag" closable @close="removeTag(tag)">{{ tag }}</el-tag>
                <el-input v-if="tagInputVisible" ref="tagInputRef" v-model="tagInput" class="tag-input" size="small" @keyup.enter="confirmTag" @blur="confirmTag" />
                <el-button v-else size="small" plain @click="showTagInput">添加标签</el-button>
              </el-form-item>
              <el-form-item label="产品简介" prop="description" class="form-grid__wide">
                <el-input v-model="form.description" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="请输入产品简介" />
              </el-form-item>
            </div>
          </el-form>
        </el-card>

        <el-card class="operation-card" shadow="never">
          <template #header><div class="operation-card-title">投资策略与产品说明</div></template>
          <el-form label-position="top" class="form-grid" :model="metadata">
            <el-form-item label="投资策略说明">
              <el-input v-model="metadata.strategyDescription" type="textarea" :rows="4" maxlength="500" show-word-limit />
            </el-form-item>
            <el-form-item label="投资目标">
              <el-input v-model="metadata.investGoal" type="textarea" :rows="4" maxlength="500" show-word-limit />
            </el-form-item>
            <el-form-item label="配置逻辑说明">
              <el-input v-model="metadata.allocateLogic" type="textarea" :rows="4" maxlength="500" show-word-limit />
            </el-form-item>
            <el-form-item label="适合投资者画像">
              <el-input v-model="metadata.investorProfile" type="textarea" :rows="4" maxlength="500" show-word-limit />
            </el-form-item>
            <el-form-item label="再平衡频率">
              <el-input v-if="investmentLocked" model-value="买入持有" disabled />
              <el-select v-else v-model="metadata.rebalanceFrequency">
                <el-option label="月度" value="MONTHLY" />
                <el-option label="季度" value="QUARTERLY" />
                <el-option label="半年度" value="HALF_YEAR" />
              </el-select>
            </el-form-item>
          </el-form>
        </el-card>

        <el-card class="operation-card" shadow="never">
          <template #header>
            <div class="operation-card-header">
              <div>
                <div class="operation-card-title">成分基金配置</div>
              </div>
              <div class="operation-actions">
                <strong :class="weightValid ? 'operation-success' : 'operation-danger'">权重合计 {{ formatDecimal(weightTotal) }}%</strong>
                <el-button v-if="!investmentLocked" type="primary" :icon="Plus" @click="addHolding">添加成分基金</el-button>
              </div>
            </div>
          </template>
          <el-table :data="holdings" stripe>
            <el-table-column label="序号" width="70">
              <template #default="{ $index }">{{ $index + 1 }}</template>
            </el-table-column>
            <el-table-column label="基金名称" min-width="220">
              <template #default="{ row }">
                <el-select v-model="row.fundId" :disabled="investmentLocked" filterable placeholder="选择基金" @change="syncFund(row)">
                  <el-option v-for="fund in funds" :key="fund.fundId" :label="fund.fundCode ? `${cleanText(fund.fundName)} (${fund.fundCode})` : cleanText(fund.fundName)" :value="fund.fundId" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="基金代码" width="120">
              <template #default="{ row }">{{ row.fundCode || '-' }}</template>
            </el-table-column>
            <el-table-column label="类别" width="110">
              <template #default="{ row }">{{ cleanText(row.fundType) || '-' }}</template>
            </el-table-column>
            <el-table-column label="目标权重(%)" width="150">
              <template #default="{ row }">
                <el-input-number v-model="row.targetWeight" :disabled="investmentLocked" :min="0" :max="100" :precision="4" :step="1" controls-position="right" />
              </template>
            </el-table-column>
            <el-table-column label="风险等级" width="110">
              <template #default="{ row }"><el-tag :type="riskType(row.riskLevel)" effect="light">{{ riskText(row.riskLevel) }}</el-tag></template>
            </el-table-column>
            <el-table-column label="最近净值" width="110">
              <template #default="{ row }">{{ displayNav(row.fundId) }}</template>
            </el-table-column>
            <el-table-column v-if="!investmentLocked" label="操作" width="110">
              <template #default="{ $index }"><el-button link type="danger" @click="holdings.splice($index, 1)">删除</el-button></template>
            </el-table-column>
          </el-table>
          <EmptyState v-if="holdings.length === 0" description="请添加成分基金" />
        </el-card>

        <el-card class="operation-card" shadow="never">
          <template #header><div class="operation-card-title">交易规则</div></template>
          <p v-if="isEdit" class="operation-card-subtitle">费率和确认周期由规则管理维护，修改后须审核发布。</p>
          <div class="form-grid">
            <template v-if="!isEdit">
            <el-form-item label="最低申购金额（元）">
              <el-input-number v-model="ruleForm.minBuyAmount" :min="0" :precision="2" :step="100" />
            </el-form-item>
            <el-form-item label="最低追加金额（元）">
              <el-input-number v-model="ruleForm.minAppendAmount" :min="0" :precision="2" :step="100" />
            </el-form-item>
            <el-form-item label="最低赎回金额（元）">
              <el-input-number v-model="ruleForm.minRedeemAmount" :min="0" :precision="2" :step="100" />
            </el-form-item>
            <el-form-item label="锁定期（天）">
              <el-input-number v-model="ruleForm.lockPeriodDays" :min="0" :step="1" />
            </el-form-item>
            <el-form-item label="申购费率（%）">
              <el-input-number v-model="pricing.buyFeeRate" :min="0" :max="100" :precision="4" />
            </el-form-item>
            <el-form-item label="赎回费率（%）">
              <el-input-number v-model="pricing.redeemFeeRate" :min="0" :max="100" :precision="4" />
            </el-form-item>
            <el-form-item label="投顾年费率（%，按月计提）">
              <el-input-number v-model="pricing.advisoryFeeRate" :min="0" :max="100" :precision="4" />
            </el-form-item>
            <el-form-item label="申购确认天数（T+）">
              <el-input-number v-model="pricing.buyConfirmDays" :min="0" :max="30" :precision="0" />
            </el-form-item>
            <el-form-item label="赎回确认天数（T+）">
              <el-input-number v-model="pricing.redeemConfirmDays" :min="0" :max="30" :precision="0" />
            </el-form-item>
            <el-form-item label="费用规则说明" class="form-grid__wide">
              <el-input v-model="ruleForm.feeRule" type="textarea" maxlength="500" :rows="2" />
            </el-form-item>
            <el-form-item label="赎回规则说明" class="form-grid__wide">
              <el-input v-model="ruleForm.redeemRule" type="textarea" maxlength="500" :rows="2" />
            </el-form-item>
            </template>
            <el-form-item label="支持申购">
              <el-switch v-model="metadata.supportBuy" />
            </el-form-item>
            <el-form-item label="开放常规赎回（已有持仓保留退出权）">
              <el-switch v-model="metadata.supportRedeem" />
            </el-form-item>
          </div>
        </el-card>
      </div>

      <div class="product-form-side">
        <el-card class="operation-card" shadow="never">
          <template #header><div class="operation-card-title">产品配置摘要</div></template>
          <el-steps :active="flowStep" finish-status="success" align-center>
            <el-step title="草稿" />
            <el-step title="待审核" />
            <el-step title="审核通过" />
            <el-step title="已上架" />
          </el-steps>
          <div class="summary-list">
            <div><span>产品名称</span><strong>{{ cleanText(form.productName) || '-' }}</strong></div>
            <div><span>产品代码</span><strong>{{ sanitizeProductCode(form.productCode) || '-' }}</strong></div>
            <div><span>产品类型</span><strong>{{ productTypeText(form.productType) }}</strong></div>
            <div><span>风险等级</span><strong>{{ form.riskLevel || '-' }}</strong></div>
            <div><span>成分基金数量</span><strong>{{ holdings.length }} 只</strong></div>
            <div><span>目标权重合计</span><strong :class="weightValid ? 'operation-success' : 'operation-danger'">{{ formatDecimal(weightTotal) }}%</strong></div>
          </div>
        </el-card>

        <el-card class="operation-card weight-preview" shadow="never">
          <template #header><div class="operation-card-title">配置权重预览</div></template>
          <template v-if="holdingPie.length">
            <div class="weight-ring">
              <BaseChart :option="weightOption" height="208" />
              <strong>{{ formatDecimal(weightTotal) }}%</strong>
            </div>
            <ul class="weight-legend" aria-label="成分基金目标权重">
              <li v-for="(fund, index) in holdingPie" :key="index">
                <i :style="{ background: chartColors.palette[index % chartColors.palette.length] }" />
                <span>{{ fund.name }}</span>
                <strong>{{ formatDecimal(fund.value) }}%</strong>
              </li>
            </ul>
          </template>
          <el-empty v-else description="请添加成分基金并设置目标权重" :image-size="64" />
        </el-card>

        <el-card class="operation-card" shadow="never">
          <template #header>
            <div class="operation-card-header">
              <div class="operation-card-title">信息披露与审核信息</div>
            </div>
          </template>
          <div class="form-grid side-form">
            <el-form-item label="信息披露模板">
              <el-select v-model="metadata.disclosureTemplate">
                <el-option label="标准组合产品模板" value="STANDARD" />
                <el-option label="风险提示模板" value="RISK" />
              </el-select>
            </el-form-item>
            <el-form-item label="披露频率">
              <el-select v-model="metadata.disclosureFrequency">
                <el-option label="月度" value="MONTHLY" />
                <el-option label="季度" value="QUARTERLY" />
              </el-select>
            </el-form-item>
            <el-form-item label="审核人（预计）">
              <el-input v-model="metadata.reviewer" />
            </el-form-item>
            <el-form-item label="审批备注">
              <el-input v-model="metadata.approvalRemark" type="textarea" :rows="3" maxlength="200" show-word-limit />
            </el-form-item>
          </div>
        </el-card>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { DocumentChecked, FolderChecked, Plus } from '@element-plus/icons-vue'
import BaseChart from '@/components/chart/BaseChart.vue'
import { chartColors } from '@/utils/chartTheme'
import EmptyState from '@/components/common/EmptyState.vue'
import { formatDecimal, cleanText, riskText, riskType, sanitizeProductCode, statusText, toNumber } from '@/utils/format'
import { metricPieOption } from '@/utils/operationChart'
import { getAvailableProductStrategies, getPortfolioProductDetail, savePortfolioProductForm } from '@/api/portfolio'
import { toPercentWeight, toRatioWeight, weightUnits } from '@/utils/productWeights'
import { getFunds } from '@/api/fund'
import { collectPages } from '@/utils/searchPages'
import type { ChartMetricItem } from '@/types/common'
import type { FundListItem } from '@/types/fund'
import type { AvailableStrategy, PortfolioHolding, PortfolioProductDetail } from '@/types/portfolio'

interface EditableHolding extends Omit<PortfolioHolding, 'fundId' | 'targetWeight'> {
  fundId: number | null
  targetWeight: number
}

const route = useRoute()
const router = useRouter()
const baseFormRef = ref<FormInstance>()
const tagInputRef = ref<HTMLInputElement>()
const loading = ref(false)
const saving = ref(false)
const detail = ref<PortfolioProductDetail | null>(null)
const funds = ref<FundListItem[]>([])
const strategies = ref<AvailableStrategy[]>([])
const holdings = ref<EditableHolding[]>([])
const tagInputVisible = ref(false)
const tagInput = ref('')
const investmentLocked = computed(() => detail.value?.investmentLocked === true)

const isEdit = computed(() => route.name === 'operation-product-edit')
const routeProductId = computed(() => Number(route.params.id))
const totalUnits = computed(() => holdings.value.reduce((sum, item) => sum + weightUnits(toNumber(item.targetWeight)), 0))
const weightTotal = computed(() => totalUnits.value / 10000)
const weightValid = computed(() => totalUnits.value === 1_000_000)
const flowStep = computed(() => {
  const status = String(detail.value?.status || '').toUpperCase()
  if (status === 'LISTED' || status === 'SUSPENDED' || status === 'OFFLINE') return 4
  if (status === 'APPROVED') return 3
  if (status === 'SUBMITTED' || status === 'UNDER_REVIEW' || status === 'PENDING_APPROVAL') return 2
  return 1
})
const holdingPie = computed<ChartMetricItem[]>(() =>
  holdings.value
    .filter((item) => item.fundId && toNumber(item.targetWeight) > 0)
    .map((item) => ({ name: cleanText(item.fundName) || String(item.fundId), value: toNumber(item.targetWeight) })),
)

const weightOption = computed(() => metricPieOption('目标权重', holdingPie.value, undefined, {
  showLabel: false, showLegend: false, radius: ['60%', '84%'], center: ['50%', '50%'],
}))

const form = reactive({
  productName: '',
  productCode: '',
  productType: 'STRATEGY_PRODUCT',
  riskLevel: 'R3',
  investPeriod: 'LONG',
  strategyId: null as number | null,
  description: '',
})

const ruleForm = reactive({
  minBuyAmount: 1000,
  minAppendAmount: 1000,
  minRedeemAmount: 1000,
  lockPeriodDays: 0,
  feeRule: '',
  redeemRule: '',
  status: 'ACTIVE',
})

const pricing=reactive({
  buyFeeRate: undefined as number|undefined, redeemFeeRate: undefined as number|undefined,
  advisoryFeeRate: undefined as number|undefined, buyConfirmDays: 1, redeemConfirmDays: 3,
})
const metadata = reactive({
  managerName: '',
  targetCustomer: '',
  benchmark: '',
  tags: [] as string[],
  strategyDescription: '',
  investGoal: '',
  allocateLogic: '',
  investorProfile: '',
  rebalanceFrequency: 'QUARTERLY',
  supportBuy: true,
  supportRedeem: true,
  disclosureTemplate: 'STANDARD',
  disclosureFrequency: 'QUARTERLY',
  reviewer: '',
  approvalRemark: '',
})

const productTypeOptions = [
  { label: '策略型组合产品', value: 'STRATEGY_PRODUCT' },
  { label: '基金中基金产品', value: 'FOF_PRODUCT' },
  { label: '大类资产配置产品', value: 'ASSET_ALLOCATION_PRODUCT' },
  { label: '自主配置产品', value: 'CUSTOM_PRODUCT' },
]
const riskOptions = ['R1', 'R2', 'R3', 'R4', 'R5']
const rules: FormRules = {
  productName: [{ required: true, message: '请输入产品名称', trigger: 'blur' }],
  productCode: [{ required: true, message: '请输入产品代码', trigger: 'blur' }],
  productType: [{ required: true, message: '请选择产品类型', trigger: 'change' }],
  riskLevel: [{ required: true, message: '请选择风险等级', trigger: 'change' }],
  description: [{ required: true, message: '请输入产品简介', trigger: 'blur' }],
}

function productTypeText(value?: string | null) {
  const map: Record<string, string> = {
    AGGRESSIVE: '进取型',
    STABLE: '稳健型',
    BALANCED: '平衡型',
    INDEX: '指数型',
    STRATEGY_PRODUCT: '策略型组合产品',
    FOF_PRODUCT: '基金中基金产品',
    ASSET_ALLOCATION_PRODUCT: '大类资产配置产品',
    CUSTOM_PRODUCT: '自主配置产品',
  }
  return map[String(value || '').toUpperCase()] || value || '-'
}

function displayNav(fundId?: number) {
  const latest = funds.value.find(f => f.fundId === fundId)?.latestNav
  return latest == null ? '—' : Number(latest).toFixed(4)
}

function showTagInput() {
  tagInputVisible.value = true
  nextTick(() => tagInputRef.value?.focus?.())
}

function confirmTag() {
  const value = tagInput.value.trim()
  if (value && !metadata.tags.includes(value)) {
    metadata.tags.push(value)
  }
  tagInput.value = ''
  tagInputVisible.value = false
}

function removeTag(tag: string) {
  metadata.tags = metadata.tags.filter((item) => item !== tag)
}

function addHolding() {
  holdings.value.push({
    fundId: null,
    fundName: '',
    fundCode: '',
    fundType: '',
    riskLevel: undefined,
    targetWeight: Math.max(0, Number((100 - weightTotal.value).toFixed(4))),
    sortNo: holdings.value.length + 1,
  })
}

function syncFund(row: EditableHolding) {
  const fund = funds.value.find((item) => item.fundId === row.fundId)
  if (!fund) return
  row.fundCode = fund.fundCode
  row.fundName = fund.fundName
  row.fundType = fund.fundType || ''
  row.riskLevel = fund.riskLevel || undefined
}

function cancel() {
  if (isEdit.value && routeProductId.value) {
    router.push(`/operation/products/${routeProductId.value}`)
    return
  }
  router.push('/operation/products')
}

async function validateBeforeSave() {
  await baseFormRef.value?.validate()
  if(!isEdit.value && !Object.values(pricing).every(n=>typeof n==='number' && Number.isFinite(n))){
    ElMessage.warning('请填写费率和确认日，免收的费率请填 0')
    return false
  }
  if (holdings.value.length === 0) {
    ElMessage.warning('请至少添加一只成分基金')
    return false
  }
  if (holdings.value.some((item) => !item.fundId)) {
    ElMessage.warning('成分基金必须选择基金')
    return false
  }
  if (new Set(holdings.value.map(item => item.fundId)).size !== holdings.value.length) {
    ElMessage.warning('同一基金不能重复加入产品')
    return false
  }
  if (holdings.value.some(item => !(toNumber(item.targetWeight) > 0))) {
    ElMessage.warning('成分基金权重须大于 0')
    return false
  }
  if (!weightValid.value) {
    ElMessage.warning('目标权重合计必须为 100%')
    return false
  }
  return true
}

function productPayload() {
  return {
    productName: form.productName.trim(),
    productCode: form.productCode.trim(),
    productType: form.productType,
    riskLevel: form.riskLevel,
    investPeriod: form.investPeriod,
    strategyId: form.strategyId ? Number(form.strategyId) : null,
    description: form.description.trim(),
    suitableCustomer: metadata.targetCustomer.trim(),
    productTags: metadata.tags.join('、'),
    formMetadata: {...metadata, rebalanceFrequency: investmentLocked.value ? 'NONE' : metadata.rebalanceFrequency},
    initialRule: !isEdit.value ? rulePayload() : undefined,
  }
}

function holdingPayload() {
  return holdings.value.map((item, index) => ({
    fundId: Number(item.fundId),
    targetWeight: toRatioWeight(item.targetWeight),
    minWeight: item.minWeight ?? null,
    maxWeight: item.maxWeight ?? null,
    sortNo: index + 1,
  }))
}

function rulePayload() {
  return {
    minBuyAmount: toNumber(ruleForm.minBuyAmount),
    minAppendAmount: toNumber(ruleForm.minAppendAmount),
    minRedeemAmount: toNumber(ruleForm.minRedeemAmount),
    lockPeriodDays: toNumber(ruleForm.lockPeriodDays),
    buyFeeRate: Number(pricing.buyFeeRate)/100,
    redeemFeeRate: Number(pricing.redeemFeeRate)/100,
    advisoryFeeRate: Number(pricing.advisoryFeeRate)/100,
    buyConfirmDays: pricing.buyConfirmDays,
    redeemConfirmDays: pricing.redeemConfirmDays,
    feeRule: ruleForm.feeRule,
    redeemRule: ruleForm.redeemRule,
  }
}

async function saveDraft(submitAfterSave: boolean) {
  if (saving.value || loading.value || (isEdit.value && !detail.value)) return
  saving.value = true
  try {
    if (!await validateBeforeSave()) return
    const { data: { productId } } = await savePortfolioProductForm({
      productId: isEdit.value ? routeProductId.value : undefined,
      product: productPayload(),
      holdings: holdingPayload(),
      submit: submitAfterSave,
      opinion: metadata.approvalRemark || '运营端产品表单提交审核',
    })
    ElMessage.success(submitAfterSave ? '已保存并提交审核' : '产品草稿已保存')
    await router.push(`/operation/products/${productId}`)
  } finally {
    saving.value = false
  }
}

async function loadOptions() {
  const [fundRes, strategyRes] = await Promise.all([
    collectPages(pageNo => getFunds({ pageNo, pageSize: 100 })).catch(() => []),
    getAvailableProductStrategies().catch(() => null),
  ])
  funds.value = fundRes
  strategies.value = strategyRes?.data || []
}

async function loadEditData() {
  if (!isEdit.value || !routeProductId.value) return
  const detailRes = await getPortfolioProductDetail(routeProductId.value)
  detail.value = detailRes.data
  form.productName = cleanText(detailRes.data.productName) || ''
  form.productCode = detailRes.data.productCode || ''
  form.productType = detailRes.data.productType || 'BALANCED'
  form.riskLevel = detailRes.data.riskLevel || 'R3'
  form.investPeriod = detailRes.data.investPeriod || ''
  form.strategyId = detailRes.data.strategyId || null
  form.description = detailRes.data.description || ''
  metadata.targetCustomer=detailRes.data.suitableCustomer||''
  metadata.tags=(detailRes.data.productTags||'').split(/[,，、]/).filter(Boolean)
  if(detailRes.data.formMetadata)Object.assign(metadata,detailRes.data.formMetadata)
  holdings.value = (detailRes.data.holdings || []).map((item, index) => ({
    ...item,
    fundId: item.fundId || null,
    targetWeight: toPercentWeight(item.targetWeight),
    sortNo: item.sortNo || index + 1,
  }))
}

async function loadPage() {
  loading.value = true
  try {
    await loadOptions()
    await loadEditData()
  } finally {
    loading.value = false
  }
}

onMounted(loadPage)
</script>

<style scoped>
.form-topbar :deep(.el-card__body) {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.form-topbar h2 {
  margin: 0;
  color: #10243e;
  font-size: 22px;
}

.form-topbar p {
  margin: 8px 0 0;
  color: #64748b;
}

.product-form-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 360px;
  gap: 16px;
  align-items: start;
}

.product-form-main,
.product-form-side {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 2px 16px;
}

.form-grid__wide {
  grid-column: 1 / -1;
}

.form-grid :deep(.el-input-number) {
  width: 100%;
}

.tag-input {
  width: 110px;
  margin-left: 8px;
}

.form-grid__wide :deep(.el-tag) {
  margin-right: 8px;
}

.weight-ring { position: relative; }
.weight-ring strong {
  position: absolute;
  top: 50%;
  left: 50%;
  transform: translate(-50%, -50%);
  font-size: 18px;
  font-variant-numeric: tabular-nums;
  pointer-events: none;
}
.weight-legend {
  display: grid;
  gap: 12px;
  max-height: 196px;
  overflow: auto;
  padding: 16px 4px 0;
  margin: 0;
  border-top: 1px solid var(--zh-line);
  list-style: none;
  font-size: 13px;
}
.weight-legend li { display: grid; grid-template-columns: 9px minmax(0, 1fr) auto; align-items: center; gap: 8px; }
.weight-legend i { height: 9px; border-radius: 3px; }
.weight-legend span { overflow-wrap: anywhere; }
.weight-legend strong { font-variant-numeric: tabular-nums; }

.summary-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin-top: 20px;
}

.summary-list div {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 12px;
  border-bottom: 1px solid #edf2f8;
}

.summary-list span {
  color: #64748b;
}

.summary-list strong {
  color: #0f1f3a;
  text-align: right;
}

.side-form {
  grid-template-columns: 1fr;
}

@media (max-width: 1380px) {
  .product-form-grid {
    grid-template-columns: 1fr;
  }

  .form-topbar :deep(.el-card__body) {
    flex-direction: column;
    align-items: stretch;
  }
}

@media (max-width: 760px) {
  .form-grid {
    grid-template-columns: 1fr;
  }
}
</style>
