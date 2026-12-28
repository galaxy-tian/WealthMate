<template>
  <div class="operation-page product-detail-page" v-loading="loading">
    <el-card class="operation-card product-hero" shadow="never">
      <div class="product-hero__main">
        <PageBack @click="$router.push('/operation/products')" />
        <div>
          <div class="product-hero__title">
            <h2>{{ cleanText(detail?.productName) || '组合产品详情' }}</h2>
            <StatusTag :value="detail?.status" />
            <el-tag :type="riskType(detail?.riskLevel)" effect="light">{{ riskText(detail?.riskLevel) }}</el-tag>
          </div>
          <p>{{ detail?.productCode || '-' }}</p>
          <div class="product-hero__meta">
            <span>产品类型：{{ productTypeText(detail?.productType) }}</span>
            <span>策略：{{ cleanText(detail?.strategyName) || `策略 ${detail?.strategyId || '-'}` }}</span>
            <span>管理人：运营管理员</span>
            <span>成立日期：{{ formatDate(detail?.createdAt) }}</span>
            <span>目标客户：{{ detail?.formMetadata?.targetCustomer || detail?.suitableCustomer || '未设置' }}</span>
          </div>
        </div>
      </div>
      <div class="operation-actions">
        <el-button type="primary" plain :icon="PieChart" @click="router.push(`/operation/products/${productId}/holdings`)">成分基金管理</el-button>
        <el-button type="primary" plain :icon="Coin" @click="router.push(`/operation/products/${productId}/rules`)">交易规则管理</el-button>
        <el-button type="primary" plain :icon="TrendCharts" @click="router.push(`/operation/products/${productId}/performance`)">收益表现</el-button>
        <el-button type="primary" plain :icon="DocumentChecked" @click="router.push('/operation/products/approvals')">审核 / 上架管理</el-button>
        <el-button type="primary" plain :icon="Document" @click="router.push(`/operation/products/disclosures?productId=${productId}`)">信息披露管理</el-button>
        <el-button type="primary" :icon="EditPen" @click="router.push(`/operation/products/${productId}/edit`)">编辑产品</el-button>
        <el-button v-if="['SUBMITTED','PENDING_APPROVAL','UNDER_REVIEW'].includes(detail?.status || '')" :disabled="loading" @click="withdrawAudit">撤回送审</el-button>
        <el-button v-if="['DRAFT','REJECTED'].includes(detail?.status || '')" type="primary" plain :icon="DocumentChecked" @click="submitApproval">提交审核</el-button>
        <el-button :icon="Upload" @click="listProduct">上架产品</el-button>
        <el-button :icon="SwitchButton" @click="suspendProduct">暂停产品</el-button>
        <el-button :disabled="loading || !detail" @click="exportDetails">导出产品详情</el-button>
      </div>
    </el-card>

    <el-row :gutter="14" class="operation-row">
      <el-col v-for="card in metricCards" :key="card.title" :xl="4" :lg="8" :md="8" :sm="12" :xs="24">
        <OperationMetricCard v-bind="card" />
      </el-col>
    </el-row>

    <div class="product-detail-grid">
      <div class="product-detail-main">
        <ChartCard
          title="净值走势"
          source="/api/portfolio-products/{id}/charts"
          :option="navReturnOption"
          :empty="!hasChartData"
          empty-text="暂无收益表现数据"
          height="320"
        />

        <el-card class="operation-card product-tabs-card" shadow="never">
          <el-tabs v-model="activeTab">
            <el-tab-pane label="基础信息" name="base">
              <div class="product-info-grid">
                <div>
                  <h3>产品简介</h3>
                  <p>组合管理人　{{ detail?.formMetadata?.managerName || '未设置' }}</p>
                  <p>业绩基准　{{ detail?.formMetadata?.benchmark || '未设置' }}</p>
                  <p>标签　{{ detail?.formMetadata?.tags?.join('、') || detail?.productTags || '未设置' }}</p>
                  <p>投资目标　{{ detail?.formMetadata?.investGoal || '未设置' }}</p>
                  <p>披露频率　{{ detail?.formMetadata?.disclosureFrequency || '未设置' }}</p>
                  <p>{{ cleanText(detail?.description) || '暂无产品简介' }}</p>
                </div>
                <div>
                  <h3>投资策略</h3>
                  <p>{{ cleanText(detail?.strategyName) || '暂无策略摘要' }}</p>
                </div>
                <div>
                  <h3>风险说明</h3>
                  <p>{{ riskText(detail?.riskLevel) }}，请以适当性检查和产品风险规则为准。</p>
                </div>
              </div>
            </el-tab-pane>

            <el-tab-pane label="成分基金摘要" name="holdings">
              <el-table :data="holdings" stripe>
                <el-table-column label="基金名称" min-width="180">
                  <template #default="{ row }">{{ cleanText(row.fundName) || row.fundId || '-' }}</template>
                </el-table-column>
                <el-table-column label="基金代码" prop="fundCode" width="120" />
                <el-table-column label="类别" width="110">
                  <template #default="{ row }">{{ fundTypeText(row.fundType) || '-' }}</template>
                </el-table-column>
                <el-table-column label="权重" width="110">
                  <template #default="{ row }">{{ numberPercent(row.targetWeight) }}</template>
                </el-table-column>
                <el-table-column label="风险等级" width="105">
                  <template #default="{ row }"><el-tag :type="riskType(row.riskLevel)" effect="light">{{ riskText(row.riskLevel) }}</el-tag></template>
                </el-table-column>
                <el-table-column label="最新净值" width="120">
                  <template #default>-</template>
                </el-table-column>
              </el-table>
              <EmptyState v-if="holdings.length === 0" description="暂无成分基金" />
            </el-tab-pane>

            <el-tab-pane label="交易规则摘要" name="rule">
              <div v-if="rule" class="operation-detail-grid rule-grid">
                <div class="operation-detail-item"><span>最低申购金额</span><strong>{{ formatMoney(rule.minBuyAmount) }} 元</strong></div>
                <div class="operation-detail-item"><span>最低追加金额</span><strong>{{ formatMoney(rule.minAppendAmount) }} 元</strong></div>
                <div class="operation-detail-item"><span>最低赎回金额</span><strong>{{ formatMoney(rule.minRedeemAmount) }} 元</strong></div>
                <div class="operation-detail-item"><span>锁定期</span><strong>{{ rule.lockPeriodDays ?? 0 }} 天</strong></div>
                <div class="operation-detail-item"><span>费用规则</span><strong>{{ rule.feeRule || '未配置' }}</strong></div>
                <div class="operation-detail-item"><span>赎回规则</span><strong>{{ rule.redeemRule || '未配置' }}</strong></div>
                <div class="operation-detail-item"><span>规则状态</span><strong>{{ statusText(rule.status) }}</strong></div>
                <div class="operation-detail-item"><span>更新时间</span><strong>{{ formatDate(rule.updatedAt || rule.createdAt) }}</strong></div>
              </div>
              <EmptyState v-else description="暂无交易规则" />
            </el-tab-pane>

            <el-tab-pane label="收益表现摘要" name="performance">
              <div class="performance-grid">
                <ChartCard
                  title="收益曲线"
                  source="/api/product-performance"
                  :option="trendLineOption('累计收益', returnLine)"
                  :empty="returnLine.length === 0"
                  height="260"
                />
                <el-card class="operation-card" shadow="never">
                  <template #header><div class="operation-card-title">收益与风险指标</div></template>
                  <div class="operation-detail-grid performance-metrics">
                    <div class="operation-detail-item"><span>近 1 月收益</span><strong>{{ ratioPercent(summary?.return1m) }}</strong></div>
                    <div class="operation-detail-item"><span>近 1 年收益</span><strong>{{ ratioPercent(summary?.return1y) }}</strong></div>
                    <div class="operation-detail-item"><span>成立以来收益</span><strong>{{ ratioPercent(summary?.returnSinceInception) }}</strong></div>
                    <div class="operation-detail-item"><span>年化波动</span><strong>{{ ratioPercent(summary?.volatility) }}</strong></div>
                    <div class="operation-detail-item"><span>最大回撤</span><strong>{{ ratioPercent(summary?.maxDrawdown) }}</strong></div>
                    <div class="operation-detail-item"><span>夏普比率</span><strong>{{ formatDecimal(summary?.sharpeRatio) }}</strong></div>
                  </div>
                </el-card>
              </div>
            </el-tab-pane>

            <el-tab-pane label="信息披露摘要" name="disclosure">
              <el-table :data="disclosures" stripe>
                <el-table-column label="披露标题" prop="title" min-width="220" show-overflow-tooltip />
                <el-table-column label="类型" width="130">
                  <template #default="{ row }">{{ disclosureTypeText(row.disclosureType) }}</template>
                </el-table-column>
                <el-table-column label="披露时间" width="150">
                  <template #default="{ row }">{{ formatDate(row.publishTime || row.createdAt) }}</template>
                </el-table-column>
                <el-table-column label="状态" width="110">
                  <template #default="{ row }"><StatusTag :value="row.status" /></template>
                </el-table-column>
              </el-table>
              <EmptyState v-if="disclosures.length === 0" description="暂无披露记录" />
            </el-tab-pane>
          </el-tabs>
        </el-card>
      </div>

      <div class="product-detail-side">
        <el-card class="operation-card" shadow="never">
          <template #header>
            <div class="operation-card-header">
              <div class="operation-card-title">产品状态流程</div>
              <SourceTag source="/api/portfolio-products/{id}" />
            </div>
          </template>
          <el-steps :active="statusStep" finish-status="success" align-center>
            <el-step title="草稿" />
            <el-step title="待审核" />
            <el-step title="审核通过" />
            <el-step title="已上架" />
          </el-steps>
        </el-card>

        <ChartCard
          title="资产配置分布"
          source="/api/portfolio-products/{id}/charts"
          :option="metricPieOption('配置权重', holdingPie, weightTotalText, { showLegend: false, center: ['50%', '50%'], radius: ['46%', '72%'], showLabel: true })"
          :empty="holdingPie.length === 0"
          height="260"
        />

        <el-card class="operation-card" shadow="never">
          <template #header><div class="operation-card-title">审核信息</div></template>
          <div class="operation-list">
            <div v-for="item in approvals" :key="item.approvalId" class="operation-list-row">
              <div>
                <strong>{{ statusText(item.status) }}</strong>
                <p class="operation-muted">{{ item.opinion || '暂无意见' }}</p>
              </div>
              <span>{{ formatDate(item.approvedAt || item.submittedAt) }}</span>
            </div>
          </div>
          <EmptyState v-if="approvals.length === 0" description="暂无审核记录" />
        </el-card>

        <el-card class="operation-card" shadow="never">
          <template #header>
            <div class="operation-card-header">
              <div class="operation-card-title">侧边摘要</div>
              <SourceTag source="产品详情聚合 + 侧边摘要" />
            </div>
          </template>
          <div class="summary-list">
            <div><span>配置完整度</span><strong>{{ holdings.length > 0 && rule ? '已配置' : '待完善' }}</strong></div>
            <div><span>目标权重合计</span><strong>{{ weightTotalText }}</strong></div>
            <div><span>披露记录</span><strong>{{ disclosures.length }} 条</strong></div>
            <div><span>最近更新时间</span><strong>{{ formatDate(detail?.updatedAt || detail?.createdAt) }}</strong></div>
          </div>
        </el-card>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { operationCsv } from '@/utils/operationCsv' 
