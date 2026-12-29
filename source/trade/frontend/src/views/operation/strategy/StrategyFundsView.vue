<template>
  <div class="strategy-funds-page" v-loading="loading">
    <el-card class="operation-card funds-topbar" shadow="never">
      <div>
        <div class="page-back-heading">
          <PageBack @click="$router.push(`/operation/strategies/${strategyId}`)" />
          <h2>{{ cleanText(strategy?.strategyName) || '策略成分基金' }}</h2>
        </div>
        <p>{{ strategy?.strategyCode }} · {{ strategyTypeText(strategy?.strategyType) }} · {{ riskText(strategy?.riskLevel) }}</p>
      </div>
      <div class="funds-topbar__actions">
        <el-button :icon="CircleCheck" @click="runWeightValidation">校验权重</el-button>
        <el-button :icon="Lock" @click="runRiskValidation">风险复核</el-button>
        <el-button type="primary" :loading="saving" :icon="DocumentChecked" @click="saveFunds">保存基金配置</el-button>
      </div>
    </el-card>

    <div class="funds-grid">
      <el-card class="operation-card" shadow="never">
        <template #header>
          <div class="operation-card-header">
            <div>
              <div class="operation-card-title">成分基金</div>
              <div class="operation-card-subtitle">权重合计 {{ formatDecimal(totalWeight) }}%，基金数量 {{ holdings.length }} 只</div>
            </div>
            <el-button type="primary" :icon="Plus" @click="addHolding">添加基金</el-button>
          </div>
        </template>

        <el-table :data="holdings" stripe>
          <el-table-column label="基金名称" min-width="240">
            <template #default="{ row }">
              <el-select v-model="row.fundId" filterable placeholder="选择基金" @change="syncFund(row)">
                <el-option v-for="fund in funds" :key="fund.fundId" :label="`${cleanText(fund.fundName)} (${fund.fundCode})`" :value="fund.fundId" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="代码" width="120">
            <template #default="{ row }">{{ row.fundCode || '-' }}</template>
          </el-table-column>
          <el-table-column label="类型" width="110">
            <template #default="{ row }">{{ fundTypeText(row.fundType) || '-' }}</template>
          </el-table-column>
          <el-table-column label="风险" width="110">
            <template #default="{ row }"><el-tag :type="riskType(row.riskLevel)" effect="light">{{ riskText(row.riskLevel) }}</el-tag></template>
          </el-table-column>
          <el-table-column label="目标权重(%)" width="150">
            <template #default="{ row }">
              <el-input-number v-model="row.targetWeight" :min="0" :max="100" :precision="4" :step="1" controls-position="right" />
            </template>
          </el-table-column>
          <el-table-column label="角色" width="140">
            <template #default="{ row }">{{ strategyRoleTypeText(row.roleType) }}</template>
          </el-table-column>
          <el-table-column label="配置理由" min-width="220">
            <template #default="{ row }">
              <el-input v-model="row.selectionReason" maxlength="160" />
            </template>
          </el-table-column>
          <el-table-column label="评分" width="120">
            <template #default="{ row }">
              <el-input-number v-model="row.factorScore" :min="0" :max="100" :precision="2" :step="1" controls-position="right" />
            </template>
          </el-table-column>
          <el-table-column label="操作" width="90">
            <template #default="{ $index }"><el-button link type="danger" @click="holdings.splice($index, 1)">删除</el-button></template>
          </el-table-column>
        </el-table>
        <EmptyState v-if="holdings.length === 0" description="请添加成分基金" />

        <el-alert v-if="weightValidation" class="inline-alert" :type="weightValidation.valid ? 'success' : 'warning'" :closable="false">
          <template #title>权重校验{{ weightValidation.valid ? '通过' : '未通过' }}，合计 {{ validationTotal }}</template>
          <p v-for="item in weightMessages" :key="item">{{ item }}</p>
        </el-alert>
        <el-alert v-if="riskValidation" class="inline-alert" :type="alertStatusType(riskValidation.status)" :closable="false">
          <template #title>风险复核：{{ riskValidationStatusText(riskValidation.status) }}</template>
          <p>{{ riskValidation.fundRiskExposure || '基金风险暴露正常' }}</p>
          <p>{{ riskValidation.concentrationRisk || '集中度风险正常' }}</p>
          <p>{{ riskValidation.liquidityRisk || '流动性风险正常' }}</p>
          <p v-for="item in riskMessages" :key="item">{{ item }}</p>
        </el-alert>
      </el-card>

      <div class="funds-side">
        <ChartCard
          title="基金权重分布"
          :option="metricPieOption('基金权重', holdingPie, `${formatDecimal(totalWeight)}%`, compactPieLayout)"
          :empty="holdingPie.length === 0"
          height="340"
        />
        <ChartCard
          title="大类资产目标"
          :option="metricPieOption('大类资产', allocationPie, '100%', compactPieLayout)"
          :empty="allocationPie.length === 0"
          height="340"
        />
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { toRatioWeight } from '@/utils/productWeights'
import PageBack from '@/components/common/PageBack.vue'
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { CircleCheck, DocumentChecked, Lock, Plus } from '@element-plus/icons-vue'
import ChartCard from '@/components/chart/ChartCard.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import { getFunds } from '@/api/fund'
import { getStrategyAssetAllocation, getStrategyDetail, getStrategyFunds, saveStrategyFunds, validateStrategyRisk, validateStrategyWeights } from '@/api/strategy'
import type { ChartMetricItem } from '@/types/common'
import type { FundListItem } from '@/types/fund'
import type { Strategy, StrategyAssetAllocation, StrategyHolding, StrategyRiskValidation, StrategyWeightValidation } from '@/types/operation'
import { formatDecimal, assetTypeText, cleanText, filterDisplayRecords, fundTypeText, normalizeRatio, riskText, riskType, riskValidationStatusText, riskValidationStatusType, strategyRoleTypeText, strategyTypeText, toNumber } from '@/utils/format'
import { metricPieOption } from '@/utils/operationChart'

