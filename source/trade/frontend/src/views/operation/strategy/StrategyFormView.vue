<template>
  <div class="strategy-form-page" v-loading="loading">
    <el-dialog v-model="importVisible" title="从研究组合导入 · 选择已配权方案" width="min(790px,95vw)">
      <el-table :data="schemes" empty-text="尚无已提交方案，请研究员先完成配权">
        <el-table-column label="组合 / 交接版本" min-width="180"><template #default="{row}">{{ row.packet.body.basket.name }} · {{ row.packet.digest.slice(0,10) }}</template></el-table-column>
        <el-table-column label="配权人" prop="operator" />
        <el-table-column label="因子" prop="packet.body.signal.factor.name" />
        <el-table-column label="观测日" prop="packet.body.signal.asOf" />
        <el-table-column label="操作" width="85"><template #default="{row}"><el-button link type="primary" @click="adopt(row)">导入</el-button></template></el-table-column>
      </el-table>
    </el-dialog>
    <p v-if="selectedSource">来源方案 {{ selectedSource.slice(0,12) }} · 修改权重后将另存为独立策略</p>
    <el-card class="operation-card form-topbar" shadow="never">
      <div>
        <div class="page-back-heading">
          <PageBack @click="cancel" />
          <h2>{{ isEdit ? '编辑策略' : '创建策略' }}</h2>
        </div>
      </div>
      <div class="form-topbar__actions">
        <el-button :loading="saving" :icon="FolderChecked" @click="saveStrategy('DRAFT')">保存草稿</el-button>
        <el-button type="primary" :loading="saving" :icon="DocumentChecked" @click="saveStrategy('ACTIVE')">保存并启用</el-button>
      </div>
    </el-card>

    <div class="strategy-form-grid">
      <div class="strategy-form-main">
        <el-card class="operation-card" shadow="never">
          <template #header><div class="operation-card-title">基础信息</div></template>
          <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
            <div class="form-grid">
              <el-form-item label="策略名称" prop="strategyName">
                <el-input v-model="form.strategyName" maxlength="128" show-word-limit placeholder="例如：稳健多资产配置策略" />
              </el-form-item>
              <el-form-item label="策略代码" prop="strategyCode">
                <el-input v-model="form.strategyCode" maxlength="64" show-word-limit placeholder="例如：ST2026901" />
              </el-form-item>
              <el-form-item label="策略类型" prop="strategyType">
                <el-select v-model="form.strategyType" @change="resetAllocationByType">
                  <el-option label="大类资产配置策略" value="ASSET_ALLOCATION" />
                  <el-option label="基金中基金策略" value="FOF" />
                </el-select>
              </el-form-item>
              <el-form-item label="风险等级" prop="riskLevel">
                <el-segmented v-model="form.riskLevel" :options="riskOptions" />
              </el-form-item>
              <el-form-item label="目标年化收益(%)" prop="targetReturn">
                <el-input-number v-model="form.targetReturn" :min="0" :max="30" :precision="2" :step="0.5" controls-position="right" />
              </el-form-item>
              <el-form-item label="最大回撤约束(%)" prop="maxDrawdownLimit">
                <el-input-number v-model="form.maxDrawdownLimit" :min="0" :max="40" :precision="2" :step="0.5" controls-position="right" />
              </el-form-item>
              <el-form-item label="投资期限" prop="investmentHorizon">
                <el-select v-model="form.investmentHorizon">
                  <el-option label="6个月以上" value="6个月以上" />
                  <el-option label="1年以上" value="1年以上" />
                  <el-option label="3年以上" value="3年以上" />
                </el-select>
              </el-form-item>
              <el-form-item label="适用客户" prop="applicableCustomer">
                <el-select v-model="form.applicableCustomer">
                  <el-option label="稳健配置客户" value="稳健配置客户" />
                  <el-option label="均衡增值客户" value="均衡增值客户" />
                  <el-option label="成长进取客户" value="成长进取客户" />
                </el-select>
              </el-form-item>
              <el-form-item label="投资目标" prop="investmentObjective" class="form-grid__wide">
                <el-input v-model="form.investmentObjective" type="textarea" :rows="2" maxlength="255" show-word-limit />
              </el-form-item>
              <el-form-item label="策略说明" prop="description" class="form-grid__wide">
                <el-input v-model="form.description" type="textarea" :rows="3" maxlength="500" show-word-limit />
              </el-form-item>
            </div>
          </el-form>
        </el-card>

        <el-card class="operation-card" shadow="never">
          <template #header>
            <div class="operation-card-header">
              <div>
                <div class="operation-card-title">大类资产配置</div>
              </div>
              <div class="operation-actions">
                <strong :class="assetValid ? 'operation-success' : 'operation-danger'">合计 {{ formatDecimal(assetTotal) }}%</strong>
                <el-button :icon="CircleCheck" @click="validateAllocation">校验大类比例</el-button>
                <el-button type="primary" :icon="Plus" @click="addAllocation">添加资产</el-button>
              </div>
            </div>
          </template>
          <el-table :data="assetAllocations" stripe>
            <el-table-column label="资产类别" min-width="180">
              <template #default="{ row }">
                <el-select v-model="row.assetType" placeholder="请选择">
                  <el-option v-for="item in assetOptions" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="目标比例(%)" width="150">
              <template #default="{ row }">
                <el-input-number v-model="row.targetRatio" :min="0" :max="100" :precision="4" :step="1" controls-position="right" />
              </template>
            </el-table-column>
            <el-table-column label="下限(%)" width="130">
              <template #default="{ row }">
                <el-input-number v-model="row.lowerLimit" :min="0" :max="100" :precision="2" :step="1" controls-position="right" />
              </template>
            </el-table-column>
            <el-table-column label="上限(%)" width="130">
              <template #default="{ row }">
                <el-input-number v-model="row.upperLimit" :min="0" :max="100" :precision="2" :step="1" controls-position="right" />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="90">
              <template #default="{ $index }"><el-button link type="danger" @click="assetAllocations.splice($index, 1)">删除</el-button></template>
            </el-table-column>
          </el-table>
          <el-alert v-if="allocationMessage" class="inline-alert" :type="assetValid ? 'success' : 'warning'" :closable="false" :title="allocationMessage" />
        </el-card>

        <el-card class="operation-card" shadow="never">
          <template #header>
            <div class="operation-card-header">
              <div>
                <div class="operation-card-title">成分基金管理</div>
              </div>
              <div class="operation-actions">
                <strong :class="holdingValid ? 'operation-success' : 'operation-danger'">合计 {{ formatDecimal(holdingTotal) }}%</strong>
                <el-button :icon="Collection" @click="importResearchBasket">从研究组合导入</el-button>
                <el-button type="primary" :icon="Plus" @click="addHolding">添加基金</el-button>
              </div>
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
              <template #default="{ row }">{{ assetOptions.find(a => a.value === row.fundType)?.label || fundTypeText(row.fundType) || '-' }}</template>
            </el-table-column>
            <el-table-column label="风险" width="110">
              <template #default="{ row }"><el-tag :type="riskType(row.riskLevel)" effect="light">{{ riskText(row.riskLevel) }}</el-tag></template>
            </el-table-column>
            <el-table-column label="权重(%)" width="140">
              <template #default="{ row }">
                <el-input-number v-model="row.targetWeight" :min="0" :max="100" :precision="4" :step="1" controls-position="right" />
              </template>
            </el-table-column>
            <el-table-column label="角色" width="150">
              <template #default="{ row }">
                <el-select v-model="row.roleType">
                  <el-option label="核心配置" value="CORE" />
                  <el-option label="卫星增强" value="SATELLITE" />
                  <el-option label="防御配置" value="DEFENSIVE" />
                  <el-option label="流动性管理" value="LIQUIDITY" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="筛选理由" min-width="220">
              <template #default="{ row }">
                <el-input v-model="row.selectionReason" maxlength="160" placeholder="配置理由" />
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

          <div class="validation-actions">
            <el-button type="primary" plain :icon="ScaleToOriginal" @click="runWeightValidation">校验基金权重</el-button>
            <el-button type="primary" plain :icon="Lock" @click="runRiskValidation">校验风险适配</el-button>
          </div>
          <el-alert v-if="weightValidation" class="inline-alert" :type="weightValidation.valid ? 'success' : 'warning'" :closable="false">
            <template #title>
              权重校验{{ weightValidation.valid ? '通过' : '未通过' }}，合计 {{ weightTotalText }}
            </template>
            <div v-if="weightMessages.length" class="alert-list">
              <p v-for="item in weightMessages" :key="item">{{ item }}</p>
            </div>
          </el-alert>
          <el-alert v-if="riskValidation" class="inline-alert" :type="alertStatusType(riskValidation.status)" :closable="false">
            <template #title>
              风险校验：{{ riskValidationStatusText(riskValidation.status) }}
            </template>
            <div class="alert-list">
              <p>{{ riskValidation.fundRiskExposure || '基金风险暴露正常' }}</p>
              <p>{{ riskValidation.concentrationRisk || '集中度风险正常' }}</p>
              <p>{{ riskValidation.liquidityRisk || '流动性风险正常' }}</p>
              <p v-for="item in riskMessages" :key="item">{{ item }}</p>
            </div>
          </el-alert>
        </el-card>
      </div>

      <div class="strategy-form-side">
        <el-card class="operation-card" shadow="never">
          <template #header><div class="operation-card-title">策略配置摘要</div></template>
          <el-steps :active="activeStep" finish-status="success" align-center>
            <el-step title="基础" />
            <el-step title="配置" />
            <el-step title="校验" />
            <el-step title="保存" />
          </el-steps>
          <div class="summary-list">
            <div><span>策略类型</span><strong>{{ strategyTypeText(form.strategyType) }}</strong></div>
            <div><span>风险等级</span><strong>{{ riskText(form.riskLevel) }}</strong></div>
            <div><span>大类比例</span><strong :class="assetValid ? 'operation-success' : 'operation-danger'">{{ formatDecimal(assetTotal) }}%</strong></div>
            <div><span>基金权重</span><strong :class="holdingValid ? 'operation-success' : 'operation-danger'">{{ formatDecimal(holdingTotal) }}%</strong></div>
            <div><span>成分基金</span><strong>{{ holdings.length }} 只</strong></div>
            <div><span>目标收益</span><strong>{{ formatDecimal(form.targetReturn) }}%</strong></div>
          </div>
        </el-card>

        <ChartCard
          title="大类资产配置"
          :option="metricPieOption('大类资产', allocationPie, `${formatDecimal(assetTotal)}%`)"
          :empty="allocationPie.length === 0"
          height="260"
        />

        <ChartCard
          title="成分基金权重"
          :option="metricPieOption('基金权重', holdingPie, `${formatDecimal(holdingTotal)}%`, { showLegend: false })"
          :empty="holdingPie.length === 0"
          height="260"
        />
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { toRatioWeight } from '@/utils/productWeights'
import PageBack from '@/components/common/PageBack.vue'
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { CircleCheck, Collection, DocumentChecked, FolderChecked, Lock, Plus, ScaleToOriginal } from '@element-plus/icons-vue'
import ChartCard from '@/components/chart/ChartCard.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import { createStrategy, getStrategyAssetAllocation, getStrategyDetail, getStrategyFunds, updateStrategy, validateStrategyRisk, validateStrategyWeights } from '@/api/strategy'
import type { ChartMetricItem } from '@/types/common'
import http from '@/api/http'
import type { FundListItem } from '@/types/fund'
import type { StrategyAssetAllocation, StrategyHolding, StrategyPayload, StrategyRiskValidation, StrategyWeightValidation } from '@/types/operation'
import { formatDecimal, assetTypeText, cleanText, fundTypeText, normalizeRatio, riskText, riskType, riskValidationStatusText, riskValidationStatusType, strategyTypeText, toNumber } from '@/utils/format'
import { metricPieOption } from '@/utils/operationChart'

