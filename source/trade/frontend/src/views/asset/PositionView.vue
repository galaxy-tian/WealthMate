<template>
  <div class="client-flow-page" v-loading="loading">
    <div class="flow-title-row">
      <div>
        <h1>我的持仓</h1>
        <p>全面掌握当前持仓市值、收益表现与产品分布，支持快速申购和赎回。</p>
      </div>
      <SourceTag source="/api/wealth-accounts + /api/wealth-accounts/{id}/positions" />
    </div>

    <el-row :gutter="16" class="position-metrics">
      <el-col :xl="6" :lg="12" :md="12" :sm="24">
        <MetricCard title="持仓总市值（元）" :value="formatMoney(totalMarketValue)" subtitle="按当前持仓市值汇总" :extra="assetCompareText" trend="up" :icon="Wallet" />
      </el-col>
      <el-col :xl="6" :lg="12" :md="12" :sm="24">
        <MetricCard title="累计收益（元）" :value="formatMoney(accumulatedIncome)" subtitle="来自资产快照" :extra="incomeRateText" :trend="accumulatedIncome >= 0 ? 'up' : 'down'" :icon="TrendCharts" icon-bg="rgba(239, 68, 68, 0.1)" icon-color="#ef4444" />
      </el-col>
      <el-col :xl="6" :lg="12" :md="12" :sm="24">
        <MetricCard title="今日收益（元）" :value="formatMoney(dailyIncome)" subtitle="最近资产快照日收益" :extra="dailyIncome >= 0 ? '正收益' : '需关注'" :trend="dailyIncome >= 0 ? 'up' : 'down'" :icon="Coin" icon-bg="rgba(16, 185, 129, 0.12)" icon-color="#10b981" />
      </el-col>
      <el-col :xl="6" :lg="12" :md="12" :sm="24">
        <MetricCard title="持仓产品数（只）" :value="positions.length" subtitle="当前账户基金持仓" :extra="accountName" :icon="Box" icon-bg="rgba(139, 92, 246, 0.12)" icon-color="#8b5cf6" />
      </el-col>
    </el-row>

    <div class="flow-grid-2">
      <div class="client-flow-page">
        <el-row :gutter="16">
          <el-col :xl="9" :lg="24" :md="24">
            <ChartCard title="持仓分布" description="按基金持仓市值聚合" source="真实接口：positions" :option="holdingPieOption" :empty="positions.length === 0" height="300" />
          </el-col>
          <el-col :xl="15" :lg="24" :md="24">
            <ChartCard title="持仓收益趋势" description="基于资产快照和收益明细生成" source="/api/wealth-account-assets + /api/income-details" :option="incomeTrendOption" :empty="assets.length === 0 && incomeDetails.length === 0" height="300" />
          </el-col>
        </el-row>

        <SearchPanel :model="filters" :loading="loading" @search="applyFilters" @reset="resetFilters">
          <el-row :gutter="14">
            <el-col :xl="7" :lg="8" :md="12" :sm="24">
              <el-form-item label="产品名称/代码">
                <el-input v-model="filters.keyword" placeholder="搜索基金名称或代码" clearable />
              </el-form-item>
            </el-col>
            <el-col :xl="5" :lg="8" :md="12" :sm="24">
              <el-form-item label="收益状态">
                <el-select v-model="filters.incomeStatus" placeholder="全部状态" clearable>
                  <el-option label="盈利" value="profit" />
                  <el-option label="亏损" value="loss" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :xl="5" :lg="8" :md="12" :sm="24">
              <el-form-item label="持仓规模">
                <el-select v-model="filters.size" placeholder="全部规模" clearable>
                  <el-option label="1 万元以下" value="small" />
                  <el-option label="1-5 万元" value="middle" />
                  <el-option label="5 万元以上" value="large" />
                </el-select>
              </el-form-item>
            </el-col>
          </el-row>
        </SearchPanel>

        <DataTable
          v-model:pageNo="pageNo"
          v-model:pageSize="pageSize"
          :rows="pagedPositions"
          :total="filteredPositions.length"
          :loading="loading"
          row-key="positionId"
          @update:pageNo="noop"
          @update:pageSize="noop"
        >
          <template #header>
            <div>
              <strong>持仓表格</strong>
              <p class="flow-muted">表格展示财富账户持仓，收益字段按成本与市值汇总展示。</p>
            </div>
            <SourceTag source="/api/wealth-accounts/{id}/positions" />
          </template>
          <el-table-column label="产品名称" min-width="220">
            <template #default="{ row }">
              <strong>{{ cleanText(row.fundName) || '未命名基金' }}</strong>
              <p class="flow-muted">{{ row.fundCode || '-' }}</p>
            </template>
          </el-table-column>
          <el-table-column label="持有份额" width="140">
            <template #default="{ row }">{{ formatMoney(row.shareAmount) }}</template>
          </el-table-column>
          <el-table-column label="持仓市值（元）" width="150">
            <template #default="{ row }">{{ formatMoney(row.marketValue) }}</template>
          </el-table-column>
          <el-table-column label="成本价（元）" width="140">
            <template #default="{ row }">{{ formatMoney(row.costAmount) }}</template>
          </el-table-column>
          <el-table-column label="持仓收益（元）" width="150">
            <template #default="{ row }">
              <strong :class="positionIncome(row) >= 0 ? 'return-up' : 'return-down'">{{ formatMoney(positionIncome(row)) }}</strong>
            </template>
          </el-table-column>
          <el-table-column label="占比" width="150">
            <template #default="{ row }">
              <el-progress :percentage="positionRatio(row.marketValue)" :show-text="false" />
              <small>{{ positionRatio(row.marketValue) }}%</small>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="170" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="goBuy(row)">申购</el-button>
              <el-button link type="primary" @click="goRedeem(row)">赎回</el-button>
            </template>
          </el-table-column>
        </DataTable>
    <EmptyState v-if="positions.length === 0" description="暂无持仓数据" hint="请先完成开户和买入流程，或确认业务记录已初始化。" />
      </div>

      <div class="flow-side">
        <el-card class="flow-card" shadow="never">
          <template #header>
            <div class="flow-card__header">
              <span>持仓分析</span>
              <SourceTag source="持仓市值聚合" />
            </div>
          </template>
          <div class="analysis-grid">
            <div>
              <span>平均持仓收益</span>
              <strong :class="averagePositionIncome >= 0 ? 'return-up' : 'return-down'">{{ formatMoney(averagePositionIncome) }}</strong>
            </div>
            <div>
              <span>盈利产品占比</span>
              <strong>{{ profitRatio }}%</strong>
            </div>
            <div>
              <span>最大单项占比</span>
              <strong>{{ maxHoldingRatio }}%</strong>
            </div>
            <div>
              <span>账户状态</span>
              <StatusTag :value="selectedAccount?.status" />
            </div>
          </div>
        </el-card>

        <el-card class="flow-card" shadow="never">
          <template #header>
            <div class="flow-card__header">
              <span>调仓建议</span>
          <SourceTag source="规则提示，待接入投顾建议接口" mock />
            </div>
          </template>
          <div class="advice-list">
            <div>
              <strong>保持组合分散</strong>
              <span>若单一基金占比超过 40%，建议关注集中度风险。</span>
            </div>
            <div>
              <strong>关注赎回限制</strong>
              <span>赎回前请确认产品交易规则和最低赎回金额。</span>
            </div>
          </div>
          <el-button type="primary" plain class="full-button" @click="$router.push('/client/product-compare')">查看产品对比</el-button>
        </el-card>

        <el-card class="flow-card" shadow="never">
          <template #header>
            <div class="flow-card__header">
              <span>持仓相关披露</span>
              <router-link to="/client/disclosures">查看全部</router-link>
            </div>
          </template>
          <div class="disclosure-list">
            <button v-for="item in disclosures" :key="item.disclosureId" @click="$router.push(`/client/disclosures/${item.disclosureId}`)">
              <strong>{{ cleanText(item.title) }}</strong>
              <span>{{ item.disclosureTypeLabel }} · {{ formatDate(item.publishTime) }}</span>
            </button>
          </div>
          <EmptyState v-if="disclosures.length === 0" description="暂无披露" />
        </el-card>

        <el-card class="flow-card" shadow="never">
          <template #header>
            <div class="flow-card__header">
              <span>关注摘要</span>
              <SourceTag source="关注状态汇总" mock />
            </div>
          </template>
          <div class="focus-summary">
            <strong>{{ positions.length }}</strong>
            <span>只持仓产品可加入关注，关注状态会保留在当前账户。</span>
          </div>
        </el-card>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { currentAccounts } from '@/api/currentClient'
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Box, Coin, TrendCharts, Wallet } from '@element-plus/icons-vue'
import ChartCard from '@/components/chart/ChartCard.vue'
import DataTable from '@/components/table/DataTable.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import MetricCard from '@/components/common/MetricCard.vue'
import SearchPanel from '@/components/form/SearchPanel.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import StatusTag from '@/components/common/StatusTag.vue'
import { getAccountPositions, getWealthAccountAssets } from '@/api/account'
import { getIncomeDetails } from '@/api/client'
import { getClientDisclosures } from '@/api/clientDisclosureReport'
import { cleanText, formatDate, formatMoney, formatPercent, toNumber } from '@/utils/format'
import { lineChartOption, pieChartOption, resolveAccount } from '@/utils/clientFlow'
import type { AccountPosition, IncomeDetail, WealthAccount, WealthAccountAsset } from '@/types/client'
import type { ClientDisclosureItem } from '@/types/clientDisclosureReport'