interface EditableHolding extends Omit<StrategyHolding, 'fundId' | 'targetWeight' | 'roleType' | 'selectionReason' | 'factorScore'> {
  fundId: number | null
  targetWeight: number
  roleType: string
  selectionReason: string
  factorScore?: number
}

const route = useRoute()
const loading = ref(false)
const saving = ref(false)
const strategy = ref<Strategy | null>(null)
const funds = ref<FundListItem[]>([])
const allocations = ref<StrategyAssetAllocation[]>([])
const holdings = ref<EditableHolding[]>([])
const weightValidation = ref<StrategyWeightValidation | null>(null)
const riskValidation = ref<StrategyRiskValidation | null>(null)
const strategyId = computed(() => Number(route.params.id))

const totalWeight = computed(() => holdings.value.reduce((sum, item) => sum + toNumber(item.targetWeight), 0))
const holdingPie = computed<ChartMetricItem[]>(() =>
  holdings.value
    .filter((item) => item.fundId && toNumber(item.targetWeight) > 0)
    .map((item) => ({ name: cleanText(item.fundName) || String(item.fundId), value: toNumber(item.targetWeight) })),
)
const allocationPie = computed<ChartMetricItem[]>(() =>
  allocations.value.map((item) => ({ name: assetTypeText(item.assetType), value: normalizeRatio(item.targetRatio) })),
)
const validationTotal = computed(() => `${formatDecimal(toNumber(weightValidation.value?.totalWeight, totalWeight.value))}%`)
const weightMessages = computed(() => [...(weightValidation.value?.errors || []), ...(weightValidation.value?.warnings || [])].map(displayValidationMessage))
const riskMessages = computed(() => [...(riskValidation.value?.blockedReasons || []), ...(riskValidation.value?.warnings || [])])
const compactPieLayout = {
  showLabel: false,
  radius: ['40%', '62%'] as [string, string],
  center: ['50%', '38%'] as [string, string],
  legendBottom: 0,
  legendWidth: '94%',
}

function displayValidationMessage(message: string) {
  return message
    .replace(/FIXED_INCOME/g, '固收类')
    .replace(/MONEY_MARKET/g, '货币现金类')
    .replace(/EQUITY/g, '权益类')
    .replace(/COMMODITY/g, '商品及另类')
    .replace(/OVERSEAS/g, '海外资产')
    .replace(/OTHER/g, '其他资产')
}

function alertStatusType(value?: string | null) {
  const type = riskValidationStatusType(value)
  return type === 'danger' ? 'error' : type
}

function toPayload(): StrategyHolding[] {
  return holdings.value
    .filter((item) => item.fundId)
    .map((item, index) => ({
      fundId: Number(item.fundId),
      targetWeight: toRatioWeight(toNumber(item.targetWeight)),
      lowerLimit: toRatioWeight(Math.max(0, toNumber(item.targetWeight) - 10)),
      upperLimit: toRatioWeight(Math.min(100, toNumber(item.targetWeight) + 10)),
      roleType: item.roleType || 'CORE',
      selectionReason: item.selectionReason || '策略成分基金配置',
      factorScore: item.factorScore ?? undefined,
      sortNo: index + 1,
    }))
}

