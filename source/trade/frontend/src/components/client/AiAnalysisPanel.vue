<template>
  <div class="analysis-panel">
    <div class="analysis-panel__header">
      <div>
        <strong>{{ title }}</strong>
        <span>数据时间：{{ formatDateTimeMinute(base.dataTime as string | null | undefined) }}</span>
      </div>
      <el-tag type="primary" effect="light">后端 Java 计算</el-tag>
    </div>

    <p v-if="base.summary" class="analysis-summary">{{ base.summary }}</p>

    <template v-if="scene === 'MARKET_ANALYSIS'">
      <div class="metric-grid">
        <Metric label="基金样本" :value="nullable(market.fundSampleCount)" />
        <Metric label="基金分类" :value="nullable(market.fundCategoryCount)" />
        <Metric label="近 1 月中位数" :value="percentText(market.return1mMedian)" :class-name="profitClass(market.return1mMedian)" />
        <Metric label="近 3 月中位数" :value="percentText(market.return3mMedian)" :class-name="profitClass(market.return3mMedian)" />
        <Metric label="上涨基金比例" :value="percentText(market.risingFundRatio)" />
        <Metric label="下跌基金比例" :value="percentText(market.fallingFundRatio)" />
      </div>
      <section class="analysis-section">
        <h4>样本覆盖</h4>
        <p>{{ market.dataCoverage || '数据暂不可用' }}</p>
        <p>{{ dateRange(market.dataStartDate, market.dataEndDate) }}</p>
      </section>
      <SignalList title="表现较强的基金类别" :items="market.strongCategories || []" />
      <SignalList title="风险较高的基金类别" :items="market.riskCategories || []" />
    </template>

    <template v-else-if="scene === 'FUND_DIAGNOSIS' || scene === 'FUND_SCREENING'">
      <div class="basic-strip">
        <span>{{ fund.fundCode || '数据暂不可用' }}</span>
        <strong>{{ fund.fundName || '数据暂不可用' }}</strong>
        <em>{{ fund.fundType || '数据暂不可用' }}</em>
      </div>
      <div class="metric-grid">
        <Metric label="近 1 月收益" :value="percentText(fund.return1m)" :class-name="profitClass(fund.return1m)" />
        <Metric label="近 3 月收益" :value="percentText(fund.return3m)" :class-name="profitClass(fund.return3m)" />
        <Metric label="近 6 月收益" :value="percentText(fund.return6m)" :class-name="profitClass(fund.return6m)" />
        <Metric label="近 1 年收益" :value="percentText(fund.return1y)" :class-name="profitClass(fund.return1y)" />
        <Metric label="年化波动率" :value="percentText(fund.annualizedVolatility)" />
        <Metric label="最大回撤" :value="percentText(fund.maxDrawdown)" :class-name="profitClass(fund.maxDrawdown)" />
        <Metric label="同类位置" :value="peerText" />
        <Metric label="持仓集中度" :value="percentText(fund.holdingConcentration)" />
      </div>
      <section class="analysis-section">
        <h4>基金基本信息</h4>
        <div class="info-grid">
          <span>基金公司：{{ fund.companyName || '数据暂不可用' }}</span>
          <span>基金经理：{{ (fund.managerNames || []).join('、') || '数据暂不可用' }}</span>
          <span>风险等级：{{ riskText(fund.currentRiskLevel) }}</span>
          <span>净值历史：{{ nullable(fund.navHistoryLength) }}</span>
        </div>
      </section>
      <TagLine title="缺失项" :items="fund.missingItems || []" />
    </template>

    <template v-else-if="scene === 'STRATEGY_ADVICE'">
      <el-alert
        v-if="strategy.status === 'NEEDS_RISK_ASSESSMENT'"
        title="需要先完成风险测评"
        type="warning"
        :closable="false"
        show-icon
      >
        <template #default>
          <el-button link type="primary" @click="$router.push('/client/risk-assessment')">去风险测评</el-button>
        </template>
      </el-alert>
      <div class="metric-grid">
        <Metric label="有效风险等级" :value="riskText(strategy.officialRiskLevel)" />
        <Metric label="测评状态" :value="statusText(strategy.riskAssessmentStatus)" />
      </div>
      <section class="analysis-section split-section">
        <div>
          <h4>当前配置</h4>
          <AllocationRows :items="strategy.currentAllocation || []" />
        </div>
        <div>
          <h4>建议配置区间</h4>
          <TargetRows :items="strategy.targetRanges || []" />
        </div>
      </section>
      <section v-if="(strategy.deviations || []).length" class="analysis-section">
        <h4>偏离情况</h4>
        <div class="deviation-list">
          <div v-for="item in strategy.deviations" :key="item.assetClass || 'asset'">
            <span>{{ item.assetClass }}</span>
            <strong>{{ deviationText(item.status) }}</strong>
            <em>{{ percentText(item.deviation) }}</em>
          </div>
        </div>
      </section>
      <TagLine title="风险约束" :items="strategy.constraints || []" />
    </template>

    <template v-else-if="scene === 'RISK_ASSESSMENT'">
      <div class="metric-grid">
        <Metric label="测评状态" :value="statusText(risk.assessmentStatus)" />
        <Metric label="正式风险等级" :value="riskText(risk.officialRiskLevel)" />
        <Metric label="组合风险" :value="riskText(risk.portfolioRiskLevel)" />
        <Metric label="匹配结论" :value="matchText(risk.matchResult)" :class-name="risk.matchResult === 'MISMATCHED' ? 'is-negative' : ''" />
      </div>
      <el-button
        v-if="risk.assessmentStatus !== 'VALID'"
        class="risk-action"
        type="primary"
        plain
        @click="$router.push('/client/risk-assessment')"
      >
        去风险测评
      </el-button>
      <section class="analysis-section">
        <h4>风险维度</h4>
        <div class="dimension-list">
          <div v-for="item in risk.dimensions || []" :key="item.name || 'dimension'">
            <span>{{ item.name }}</span>
            <strong>{{ item.level || '数据暂不可用' }}</strong>
            <em>{{ item.description || '数据暂不可用' }}</em>
          </div>
        </div>
      </section>
      <TagLine title="需要重新测评的原因" :items="risk.reassessmentReasons || []" />
    </template>

    <TagLine title="风险提示" :items="warnings" />
    <TagLine title="数据质量说明" :items="dataQualityWarnings" />
  </div>