const router = useRouter()
const loading = ref(false)
const accounts = ref<WealthAccount[]>([])
const selectedAccount = ref<WealthAccount | null>(null)
const positions = ref<AccountPosition[]>([])
const assets = ref<WealthAccountAsset[]>([])
const incomeDetails = ref<IncomeDetail[]>([])
const disclosures = ref<ClientDisclosureItem[]>([])
const pageNo = ref(1)
const pageSize = ref(10)
const filters = reactive({ keyword: '', incomeStatus: '', size: '' })

const accountName = computed(() => selectedAccount.value?.accountNo || selectedAccount.value?.customerName || '未选择账户')
const latestAsset = computed(() => assets.value[0] || null)
const totalMarketValue = computed(() => positions.value.reduce((sum, item) => sum + toNumber(item.marketValue), 0) || toNumber(latestAsset.value?.marketValue ?? latestAsset.value?.totalAsset))
const accumulatedIncome = computed(() => toNumber(latestAsset.value?.accumulatedIncome))
const dailyIncome = computed(() => toNumber(latestAsset.value?.dailyIncome))
const assetCompareText = computed(() => (assets.value.length > 1 ? `较前期 ${formatMoney(toNumber(latestAsset.value?.marketValue) - toNumber(assets.value[1]?.marketValue))}` : '资产口径'))
const incomeRateText = computed(() => (totalMarketValue.value ? `收益率 ${formatPercent((accumulatedIncome.value / totalMarketValue.value) * 100)}` : '收益率 -'))

