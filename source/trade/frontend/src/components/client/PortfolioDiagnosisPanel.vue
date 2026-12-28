<template>
  <div class="diagnosis-panel">
    <div class="diagnosis-panel__header">
      <div>
        <strong>结构化组合诊断</strong>
        <span>数据统计时间：{{ formatDateTimeMinute(diagnosis.dataTime) }}</span>
      </div>
      <el-tag type="primary" effect="light">后端 Java 计算</el-tag>
    </div>

    <div class="metric-grid">
      <div v-for="item in accountMetrics" :key="item.label" class="metric-item">
        <span>{{ item.label }}</span>
        <strong :class="item.className">{{ item.value }}</strong>
      </div>
    </div>

    <section v-if="assetAllocation.length" class="diagnosis-section">
      <h4>资产配置</h4>
      <div class="allocation-list">
        <div v-for="item in assetAllocation" :key="item.category || 'unknown'" class="allocation-item">
          <div>
            <span>{{ assetTypeText(item.category) }}</span>
            <strong>{{ currencyText(item.marketValue) }}</strong>
          </div>
          <el-progress :percentage="progressValue(item.weight)" :stroke-width="8" />
          <em>{{ percentText(item.weight) }}</em>
        </div>
      </div>
    </section>

    <section class="diagnosis-section">
      <h4>集中度</h4>
      <div class="compact-grid">
        <div>
          <span>单一产品最高权重</span>
          <strong>{{ percentText(diagnosis.concentration?.maxSingleHoldingWeight) }}</strong>
        </div>
        <div>
          <span>前三大持仓集中度</span>
          <strong>{{ percentText(diagnosis.concentration?.topThreeHoldingWeight) }}</strong>
        </div>
      </div>
    </section>

    <section class="diagnosis-section">
      <h4>风险匹配</h4>
      <div class="risk-row">
        <el-tag :type="riskType(diagnosis.riskSummary?.customerRiskLevel)">{{ riskText(diagnosis.riskSummary?.customerRiskLevel) }}</el-tag>
        <span>客户风险等级</span>
        <el-tag :type="riskType(diagnosis.riskSummary?.portfolioRiskLevel)">{{ riskText(diagnosis.riskSummary?.portfolioRiskLevel) }}</el-tag>
        <span>组合风险等级</span>
        <el-tag :type="matchedType">{{ matchedText }}</el-tag>
      </div>
      <p class="muted">{{ diagnosis.riskSummary?.reason || '暂无风险匹配说明' }}</p>
    </section>

    <section v-if="holdings.length" class="diagnosis-section">
      <h4>主要持仓</h4>
      <div class="holding-table-wrap">
        <table class="holding-table">
          <thead>
            <tr>
              <th>产品名称</th>
              <th>类型</th>
              <th>风险</th>
              <th>市值</th>
              <th>权重</th>
              <th>浮动盈亏</th>
              <th>收益率</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="item in holdings" :key="item.productName || item.productType || 'holding'">
              <td>{{ item.productName || '暂无数据' }}</td>
              <td>{{ fundTypeText(item.productType) || '暂无数据' }}</td>
              <td>{{ riskText(item.productRiskLevel) }}</td>
              <td>{{ currencyText(item.marketValue) }}</td>
              <td>{{ percentText(item.weight) }}</td>
              <td :class="profitClass(item.floatingProfitLoss)">{{ currencyText(item.floatingProfitLoss) }}</td>
              <td :class="profitClass(item.returnRate)">{{ percentText(item.returnRate) }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <section v-if="warnings.length" class="diagnosis-section">
      <h4>风险提示</h4>
      <div class="warning-list">
        <el-alert
          v-for="item in warnings"
          :key="`${item.code || ''}-${item.message || ''}`"
          :title="item.message || '风险提示'"
          :type="alertType(item.level)"
          :closable="false"
          show-icon
        >
          <template #default>
            <span>{{ warningLevelText(item.level) }}</span>
          </template>
        </el-alert>
      </div>
    </section>

    <section v-if="dataQualityWarnings.length" class="diagnosis-section">
      <h4>数据质量提示</h4>
      <ul class="quality-list">
        <li v-for="item in dataQualityWarnings" :key="item">{{ item }}</li>
      </ul>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import {
  assetTypeText,
  formatDateTimeMinute,
  formatMoney,
  formatPercent,
  fundTypeText,
  riskText,
  riskType,
  toNumber,
  warningLevelText,
  warningLevelType,
} from '@/utils/format'
import type { PortfolioDiagnosisResponse } from '@/types/aiAdvisor'

const props = defineProps<{
  diagnosis: PortfolioDiagnosisResponse
}>()

const assetAllocation = computed(() => props.diagnosis.assetAllocation || [])
const holdings = computed(() => props.diagnosis.holdings || [])
const warnings = computed(() => props.diagnosis.warnings || [])
const dataQualityWarnings = computed(() => props.diagnosis.dataQualityWarnings || [])
const summary = computed(() => props.diagnosis.accountSummary || {})

const accountMetrics = computed(() => [
  { label: '总资产', value: currencyText(summary.value.totalAsset) },
  { label: '可用资金', value: currencyText(summary.value.availableCash) },
  { label: '持仓市值', value: currencyText(summary.value.positionMarketValue) },
  { label: '持仓数量', value: nullableText(summary.value.holdingCount) },
  { label: '浮动盈亏', value: currencyText(summary.value.totalFloatingProfitLoss), className: profitClass(summary.value.totalFloatingProfitLoss) },
  { label: '总收益率', value: percentText(summary.value.totalReturnRate), className: profitClass(summary.value.totalReturnRate) },
])

const matchedText = computed(() => {
  const matched = props.diagnosis.riskSummary?.matched
  if (matched === null || matched === undefined) return '暂无法判断'
  return matched ? '风险匹配' : '风险不匹配'
})

const matchedType = computed(() => {
  const matched = props.diagnosis.riskSummary?.matched
  if (matched === null || matched === undefined) return 'info'
  return matched ? 'success' : 'danger'
})

function nullableText(value?: number | string | null) {
  return value === null || value === undefined || value === '' ? '暂无数据' : String(value)
}

function currencyText(value?: number | string | null) {
  return value === null || value === undefined || value === '' ? '暂无数据' : `¥${formatMoney(value)}`
}

function percentText(value?: number | string | null) {
  return value === null || value === undefined || value === '' ? '暂无数据' : formatPercent(value)
}

function progressValue(value?: number | string | null) {
  if (value === null || value === undefined || value === '') return 0
  return Math.max(0, Math.min(100, toNumber(value)))
}

function profitClass(value?: number | string | null) {
  const numeric = toNumber(value, 0)
  if (numeric > 0) return 'is-positive'
  if (numeric < 0) return 'is-negative'
  return ''
}

function alertType(level?: string | null) {
  const type = warningLevelType(level)
  return type === 'danger' ? 'error' : type
}
</script>

<style scoped>
.diagnosis-panel {
  margin-top: 12px;
  padding: 16px;
  border: 1px solid #eee9fa;
  border-radius: 10px;
  background: #f8fbff;
}

.diagnosis-panel__header {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: flex-start;
}

.diagnosis-panel__header strong,
.diagnosis-panel__header span {
  display: block;
}

.diagnosis-panel__header span,
.muted,
.allocation-item em {
  color: #64748b;
  font-style: normal;
}

.metric-grid,
.compact-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
  margin-top: 16px;
}