</template>

<script setup lang="ts">
import { computed, defineComponent, h, PropType } from 'vue'
import { formatDate, formatDateTimeMinute, formatPercent, riskText } from '@/utils/format'
import type {
  AiAnalysisPayload,
  AiChatScene,
  AllocationDeviation,
  AllocationItem,
  CategorySignal,
  FundDiagnosisResult,
  MarketAnalysisResult,
  RiskAssessmentResult,
  StrategyAdviceResult,
  TargetRange,
} from '@/types/aiAdvisor'

const props = defineProps<{
  scene: AiChatScene
  payload: AiAnalysisPayload
}>()

const base = computed(() => props.payload as Record<string, unknown>)
const market = computed(() => props.payload as MarketAnalysisResult)
const fund = computed(() => props.payload as FundDiagnosisResult)
const strategy = computed(() => props.payload as StrategyAdviceResult)
const risk = computed(() => props.payload as RiskAssessmentResult)
const warnings = computed(() => (Array.isArray(base.value.warnings) ? (base.value.warnings as string[]) : []))
const dataQualityWarnings = computed(() =>
  Array.isArray(base.value.dataQualityWarnings) ? (base.value.dataQualityWarnings as string[]) : [],
)
const title = computed(() => {
  const map: Partial<Record<AiChatScene, string>> = {
    MARKET_ANALYSIS: '市场概览卡片',
    FUND_DIAGNOSIS: '基金诊断卡片',
    FUND_SCREENING: '基金诊断卡片',
    STRATEGY_ADVICE: '策略建议卡片',
    RISK_ASSESSMENT: '风险评估卡片',
  }
  return map[props.scene] || '结构化分析卡片'
})

const peerText = computed(() => {
  if (fund.value.peerRankingStatus === 'INSUFFICIENT_SAMPLE') return '样本不足'
  if (!fund.value.peerRank || !fund.value.peerSampleCount) return '数据暂不可用'
  return `${fund.value.peerRank}/${fund.value.peerSampleCount}，${percentText(fund.value.peerPercentile)}`
})

function nullable(value?: number | string | null) {
  return value === null || value === undefined || value === '' ? '数据暂不可用' : String(value)
}

function percentText(value?: number | string | null) {
  return value === null || value === undefined || value === '' ? '数据暂不可用' : formatPercent(value)
}

function profitClass(value?: number | string | null) {
  if (value === null || value === undefined || value === '') return ''
  const numeric = Number(value)
  if (!Number.isFinite(numeric)) return ''
  if (numeric > 0) return 'is-positive'
  if (numeric < 0) return 'is-negative'
  return ''
}

function dateRange(start?: string | null, end?: string | null) {
  if (!start && !end) return '数据暂不可用'
  return `${formatDate(start)} 至 ${formatDate(end)}`
}

function statusText(value?: string | null) {
  const map: Record<string, string> = {
    OK: '正常',
    VALID: '有效',
    EXPIRED: '已过期',
    NOT_ASSESSED: '未测评',
    INSUFFICIENT_DATA: '数据不足',
    NEEDS_RISK_ASSESSMENT: '需要风险测评',
  }
  return value ? map[value] || value : '数据暂不可用'
}

function deviationText(value?: string | null) {
  const map: Record<string, string> = {
    IN_RANGE: '区间内',
    BELOW_RANGE: '低于区间',
    ABOVE_RANGE: '高于区间',
  }
  return value ? map[value] || value : '数据暂不可用'
}