const filteredPositions = computed(() => {
  const keyword = filters.keyword.trim().toLowerCase()
  return positions.value.filter((item) => {
    const text = `${cleanText(item.fundName)} ${item.fundCode || ''}`.toLowerCase()
    const income = positionIncome(item)
    const value = toNumber(item.marketValue)
    const matchKeyword = !keyword || text.includes(keyword)
    const matchIncome = !filters.incomeStatus || (filters.incomeStatus === 'profit' ? income >= 0 : income < 0)
    const matchSize =
      !filters.size ||
      (filters.size === 'small' && value < 10000) ||
      (filters.size === 'middle' && value >= 10000 && value <= 50000) ||
      (filters.size === 'large' && value > 50000)
    return matchKeyword && matchIncome && matchSize
  })
})

const pagedPositions = computed(() => filteredPositions.value.slice((pageNo.value - 1) * pageSize.value, pageNo.value * pageSize.value))
const averagePositionIncome = computed(() => (positions.value.length ? positions.value.reduce((sum, item) => sum + positionIncome(item), 0) / positions.value.length : 0))
const profitRatio = computed(() => (positions.value.length ? Number(((positions.value.filter((item) => positionIncome(item) >= 0).length / positions.value.length) * 100).toFixed(2)) : 0))
const maxHoldingRatio = computed(() => (positions.value.length ? Math.max(...positions.value.map((item) => positionRatio(item.marketValue))) : 0))

const holdingPieOption = computed(() =>
  pieChartOption(
    positions.value.map((item) => ({ name: cleanText(item.fundName) || item.fundCode || '未命名基金', value: toNumber(item.marketValue) })),
    totalMarketValue.value ? `${formatMoney(totalMarketValue.value)} 元` : '',
  ),
)