interface EditableAllocation extends StrategyAssetAllocation {
  assetType: string
  targetRatio: number
  lowerLimit: number
  upperLimit: number
}

interface EditableHolding extends Omit<StrategyHolding, 'fundId' | 'targetWeight' | 'lowerLimit' | 'upperLimit' | 'roleType' | 'selectionReason' | 'factorScore'> {
  fundId: number | null
  targetWeight: number
  lowerLimit: number
  upperLimit: number
  roleType: string
  selectionReason: string
  factorScore?: number
}

const route = useRoute()
const router = useRouter()
const formRef = ref<FormInstance>()
const loading = ref(false)
const saving = ref(false)
const funds = ref<FundListItem[]>([])
type SignalItem = { code:string; ppm:number; score:number }
type Scheme = {packet:{digest:string;body:{basket:{name:string},signal:{asOf:string;factor:{name:string};grades:SignalItem[]}}};operator:string}
const schemes = ref<Scheme[]>([])
const importVisible = ref(false)
const selectedSource = ref('')
let importedName = '', importedDescription = ''
const assetAllocations = ref<EditableAllocation[]>([])
const holdings = ref<EditableHolding[]>([])
const allocationMessage = ref('')
const weightValidation = ref<StrategyWeightValidation | null>(null)
const riskValidation = ref<StrategyRiskValidation | null>(null)