function matchText(value?: string | null) {
  const map: Record<string, string> = {
    MATCHED: '风险匹配',
    MISMATCHED: '风险不匹配',
    UNKNOWN: '暂无法判断',
  }
  return value ? map[value] || value : '数据暂不可用'
}

const Metric = defineComponent({
  props: {
    label: { type: String, required: true },
    value: { type: String, required: true },
    className: { type: String, default: '' },
  },
  setup(metricProps) {
    return () =>
      h('div', { class: 'metric-item' }, [
        h('span', metricProps.label),
        h('strong', { class: metricProps.className }, metricProps.value),
      ])
  },
})

const TagLine = defineComponent({
  props: {
    title: { type: String, required: true },
    items: { type: Array as PropType<string[]>, default: () => [] },
  },
  setup(tagProps) {
    return () =>
      tagProps.items.length
        ? h('section', { class: 'analysis-section' }, [
            h('h4', tagProps.title),
            h('div', { class: 'tag-line' }, tagProps.items.map((item) => h('span', item))),
          ])
        : null
  },
})

const SignalList = defineComponent({
  props: {
    title: { type: String, required: true },
    items: { type: Array as PropType<CategorySignal[]>, default: () => [] },
  },
  setup(signalProps) {
    return () =>
      signalProps.items.length
        ? h('section', { class: 'analysis-section' }, [
            h('h4', signalProps.title),
            h(
              'div',
              { class: 'signal-list' },
              signalProps.items.map((item) =>
                h('div', [
                  h('strong', item.category || '数据暂不可用'),
                  h('span', `样本 ${nullable(item.sampleCount)} | 1月 ${percentText(item.return1mMedian)} | 波动 ${percentText(item.volatilityMedian)}`),
                ]),
              ),
            ),
          ])
        : null
  },
})

const AllocationRows = defineComponent({
  props: { items: { type: Array as PropType<AllocationItem[]>, default: () => [] } },
  setup(rowProps) {
    return () =>
      h(
        'div',
        { class: 'row-list' },
        rowProps.items.length
          ? rowProps.items.map((item) => h('div', [h('span', item.assetClass || '数据暂不可用'), h('strong', percentText(item.weight))]))
          : [h('em', '数据暂不可用')],
      )
  },
})

const TargetRows = defineComponent({
  props: { items: { type: Array as PropType<TargetRange[]>, default: () => [] } },
  setup(rowProps) {
    return () =>
      h(
        'div',
        { class: 'row-list' },
        rowProps.items.length
          ? rowProps.items.map((item) =>
              h('div', [h('span', item.assetClass || '数据暂不可用'), h('strong', `${percentText(item.lower)} - ${percentText(item.upper)}`)]),
            )
          : [h('em', '数据暂不可用')],
      )
  },
})
</script>

<style scoped>
.analysis-panel {
  margin-top: 12px;
  padding: 16px;
  border: 1px solid #eee9fa;
  border-radius: 8px;
  background: #f8fbff;
}

.analysis-panel__header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.analysis-panel__header strong,
.analysis-panel__header span {
  display: block;
}

.analysis-panel__header span,
.analysis-summary,
.analysis-section p,
.deviation-list em,
.dimension-list em,
.row-list em {
  color: #64748b;
  font-style: normal;
}

.analysis-summary {
  margin: 12px 0 0;
  line-height: 1.7;
}

.metric-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-top: 16px;
}

.metric-item,
.signal-list div,
.row-list div,
.deviation-list div,
.dimension-list div,
.basic-strip,
.info-grid {
  border-radius: 8px;
  background: #fff;
}

.metric-item {
  padding: 12px;
}

.metric-item span {
  display: block;
  color: #64748b;
  font-size: 12px;
}

.metric-item strong {
  display: block;
  margin-top: 8px;
  color: #211d32;
}

.analysis-section {
  margin-top: 16px;
}

.analysis-section h4 {
  margin: 0 0 12px;
  color: #211d32;
}

.basic-strip {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
  margin-top: 16px;
  padding: 12px;
}

.basic-strip em {
  color: #64748b;
  font-style: normal;
}

.info-grid,
.split-section {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.info-grid {
  padding: 12px;
}

.signal-list,
.row-list,
.deviation-list,
.dimension-list,
.tag-line {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.signal-list div,
.row-list div,
.deviation-list div,
.dimension-list div {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding: 12px;
}

.dimension-list div {
  flex-direction: column;
}

.tag-line {
  flex-direction: row;
  flex-wrap: wrap;
}

.tag-line span {
  padding: 4px 8px;
  border-radius: 999px;
  background: #fff;
  color: #475569;
  font-size: 12px;
}

.risk-action {
  margin-top: 12px;
}

.is-positive {
  color: #dc2626 !important;
}

.is-negative {
  color: #16a34a !important;
}

@media (max-width: 900px) {
  .metric-grid,
  .info-grid,
  .split-section {
    grid-template-columns: 1fr;
  }
}
</style>
