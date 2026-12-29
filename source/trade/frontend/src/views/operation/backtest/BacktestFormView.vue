<template>
  <div class="backtest-form-page" v-loading="loading" data-testid="backtest-form-page">
    <el-card class="operation-card form-shell" shadow="never">
      <template #header>
        <div class="operation-card-header">
          <div>
            <div class="page-back-heading"><PageBack @click="$router.push('/operation/strategy-backtests')" /><div class="operation-card-title">回测参数</div></div>
          </div>
          <el-tag effect="light" type="success">本地模拟基准</el-tag>
        </div>
      </template>

      <el-form ref="formRef" :model="form" :rules="rules" label-width="118px" class="form-grid">
        <el-form-item label="策略" prop="strategyId">
          <el-select v-model="form.strategyId" filterable @change="loadStrategyResources">
            <el-option v-for="item in strategies" :key="item.strategyId" :label="cleanText(item.strategyName) || item.strategyCode" :value="item.strategyId" />
          </el-select>
        </el-form-item>
        <el-form-item label="回测名称" prop="backtestName">
          <el-input v-model="form.backtestName" maxlength="60" />
        </el-form-item>
        <el-form-item label="回测区间" prop="dateRange">
          <el-date-picker v-model="form.dateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" />
        </el-form-item>
        <el-form-item label="初始资金" prop="initialAmount">
          <el-input-number v-model="form.initialAmount" :min="10000" :step="100000" controls-position="right" />
        </el-form-item>
        <el-form-item label="调仓周期" prop="rebalanceCycle">
          <el-select v-model="form.rebalanceCycle">
            <el-option label="不调仓" value="NONE" />
            <el-option label="每周" value="WEEKLY" />
            <el-option label="每月" value="MONTHLY" />
            <el-option label="每季度" value="QUARTERLY" />
            <el-option label="每半年" value="SEMI_ANNUAL" />
            <el-option label="每年" value="ANNUAL" />
          </el-select>
        </el-form-item>
        <el-form-item label="启用调仓">
          <el-switch v-model="form.enableRebalance" active-text="启用" inactive-text="关闭" />
        </el-form-item>
        <el-form-item label="买入费率">
          <el-input-number v-model="form.buyFeeRate" :min="0" :max="0.05" :step="0.0001" controls-position="right" />
        </el-form-item>
        <el-form-item label="卖出费率">
          <el-input-number v-model="form.sellFeeRate" :min="0" :max="0.05" :step="0.0001" controls-position="right" />
        </el-form-item>
        <el-form-item label="管理费率">
          <el-input-number v-model="form.managementFeeRate" :min="0" :max="0.05" :step="0.0001" controls-position="right" />
        </el-form-item>
        <el-form-item label="滑点假设">
          <el-input-number v-model="form.slippageRate" :min="0" :max="0.05" :step="0.0001" controls-position="right" />
        </el-form-item>
        <el-form-item label="无风险利率">
          <el-input-number v-model="form.riskFreeRate" :min="0" :max="0.1" :step="0.001" controls-position="right" />
        </el-form-item>
        <el-form-item label="比较基准">
          <el-select v-model="form.benchmarkType">
            <el-option label="不设基准" value="NONE" />
            <el-option label="股票及股票指数基金日等权" value="EQUITY_BENCHMARK" />
            <el-option label="全样本基金日等权" value="BALANCED_BENCHMARK" />
            <el-option label="债券基金日等权" value="BOND_BENCHMARK" />
            <el-option label="自定义基准（尚未接入）" disabled value="CUSTOM" />
          </el-select>
        </el-form-item>
        <el-form-item label="净值缺失">
          <el-select v-model="form.missingNavMethod">
            <el-option label="向前补齐" value="FORWARD_FILL" />
            <el-option label="跳过日期" value="SKIP_DATE" />
            <el-option label="排除基金" value="EXCLUDE_FUND" />
            <el-option label="终止任务" value="FAIL" />
          </el-select>
        </el-form-item>
        <el-form-item label="最小基金数">
          <el-input-number v-model="form.minFundCount" :min="1" :max="20" controls-position="right" />
        </el-form-item>
        <el-form-item label="初始建仓日">
          <el-select v-model="form.initialBuildDay">
            <el-option label="区间首日" value="START_DATE" />
            <el-option label="首个可用净值日" value="FIRST_AVAILABLE_NAV" />
          </el-select>
        </el-form-item>
        <el-form-item label="执行方式">
          <el-checkbox v-model="form.executeNow">创建后立即执行</el-checkbox>
        </el-form-item>
      </el-form>

      <div class="coverage" data-testid="coverage-check">
        <div>
          <span>成分基金</span>
          <strong>{{ holdings.length }} 只</strong>
        </div>
        <div>
          <span>权重合计</span>
          <strong>{{ ratioText(weightSum) }}</strong>
        </div>
        <div>
          <span>本地净值覆盖检查</span>
          <strong :class="coverage.valid ? 'positive' : 'negative'">{{ coverage.text }}</strong>
        </div>
      </div>

      <div class="actions">
        <el-button @click="checkCoverage">检查覆盖</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">创建回测</el-button>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { createBacktest } from '@/api/backtest'