const isEdit = computed(() => route.name === 'operation-strategy-edit')
const strategyId = computed(() => Number(route.params.id || 0))

const form = reactive({
  strategyName: '',
  strategyCode: '',
  strategyType: 'ASSET_ALLOCATION',
  riskLevel: 'MEDIUM',
  investmentObjective: '',
  investmentHorizon: '1年以上',
  targetReturn: 7.2,
  maxDrawdownLimit: 9.5,
  applicableCustomer: '',
  description: '',
})

const rules: FormRules = {
  strategyName: [{ required: true, message: '请输入策略名称', trigger: 'blur' }],
  strategyCode: [{ required: true, message: '请输入策略代码', trigger: 'blur' }],
  strategyType: [{ required: true, message: '请选择策略类型', trigger: 'change' }],
  riskLevel: [{ required: true, message: '请选择风险等级', trigger: 'change' }],
  investmentObjective: [{ required: true, message: '请输入投资目标', trigger: 'blur' }],
  description: [{ required: true, message: '请输入策略说明', trigger: 'blur' }],
}

const riskOptions = [
  { label: '低风险', value: 'LOW' },
  { label: '中低风险', value: 'MEDIUM_LOW' },
  { label: '中风险', value: 'MEDIUM' },
  { label: '中高风险', value: 'MEDIUM_HIGH' },
  { label: '高风险', value: 'HIGH' },
]