const incomeTrendOption = computed(() => {
  const sortedAssets = assets.value.slice().reverse()
  if (sortedAssets.length) {
    return lineChartOption(
      sortedAssets.map((item) => item.assetDate || ''),
      sortedAssets.map((item) => toNumber(item.accumulatedIncome ?? item.dailyIncome)),
      '持仓收益',
    )
  }
  const sortedIncome = incomeDetails.value.slice().reverse()
  return lineChartOption(
    sortedIncome.map((item) => item.incomeDate || ''),
    sortedIncome.map((item) => toNumber(item.accumulatedIncome ?? item.incomeAmount)),
    '持仓收益',
  )
})

function positionIncome(row: AccountPosition) {
  return toNumber(row.marketValue) - toNumber(row.costAmount)
}

function positionRatio(value?: number | null) {
  if (!totalMarketValue.value) return 0
  return Number(Math.min(100, (toNumber(value) / totalMarketValue.value) * 100).toFixed(2))
}

function applyFilters() {
  pageNo.value = 1
}

function resetFilters() {
  filters.keyword = ''
  filters.incomeStatus = ''
  filters.size = ''
  pageNo.value = 1
}

function noop() {
  return undefined
}

function goBuy(row: AccountPosition) {
  router.push({ path: '/client/buy-confirm', query: { fundId: row.fundId, accountId: selectedAccount.value?.wealthAccountId } })
}

function goRedeem(row: AccountPosition) {
  router.push({ path: '/client/redeem-confirm', query: { fundId: row.fundId, accountId: selectedAccount.value?.wealthAccountId } })
}

async function loadData() {
  loading.value = true
  try {
  const accountRes = await currentAccounts()
    accounts.value = accountRes.data?.records || []
    selectedAccount.value = resolveAccount(accounts.value)
    if (!selectedAccount.value?.wealthAccountId) return
    const accountId = selectedAccount.value.wealthAccountId
    const [positionsRes, assetsRes, incomeRes, disclosureRes] = await Promise.all([
      getAccountPositions(accountId),
      getWealthAccountAssets({ accountId, pageNo: 1, pageSize: 30 }),
      getIncomeDetails({ accountId, pageNo: 1, pageSize: 30 }).catch(() => null),
      getClientDisclosures({ pageNo: 1, pageSize: 5 }).catch(() => null),
    ])
    positions.value = positionsRes.data || []
    assets.value = assetsRes.data?.records || []
    incomeDetails.value = incomeRes?.data?.records || []
    disclosures.value = disclosureRes?.data?.records || []
  } finally {
    loading.value = false
  }
}

onMounted(loadData)
</script>

<style scoped>
.position-metrics {
  margin-top: 4px;
}

.analysis-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.analysis-grid div {
  min-height: 92px;
  padding: 16px;
  border-radius: 14px;
  background: #f8fbff;
}

.analysis-grid span,
.analysis-grid strong {
  display: block;
}

.analysis-grid span {
  color: #64748b;
  font-size: 12px;
}

.analysis-grid strong {
  margin-top: 12px;
  color: #211d32;
  font-size: 20px;
}

.advice-list,
.reminder-list,
.disclosure-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.advice-list div {
  padding: 16px;
  border-radius: 14px;
  background: linear-gradient(180deg, #f8fbff, #fff);
}

.advice-list strong,
.advice-list span {
  display: block;
}

.advice-list span {
  margin-top: 8px;
  color: #64748b;
  line-height: 1.7;
}

.reminder-list div {
  display: flex;
  align-items: center;
  gap: 12px;
  color: #64748b;
}

.disclosure-list button {
  padding: 12px;
  border: 1px solid #e6edf6;
  border-radius: 12px;
  background: #fff;
  text-align: left;
  cursor: pointer;
}

.disclosure-list strong,
.disclosure-list span {
  display: block;
}

.disclosure-list strong {
  color: #211d32;
}

.disclosure-list span {
  margin-top: 8px;
  color: #64748b;
  font-size: 12px;
}

.focus-summary {
  display: flex;
  align-items: center;
  gap: 16px;
}

.focus-summary strong {
  color: #5931b5;
  font-size: 42px;
}

.focus-summary span {
  color: #64748b;
  line-height: 1.7;
}

.full-button {
  width: 100%;
  margin-top: 16px;
}
</style>