import { getStrategies, getStrategyHoldings } from '@/api/strategy'
import type { BacktestCreatePayload, Strategy, StrategyHolding } from '@/types/operation'
import { cleanText, formatPercent, normalizeRatio, toNumber } from '@/utils/format'

interface BacktestFormState {
  strategyId?: number
  backtestName: string
  dateRange: [string, string]
  initialAmount: number
  benchmarkType: string
  rebalanceCycle: string
  enableRebalance: boolean
  buyFeeRate: number
  sellFeeRate: number
  managementFeeRate: number
  slippageRate: number
  riskFreeRate: number
  missingNavMethod: string
  minFundCount: number
  initialBuildDay: string
  executeNow: boolean
}

const route = useRoute()
const router = useRouter()
const formRef = ref<FormInstance>()
const loading = ref(false)
const submitting = ref(false)
const strategies = ref<Strategy[]>([])
const holdings = ref<StrategyHolding[]>([])

const form = reactive<BacktestFormState>({
  strategyId: undefined,
  backtestName: '策略历史净值回测',
  dateRange: ['2025-12-12', '2026-06-12'],
  initialAmount: 1000000,
  benchmarkType: 'BALANCED_BENCHMARK',
  rebalanceCycle: 'MONTHLY',
  enableRebalance: true,
  buyFeeRate: 0.001,
  sellFeeRate: 0.001,
  managementFeeRate: 0,
  slippageRate: 0.0005,
  riskFreeRate: 0.02,
  missingNavMethod: 'FORWARD_FILL',
  minFundCount: 2,
  initialBuildDay: 'START_DATE',
  executeNow: true,
})

const rules: FormRules = {
  strategyId: [{ required: true, message: '请选择策略', trigger: 'change' }],
  backtestName: [{ required: true, message: '请输入回测名称', trigger: 'blur' }],
  dateRange: [{ validator: validateDateRange, trigger: 'change' }],
  initialAmount: [{ required: true, type: 'number', min: 10000, message: '初始资金不能低于10000', trigger: 'change' }],
  rebalanceCycle: [{ required: true, message: '请选择调仓周期', trigger: 'change' }],
}

const weightSum = computed(() => holdings.value.reduce((sum, item) => sum + normalizeWeight(item.targetWeight), 0))
const coverage = computed(() => {
  const days = dateSpan()
  if (!form.strategyId) return { valid: false, text: '待选择策略' }
  if (holdings.value.length < form.minFundCount) return { valid: false, text: '基金数量不足' }
  if (Math.abs(weightSum.value - 1) > 0.02) return { valid: false, text: '权重需接近100%' }
  if (days < 30) return { valid: false, text: '区间过短' }
  return { valid: true, text: '通过' }
})