const assetOptions = [
  { label: '权益类', value: 'EQUITY' },
  { label: '固收类', value: 'FIXED_INCOME' },
  { label: '货币现金类', value: 'MONEY_MARKET' },
  { label: '商品及另类', value: 'COMMODITY' },
  { label: '海外资产', value: 'OVERSEAS' },
  { label: '其他资产', value: 'OTHER' },
]

const assetTotal = computed(() => assetAllocations.value.reduce((sum, item) => sum + toNumber(item.targetRatio), 0))
const holdingTotal = computed(() => holdings.value.reduce((sum, item) => sum + toNumber(item.targetWeight), 0))
const assetValid = computed(() => Math.abs(assetTotal.value - 100) < 0.01 && assetAllocations.value.length >= 2)
const holdingValid = computed(() => Math.abs(holdingTotal.value - 100) < 0.01 && holdings.value.length >= 4 && holdings.value.length <= 8)
const activeStep = computed(() => {
  if (riskValidation.value) return 4
  if (weightValidation.value) return 3
  if (assetValid.value && holdings.value.length) return 2
  return 1
})
const allocationPie = computed<ChartMetricItem[]>(() =>
  assetAllocations.value
    .filter((item) => toNumber(item.targetRatio) > 0)
    .map((item) => ({ name: assetTypeText(item.assetType), value: toNumber(item.targetRatio) })),
)
const holdingPie = computed<ChartMetricItem[]>(() =>
  holdings.value
    .filter((item) => item.fundId && toNumber(item.targetWeight) > 0)
    .map((item) => ({ name: cleanText(item.fundName) || String(item.fundId), value: toNumber(item.targetWeight) })),
)
const weightTotalText = computed(() => `${formatDecimal(toNumber(weightValidation.value?.totalWeight, holdingTotal.value))}%`)
const weightMessages = computed(() => [...(weightValidation.value?.errors || []), ...(weightValidation.value?.warnings || [])].map(displayValidationMessage))
const riskMessages = computed(() => [...(riskValidation.value?.blockedReasons || []), ...(riskValidation.value?.warnings || [])])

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

function nextStrategyCode() {
  const stamp = `${Date.now()}`.slice(-5)
  return `ST26${stamp}`
}

function resetAllocationByType() {
  // 切换策略类别只更新校验结果，保留已导入或手工配置的实际比例。
  allocationMessage.value = ''
  weightValidation.value = null
  riskValidation.value = null
}