import PageBack from '@/components/common/PageBack.vue'
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Document, DocumentChecked, EditPen, SwitchButton, Upload, Wallet, TrendCharts, PieChart, Coin, User, Warning } from '@element-plus/icons-vue'
import ChartCard from '@/components/chart/ChartCard.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import StatusTag from '@/components/common/StatusTag.vue'
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import {
  getPortfolioCharts,
  getPortfolioDisclosures,
  getPortfolioHoldings,
  getPortfolioPerformanceSummary,
  getPortfolioProductDetail,
  getPortfolioRule,
  listPortfolioProduct,
  submitProductApproval,
  withdrawPortfolioProductAudit,
  suspendPortfolioProduct,
} from '@/api/portfolio'
import { formatDecimal, cleanText, formatDate, formatMoney, fundTypeText, riskText, riskType, statusText, toNumber } from '@/utils/format'
import { hasListData, metricPieOption, multiLineOption, trendLineOption } from '@/utils/operationChart'
import type { ChartMetricItem, ChartTrendItem } from '@/types/common'
import type { PortfolioCharts, PortfolioHolding, PortfolioPerformanceSummary, PortfolioProductDetail, PortfolioProductRule, ProductApproval, ProductDisclosure } from '@/types/portfolio'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const activeTab = ref('base')
const detail = ref<PortfolioProductDetail | null>(null)
const holdings = ref<PortfolioHolding[]>([])
const summary = ref<PortfolioPerformanceSummary | null>(null)
const charts = ref<PortfolioCharts | null>(null)
const rule = ref<PortfolioProductRule | null>(null)
const disclosures = ref<ProductDisclosure[]>([])
const approvals = ref<ProductApproval[]>([])