.metric-item,
.compact-grid div {
  padding: 12px;
  border-radius: 8px;
  background: #fff;
}

.metric-item span,
.compact-grid span {
  display: block;
  color: #64748b;
  font-size: 12px;
}

.metric-item strong,
.compact-grid strong {
  display: block;
  margin-top: 8px;
  color: #211d32;
}

.diagnosis-section {
  margin-top: 16px;
}

.diagnosis-section h4 {
  margin: 0 0 12px;
  color: #211d32;
}

.allocation-list,
.warning-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.allocation-item {
  display: grid;
  grid-template-columns: minmax(120px, 1fr) minmax(120px, 2fr) 64px;
  gap: 12px;
  align-items: center;
}

.allocation-item div span,
.allocation-item div strong {
  display: block;
}

.risk-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
}

.holding-table-wrap {
  overflow-x: auto;
}

.holding-table {
  width: 100%;
  min-width: 760px;
  border-collapse: collapse;
  background: #fff;
}

.holding-table th,
.holding-table td {
  padding: 8px 12px;
  border-bottom: 1px solid #e6edf6;
  text-align: left;
  white-space: nowrap;
}

.holding-table th {
  color: #64748b;
  font-size: 12px;
  font-weight: 700;
}

.quality-list {
  margin: 0;
  padding-left: 18px;
  color: #64748b;
}

.is-positive {
  color: #dc2626 !important;
}

.is-negative {
  color: #16a34a !important;
}

@media (max-width: 768px) {
  .metric-grid,
  .compact-grid,
  .allocation-item {
    grid-template-columns: 1fr;
  }
}
</style>