function addAllocation() {
  const candidate = assetOptions.find((item) => !assetAllocations.value.some((row) => row.assetType === item.value))
  if (!candidate) {
    ElMessage.info('可选资产类别已全部添加')
    return
  }
  assetAllocations.value.push({
    assetType: candidate.value,
    targetRatio: 0,
    lowerLimit: 0,
    upperLimit: 100,
    sortNo: assetAllocations.value.length + 1,
  })
}

function validateAllocation() {
  const duplicated = new Set(assetAllocations.value.map((item) => item.assetType)).size !== assetAllocations.value.length
  const outOfRange = assetAllocations.value.some((item) => item.lowerLimit > item.targetRatio || item.targetRatio > item.upperLimit)
  if (duplicated) {
    allocationMessage.value = '资产类别不能重复'
    ElMessage.warning(allocationMessage.value)
    return false
  }
  if (outOfRange) {
    allocationMessage.value = '目标比例必须位于上下限范围内'
    ElMessage.warning(allocationMessage.value)
    return false
  }
  if (!assetValid.value) {
    allocationMessage.value = '大类资产比例合计必须为 100%，且不少于 2 类资产'
    ElMessage.warning(allocationMessage.value)
    return false
  }
  allocationMessage.value = '大类资产配置校验通过'
  ElMessage.success(allocationMessage.value)
  return true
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
    lowerLimit: Math.max(0, weight - 10),
    upperLimit: Math.min(100, weight + 10),
    roleType: index < 2 ? 'CORE' : index === 2 ? 'DEFENSIVE' : index === 3 ? 'SATELLITE' : 'LIQUIDITY',
    selectionReason: '',
    factorScore: undefined,
    sortNo: index + 1,
  }
}

function addHolding() {
  const candidate = funds.value.find((fund) => !holdings.value.some((item) => item.fundId === fund.fundId))
  if (!candidate) {
    ElMessage.info('暂无可添加基金')
    return
  }
  const remaining = Math.max(0, Number((100 - holdingTotal.value).toFixed(2)))
  holdings.value.push(makeHolding(candidate, remaining || 5, holdings.value.length))
  weightValidation.value = null
  riskValidation.value = null
}

function syncFund(row: EditableHolding) {
  const fund = funds.value.find((item) => item.fundId === row.fundId)
  if (!fund) return
  row.fundCode = fund.fundCode
  row.fundName = fund.fundName
  row.fundType = fund.fundType || ''
  row.riskLevel = fund.riskLevel || undefined
  row.companyName = fund.companyName || ''
  row.selectionReason = ''
  row.factorScore = undefined
  weightValidation.value = null
  riskValidation.value = null
}

async function importResearchBasket() {
  const result = await http.get<unknown, {data:{signals:Scheme[]}}>('/api/operation/handoff')
  schemes.value = result.data.signals
  importVisible.value = true
}
function adopt(scheme: Scheme) {
  const rows = scheme.packet.body.signal.grades
  const list: EditableHolding[] = []
  for (const g of rows) {
    const fund = funds.value.find(f => f.fundCode === g.code)
    if (!fund) return ElMessage.error('缺少基金 ' + g.code + '，请检查数据，原组合未更改')
    list.push({ ...makeHolding(fund, g.ppm / 10000, list.length), factorScore: g.score, selectionReason: '交接 ' + scheme.packet.digest })
  }
  if (!list.length || rows.reduce((a,b)=>a+b.ppm,0)!==1000000) return ElMessage.error('配权结果不完整')
  const byAsset = new Map<string,number>()
  let risk = 0
  list.forEach((fund,i) => {
    const type = fund.fundType || 'OTHER'
    byAsset.set(type, (byAsset.get(type) ?? 0) + rows[i].ppm)
    risk = Math.max(risk, Number(fund.riskLevel) || 0)
    fund.roleType = 'CORE'
    fund.lowerLimit = 0
    fund.upperLimit = 30
  })
  assetAllocations.value = Array.from(byAsset, ([assetType, ppm], index) => ({
    assetType, targetRatio: ppm / 10000, lowerLimit: 0, upperLimit: 100, sortNo: index + 1,
  }))
  if (!isEdit.value && (!form.strategyName || form.strategyName === importedName)) {
    importedName = scheme.packet.body.basket.name
    form.strategyName = importedName
  }
  if (!isEdit.value && riskOptions[risk - 1]) form.riskLevel = riskOptions[risk - 1].value
  if (!isEdit.value && (!form.description || form.description === importedDescription)) {
    importedDescription = scheme.packet.body.signal.factor.name + ' · ' + scheme.packet.body.signal.asOf + ' · ' + scheme.packet.digest.slice(0,12)
    form.description = importedDescription
  }
  allocationMessage.value = ''
  holdings.value = list
  selectedSource.value = scheme.packet.digest
  weightValidation.value = null
  riskValidation.value = null
  importVisible.value = false
  ElMessage.success('已按所选配权版本导入')
}