const productId = computed(() => Number(route.params.id))
const navLine = computed<ChartTrendItem[]>(() => (charts.value?.navLine || []).map((item) => ({ date: String(item.date), value: toNumber(item.value) })))
const returnLine = computed<ChartTrendItem[]>(() => {
  if (charts.value?.returnLine?.length) {
    return charts.value.returnLine.map((item) => ({ date: String(item.date), value: toNumber(item.value) }))
  }
  return (detail.value?.performanceList || []).map((item) => ({
    date: String(item.performanceDate || ''),
    value: toNumber(item.cumulativeReturn),
  }))
})
const hasChartData = computed(() => hasListData(navLine.value) || hasListData(returnLine.value))
const holdingPie = computed<ChartMetricItem[]>(() => {
  const rows = charts.value?.holdingWeightPie
  if (rows?.length) return rows.map((item) => ({ name: item.name, value: toPercentWeight(item.value) }))
  return holdings.value.map((item) => ({ name: cleanText(item.fundName) || String(item.fundId || '-'), value: toPercentWeight(item.targetWeight) }))
})
const weightTotal = computed(() => holdings.value.reduce((sum, item) => sum + toPercentWeight(item.targetWeight), 0))
const weightTotalText = computed(() => `${formatDecimal(weightTotal.value)}%`)
const navReturnOption = computed(() => multiLineOption([
  { name: '净值', data: navLine.value },
  { name: '累计收益', data: returnLine.value },
]))
const statusStep = computed(() => {
  const status = String(detail.value?.status || '').toUpperCase()
  if (status === 'LISTED' || status === 'SUSPENDED' || status === 'OFFLINE') return 4
  if (status === 'APPROVED') return 3
  if (status === 'SUBMITTED' || status === 'UNDER_REVIEW' || status === 'PENDING_APPROVAL') return 2
  return 1
})
const metricCards = computed(() => [
  { title: '成分基金数量', value: holdings.value.length, icon: PieChart },
  { title: '目标权重合计', value: weightTotalText.value, icon: Wallet, iconColor: '#5931b5' },
  { title: '成立以来收益', value: ratioPercent(summary.value?.returnSinceInception), icon: TrendCharts, iconColor: '#16a34a' },
  { title: '预计年化波动', value: ratioPercent(summary.value?.volatility), icon: Warning, iconColor: '#f97316' },
  { title: '最大回撤', value: ratioPercent(summary.value?.maxDrawdown), icon: TrendCharts, iconColor: '#ef4444' },
  { title: '购买客户数', value: '-', icon: User, iconColor: '#8b5cf6' },
])