function validateDateRange(_rule: unknown, value: [string, string], callback: (error?: Error) => void) {
  if (!value?.[0] || !value?.[1]) {
    callback(new Error('请选择回测区间'))
    return
  }
  if (new Date(value[1]).getTime() < new Date(value[0]).getTime()) {
    callback(new Error('结束日期不能早于开始日期'))
    return
  }
  if (dateSpan() < 30) {
    callback(new Error('回测区间至少需要30天'))
    return
  }
  callback()
}

async function loadStrategies() {
  const res = await getStrategies({ pageNo: 1, pageSize: 50 })
  strategies.value = res.data?.records || []
  const routeId = Number(route.params.id)
  form.strategyId = Number.isFinite(routeId) && routeId > 0 ? routeId : strategies.value[0]?.strategyId
  await loadStrategyResources()
}

async function loadStrategyResources() {
  if (!form.strategyId) return
  const res = await getStrategyHoldings(form.strategyId)
  holdings.value = res.data || []
}

async function checkCoverage() {
  await formRef.value?.validateField(['strategyId', 'dateRange'])
  await loadStrategyResources()
  ElMessage[coverage.value.valid ? 'success' : 'warning'](`本地净值覆盖检查：${coverage.value.text}`)
}

async function submit() {
  if (!form.strategyId) return
  await formRef.value?.validate()
  if (!coverage.value.valid) {
    ElMessage.warning(`本地净值覆盖检查：${coverage.value.text}`)
    return
  }
  submitting.value = true
  try {
    const payload: BacktestCreatePayload = {
      backtestName: form.backtestName,
      startDate: form.dateRange[0],
      endDate: form.dateRange[1],
      initialAmount: form.initialAmount,
      benchmarkType: form.benchmarkType,
      rebalanceCycle: form.rebalanceCycle,
      enableRebalance: form.enableRebalance,
      buyFeeRate: form.buyFeeRate,
      sellFeeRate: form.sellFeeRate,
      managementFeeRate: form.managementFeeRate,
      slippageRate: form.slippageRate,
      riskFreeRate: form.riskFreeRate,
      missingNavMethod: form.missingNavMethod,
      minFundCount: form.minFundCount,
      initialBuildDay: form.initialBuildDay,
      executeNow: form.executeNow,
      description: '本回测使用数据库本地基金净值和本地模拟规则。',
    }
    const res = await createBacktest(form.strategyId, payload)
    ElMessage.success(form.executeNow ? '回测已创建并执行' : '回测任务已创建')
    await router.push(`/operation/backtests/${res.data.backtestId}`)
  } finally {
    submitting.value = false
  }
}

function dateSpan() {
  if (!form.dateRange?.[0] || !form.dateRange?.[1]) return 0
  return Math.floor((new Date(form.dateRange[1]).getTime() - new Date(form.dateRange[0]).getTime()) / 86400000)
}

function normalizeWeight(value?: number | string | null) {
  const numeric = toNumber(value)
  return Math.abs(numeric) > 1 ? numeric / 100 : numeric
}

function ratioText(value?: number | string | null) {
  return formatPercent(normalizeRatio(value))
}

onMounted(async () => {
  loading.value = true
  try {
    await loadStrategies()
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.backtest-form-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.form-shell {
  max-width: 1180px;
}

.form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  column-gap: 24px;
}

.form-grid :deep(.el-select),
.form-grid :deep(.el-date-editor),
.form-grid :deep(.el-input-number) {
  width: 100%;
}

.coverage {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
  margin-top: 8px;
  border: 1px solid #e7edf6;
  border-radius: 8px;
  overflow: hidden;
}

.coverage div {
  padding: 16px;
  background: #fff;
}

.coverage span,
.coverage strong {
  display: block;
}

.coverage span {
  color: #64748b;
  font-size: 12px;
}

.coverage strong {
  margin-top: 8px;
  color: #0f1f3a;
  font-size: 18px;
}

.actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  margin-top: 20px;
}

.positive {
  color: #047857 !important;
}

.negative {
  color: #c2410c !important;
}

@media (max-width: 1080px) {
  .form-grid,
  .coverage {
    grid-template-columns: 1fr;
  }
}
</style>