function allocationPayload(): StrategyAssetAllocation[] {
  return assetAllocations.value.map((item, index) => ({
    assetType: item.assetType,
    targetRatio: toRatioWeight(toNumber(item.targetRatio)),
    lowerLimit: toRatioWeight(toNumber(item.lowerLimit)),
    upperLimit: toRatioWeight(toNumber(item.upperLimit)),
    sortNo: index + 1,
  }))
}

function holdingPayload(): StrategyHolding[] {
  return holdings.value
    .filter((item) => item.fundId)
    .map((item, index) => ({
      fundId: Number(item.fundId),
      targetWeight: toRatioWeight(toNumber(item.targetWeight)),
      lowerLimit: toRatioWeight(toNumber(item.lowerLimit)),
      upperLimit: toRatioWeight(toNumber(item.upperLimit)),
      roleType: item.roleType,
      selectionReason: item.selectionReason,
      factorScore: item.factorScore ?? undefined,
      sortNo: index + 1,
    }))
}

async function runWeightValidation() {
  if (!holdings.value.length) {
    ElMessage.warning('请先添加成分基金')
    return false
  }
  const res = await validateStrategyWeights({
    strategyId: isEdit.value ? strategyId.value : undefined,
    assetAllocations: allocationPayload(),
    holdings: holdingPayload(),
  })
  weightValidation.value = res.data
  if (res.data.valid) {
    ElMessage.success('基金权重校验通过')
    return true
  }
  ElMessage.warning('基金权重校验未通过')
  return false
}

async function runRiskValidation() {
  if (!holdingValid.value) {
    ElMessage.warning('请先将成分基金权重调整为 100%，且数量保持在 4 到 8 只')
    return false
  }
  const res = await validateStrategyRisk({
    strategyType: form.strategyType,
    riskLevel: form.riskLevel,
    assetAllocations: allocationPayload(),
    holdings: holdingPayload(),
  })
  riskValidation.value = res.data
  if (res.data.status === 'BLOCKED') {
    ElMessage.error('风险校验阻断，请调整配置')
    return false
  }
  ElMessage.success('风险校验完成')
  return true
}

function payload(status: string): StrategyPayload {
  return {
    strategyCode: form.strategyCode.trim(),
    strategyName: form.strategyName.trim(),
    strategyType: form.strategyType,
    riskLevel: form.riskLevel,
    investmentObjective: form.investmentObjective.trim(),
    investmentHorizon: form.investmentHorizon,
    targetReturn: toRatioWeight(form.targetReturn),
    maxDrawdownLimit: toRatioWeight(form.maxDrawdownLimit),
    applicableCustomer: form.applicableCustomer,
    description: form.description.trim(),
    status,
    assetAllocations: allocationPayload(),
    holdings: holdingPayload(),
  }
}

async function saveStrategy(status: string) {
  await formRef.value?.validate()
  if (!validateAllocation()) return
  const weightOk = weightValidation.value?.valid || await runWeightValidation()
  if (!weightOk) return
  if (status === 'ACTIVE') {
    const riskOk = riskValidation.value?.status !== 'BLOCKED' && (riskValidation.value || await runRiskValidation())
    if (!riskOk || riskValidation.value?.status === 'BLOCKED') return
  }
  saving.value = true
  try {
    let id = strategyId.value
    if (isEdit.value && id) {
      await updateStrategy(id, payload(status))
    } else {
      const res = await createStrategy(payload(status))
      id = res.data.strategyId
    }
    ElMessage.success(status === 'ACTIVE' ? '策略已保存并启用' : '策略草稿已保存')
    await router.push(`/operation/strategies/${id}`)
  } finally {
    saving.value = false
  }
}