function ratioPercent(value?: number | string | null) {
  if (value === null || value === undefined || value === '') return '-'
  const numeric = toNumber(value)
  return `${formatDecimal(Math.abs(numeric) <= 1 ? numeric * 100 : numeric)}%`
}

function numberPercent(value?: number | string | null) {
  if (value === null || value === undefined || value === '') return '-'
  return `${formatDecimal(toPercentWeight(value))}%`
}

function toPercentWeight(value?: number | string | null) {
  const numeric = toNumber(value)
  return Math.abs(numeric) <= 1 ? numeric * 100 : numeric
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
  return map[String(value || '').toUpperCase()] || cleanText(value || '') || '-'
}



function disclosureTypeText(value?: string | null) {
  const map: Record<string, string> = {
    ANNOUNCEMENT: '产品公告',
    MONTHLY_REPORT: '月度报告',
    QUARTERLY_REPORT: '季度报告',
    RISK_NOTICE: '风险提示',
    POSITION_REPORT: '持仓报告',
    REBALANCE_NOTICE: '调仓通知',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || String(value)
}

function exportDetails() {
  const item=detail.value
  if(!item || item.productId!==productId.value) return
  const basics = [item.productCode,item.productName,productTypeText(item.productType),riskText(item.riskLevel),
    statusText(item.status),item.formMetadata?.managerName,item.formMetadata?.benchmark,item.strategyName,item.description]
  const rows = holdings.value.map(h=>[...basics,h.fundCode,h.fundName,h.targetWeight==null?'':toPercentWeight(h.targetWeight)])
  operationCsv('产品详情-'+item.productCode,
    ['产品代码','产品名称','产品类型','风险等级','状态','管理人','业绩基准','策略名称','产品简介','成分代码','成分名称','目标权重(%)'],
    rows.length?rows:[[...basics,'','','']])
}

async function withdrawAudit() {
  const id=productId.value
  const ok=await ElMessageBox.confirm('撤回后产品回到草稿，审核记录保留。','撤回送审',{confirmButtonText:'撤回',cancelButtonText:'取消'}).then(()=>true).catch(()=>false)
  if (!ok || !id || id!==productId.value) return
  await withdrawPortfolioProductAudit(id)
  ElMessage.success('已撤回送审')
  await loadDetail()
}

async function submitApproval() {
  if (!productId.value) return
  await submitProductApproval({ productId: productId.value, opinion: '运营端详情页提交审核' })
  ElMessage.success('审核提交已完成')
  await loadDetail()
}

async function listProduct() {
  if (!productId.value) return
  await listPortfolioProduct(productId.value)
  ElMessage.success('上架流程已完成')
  await loadDetail()
}

async function suspendProduct() {
  if (!productId.value) return
  await suspendPortfolioProduct(productId.value)
  ElMessage.success('暂停流程已完成')
  await loadDetail()
}

async function loadDetail() {
  if (!productId.value) return
  loading.value = true
  try {
    const [detailRes, holdingsRes, summaryRes, chartsRes, ruleRes, disclosureRes] = await Promise.all([
      getPortfolioProductDetail(productId.value),
      getPortfolioHoldings(productId.value).catch(() => null),
      getPortfolioPerformanceSummary(productId.value).catch(() => null),
      getPortfolioCharts(productId.value).catch(() => null),
      getPortfolioRule(productId.value).catch(() => null),
      getPortfolioDisclosures(productId.value, { pageNo: 1, pageSize: 5 }).catch(() => null),
    ])
    detail.value = detailRes.data
    holdings.value = holdingsRes?.data || detailRes.data?.holdings || []
    summary.value = summaryRes?.data || null
    charts.value = chartsRes?.data || null
    rule.value = ruleRes?.data || chartsRes?.data?.tradeRuleSummary || null
    disclosures.value = disclosureRes?.data?.records || []
    approvals.value = detailRes.data?.approvals || []
  } finally {
    loading.value = false
  }
}

watch(() => route.params.id, loadDetail)
onMounted(loadDetail)
</script>

<style scoped>
.product-hero :deep(.el-card__body) {
  display: flex;
  justify-content: space-between;
  gap: 20px;
  align-items: flex-start;
}

.product-hero__main {
  display: flex;
  gap: 16px;
  min-width: 0;
}

.product-hero__title {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.product-hero__title h2 {
  margin: 0;
  color: #10243e;
  font-size: 22px;
}

.product-hero p {
  margin: 8px 0 12px;
  color: #53627a;
}

.product-hero__meta {
  display: flex;
  flex-wrap: wrap;
  gap: 12px 24px;
  color: #64748b;
  font-size: 13px;
}

.product-detail-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 360px;
  gap: 16px;
  align-items: start;
}

.product-detail-main,
.product-detail-side {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.product-info-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.product-info-grid h3 {
  margin: 0 0 8px;
  color: #10243e;
  font-size: 15px;
}

.product-info-grid p {
  margin: 0;
  color: #596a83;
  line-height: 1.7;
}

.rule-grid,
.performance-metrics {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.performance-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 360px;
  gap: 16px;
}

.summary-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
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
}

@media (max-width: 1380px) {
  .product-detail-grid,
  .performance-grid {
    grid-template-columns: 1fr;
  }

  .product-hero :deep(.el-card__body) {
    flex-direction: column;
  }
}

@media (max-width: 760px) {
  .product-info-grid,
  .rule-grid,
  .performance-metrics {
    grid-template-columns: 1fr;
  }
}
</style>