function makeHolding(fund: FundListItem, weight: number, index: number): EditableHolding {
  return {
    fundId: fund.fundId,
    fundCode: fund.fundCode,
    fundName: fund.fundName,
    fundType: fund.fundType || '',
    riskLevel: fund.riskLevel || undefined,
    companyName: fund.companyName || '',
    targetWeight: weight,
    roleType: index < 2 ? 'CORE' : 'SATELLITE',
    selectionReason: '',
    factorScore: undefined,
    sortNo: index + 1,
  }
}

function syncFund(row: EditableHolding) {
  const fund = funds.value.find((item) => item.fundId === row.fundId)
  if (!fund) return
  row.fundCode = fund.fundCode
  row.fundName = fund.fundName
  row.fundType = fund.fundType || ''
  row.riskLevel = fund.riskLevel || undefined
  row.companyName = fund.companyName || ''
  row.factorScore = undefined
  row.selectionReason = ''
  weightValidation.value = null
  riskValidation.value = null
}

function addHolding() {
  const candidate = funds.value.find((fund) => !holdings.value.some((item) => item.fundId === fund.fundId))
  if (!candidate) {
    ElMessage.info('暂无可添加基金')
    return
  }
  const remaining = Math.max(0, Number((100 - totalWeight.value).toFixed(2)))
  holdings.value.push(makeHolding(candidate, remaining || 5, holdings.value.length))
}

async function runWeightValidation() {
  const res = await validateStrategyWeights({
    strategyId: strategyId.value,
    assetAllocations: allocations.value.map((item, index) => ({ ...item, sortNo: index + 1 })),
    holdings: toPayload(),
  })
  weightValidation.value = res.data
  if (res.data.valid) {
    ElMessage.success('权重校验通过')
    return true
  }
  ElMessage.warning('权重校验未通过')
  return false
}

async function runRiskValidation() {
  const res = await validateStrategyRisk({
    strategyType: strategy.value?.strategyType,
    riskLevel: strategy.value?.riskLevel,
    assetAllocations: allocations.value.map((item, index) => ({ ...item, sortNo: index + 1 })),
    holdings: toPayload(),
  })
  riskValidation.value = res.data
  if (res.data.status === 'BLOCKED') {
    ElMessage.error('风险复核阻断')
    return false
  }
  ElMessage.success('风险复核完成')
  return true
}

async function saveFunds() {
  if (holdings.value.length < 4 || holdings.value.length > 8) {
    ElMessage.warning('策略成分基金数量应保持在 4 到 8 只')
    return
  }
  const valid = weightValidation.value?.valid || await runWeightValidation()
  if (!valid) return
  saving.value = true
  try {
    await saveStrategyFunds(strategyId.value, toPayload())
    ElMessage.success('成分基金配置已保存')
    await loadPage()
  } finally {
    saving.value = false
  }
}

async function loadPage() {
  loading.value = true
  try {
    const [detailRes, holdingRes, allocationRes, fundRes] = await Promise.all([
      getStrategyDetail(strategyId.value),
      getStrategyFunds(strategyId.value),
      getStrategyAssetAllocation(strategyId.value),
      getFunds({ pageNo: 1, pageSize: 100 }),
    ])
    strategy.value = detailRes.data
    allocations.value = allocationRes.data || []
    funds.value = filterDisplayRecords(fundRes.data?.records || [], ['fundCode', 'fundName'])
    holdings.value = (holdingRes.data || []).map((item, index) => ({
      ...item,
      fundId: item.fundId || null,
      targetWeight: normalizeRatio(item.targetWeight),
      roleType: item.roleType || 'CORE',
      selectionReason: item.selectionReason || '策略成分基金配置',
      factorScore: item.factorScore ?? undefined,
      sortNo: index + 1,
    }))
  } finally {
    loading.value = false
  }
}

onMounted(loadPage)
</script>

<style scoped>
.strategy-funds-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.funds-topbar :deep(.el-card__body),
.funds-topbar__actions,
.operation-card-header {
  display: flex;
  align-items: center;
  gap: 12px;
}

.funds-topbar :deep(.el-card__body),
.operation-card-header {
  justify-content: space-between;
}

.funds-topbar h2 {
  margin: 0;
  color: #10243e;
  font-size: 22px;
}

.funds-topbar p,
.operation-card-subtitle {
  margin: 4px 0 0;
  color: #64748b;
  font-size: 13px;
}

.funds-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 360px;
  gap: 16px;
  align-items: start;
}

.funds-side {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.inline-alert {
  margin-top: 16px;
}

.inline-alert p {
  margin: 4px 0;
}

@media (max-width: 1280px) {
  .funds-grid {
    grid-template-columns: 1fr;
  }

  .funds-topbar :deep(.el-card__body),
  .operation-card-header {
    align-items: stretch;
    flex-direction: column;
  }
}
</style>