function cancel() {
  if (isEdit.value && strategyId.value) {
    router.push(`/operation/strategies/${strategyId.value}`)
    return
  }
  router.push('/operation/strategies')
}

async function loadOptions() {
  const result = await http.get<unknown, {data:{funds:Record<string,{id:number;name:string;risk:number;asset:string}>}}>('/api/operation/handoff')
  funds.value = Object.entries(result.data.funds).map(([fundCode,f])=>({ fundId:f.id, fundName:f.name, fundCode, fundType:f.asset, riskLevel:String(f.risk) } as unknown as FundListItem))
}

async function loadEditData() {
  if (!isEdit.value || !strategyId.value) return
  const [detailRes, allocationRes, holdingRes] = await Promise.all([
    getStrategyDetail(strategyId.value),
    getStrategyAssetAllocation(strategyId.value).catch(() => null),
    getStrategyFunds(strategyId.value).catch(() => null),
  ])
  const detail = detailRes.data
  form.strategyName = cleanText(detail.strategyName) || ''
  form.strategyCode = detail.strategyCode || ''
  form.strategyType = detail.strategyType || 'ASSET_ALLOCATION'
  form.riskLevel = detail.riskLevel || 'MEDIUM'
  form.investmentObjective = cleanText(detail.investmentObjective) || ''
  form.investmentHorizon = detail.investmentHorizon || '1年以上'
  form.targetReturn = Math.abs(normalizeRatio(detail.targetReturn ?? 0))
  form.maxDrawdownLimit = Math.abs(normalizeRatio(detail.maxDrawdownLimit ?? 0))
  form.applicableCustomer = cleanText(detail.applicableCustomer) || '稳健配置客户'
  form.description = cleanText(detail.description) || ''
  assetAllocations.value = (allocationRes?.data || detail.assetAllocations || []).map((item, index) => ({
    assetType: item.assetType || 'EQUITY',
    targetRatio: normalizeRatio(item.targetRatio),
    lowerLimit: normalizeRatio(item.lowerLimit),
    upperLimit: normalizeRatio(item.upperLimit || 1),
    sortNo: item.sortNo || index + 1,
  }))
  holdings.value = (holdingRes?.data || detail.holdings || []).map((item, index) => ({
    fundId: item.fundId || null,
    fundCode: item.fundCode,
    fundName: item.fundName,
    fundType: item.fundType,
    riskLevel: item.riskLevel,
    companyName: item.companyName,
    targetWeight: normalizeRatio(item.targetWeight),
    lowerLimit: normalizeRatio(item.lowerLimit),
    upperLimit: normalizeRatio(item.upperLimit || 0.3),
    roleType: item.roleType || 'CORE',
    selectionReason: item.selectionReason || '策略成分基金配置',
    factorScore: item.factorScore ?? undefined,
    sortNo: index + 1,
  }))
}

async function loadPage() {
  loading.value = true
  try {
    form.strategyCode = nextStrategyCode()
    await loadOptions()
    await loadEditData()

  } finally {
    loading.value = false
  }
}

onMounted(loadPage)
</script>

<style scoped>
.strategy-form-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.form-topbar :deep(.el-card__body),
.form-topbar__actions,
.operation-card-header,
.operation-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.form-topbar :deep(.el-card__body),
.operation-card-header {
  justify-content: space-between;
}

.form-topbar h2 {
  margin: 0;
  color: #10243e;
  font-size: 22px;
}

.strategy-form-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 360px;
  gap: 16px;
  align-items: start;
}

.strategy-form-main,
.strategy-form-side {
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

.form-grid :deep(.el-input-number),
.form-grid :deep(.el-select) {
  width: 100%;
}

.inline-alert {
  margin-top: 16px;
}

.validation-actions {
  display: flex;
  gap: 12px;
  margin-top: 16px;
}

.alert-list p {
  margin: 4px 0;
}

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
  color: #10243e;
  text-align: right;
}

@media (max-width: 1380px) {
  .strategy-form-grid {
    grid-template-columns: 1fr;
  }

  .form-topbar :deep(.el-card__body),
  .operation-card-header {
    align-items: stretch;
    flex-direction: column;
  }
}

@media (max-width: 760px) {
  .form-grid {
    grid-template-columns: 1fr;
  }
}
</style>
