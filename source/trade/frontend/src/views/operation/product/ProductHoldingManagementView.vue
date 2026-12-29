<template>
  <div class="operation-page product-holding-page" v-loading="loading">
    <el-card class="operation-card product-hero" shadow="never">
      <div class="product-hero__main">
        <PageBack @click="router.push(`/operation/products/${productId}`)" />
        <div>
          <div class="product-hero__title">
            <h2>{{ cleanText(detail?.productName) || '组合产品' }}</h2>
            <StatusTag :value="detail?.status" />
            <el-tag :type="riskType(detail?.riskLevel)" effect="light">{{ riskText(detail?.riskLevel) }}</el-tag>
          </div>
          <p>{{ detail?.productCode || '-' }}</p>
          <div class="product-hero__meta">
            <span>管理人：{{ detail?.formMetadata?.managerName || '未设置' }}</span>
            <span>成立日期：{{ formatDate(detail?.createdAt) }}</span>
            <span>产品更新日：{{ formatDate(detail?.updatedAt || detail?.createdAt) }}</span>
          </div>
        </div>
      </div>
      <div class="operation-actions">
        <span v-if="detail?.investmentLocked" class="operation-muted">研究配权已锁定，调整配置须提交新方案并重新回测。</span>
        <el-button v-if="canEdit" type="primary" :icon="Plus" :disabled="!can(PERMISSIONS.PORTFOLIO_HOLDING_SAVE)" :title="can(PERMISSIONS.PORTFOLIO_HOLDING_SAVE) ? '' : NO_PERMISSION_TIP" @click="addHolding">添加基金</el-button>
        <el-button v-if="canEdit" type="primary" plain :icon="Upload" @click="importTargets">批量导入</el-button>
        <el-button v-if="canEdit" type="primary" :loading="saving" :icon="Check" :disabled="!can(PERMISSIONS.PORTFOLIO_HOLDING_SAVE)" :title="can(PERMISSIONS.PORTFOLIO_HOLDING_SAVE) ? '' : NO_PERMISSION_TIP" @click="saveConfig">保存配置</el-button>
        <el-button :icon="RefreshRight" @click="checkWeight">权重校验</el-button>
      </div>
    </el-card>

    <el-row :gutter="14" class="operation-row">
      <el-col v-for="card in metricCards" :key="card.title" :xl="6" :lg="6" :md="12" :sm="12" :xs="24">
        <OperationMetricCard v-bind="card" />
      </el-col>
    </el-row>

    <div class="holding-layout">
      <div class="holding-main">
        <el-card class="operation-card" shadow="never">
          <template #header>
            <div class="operation-card-header">
              <div>
                <div class="operation-card-title">成分基金清单</div>
              </div>
              <div class="operation-actions">
                <el-input v-model="keyword" clearable placeholder="搜索基金名称/代码" style="width: 220px" />
                <el-select v-model="riskFilter" clearable placeholder="风险等级" style="width: 120px">
                  <el-option v-for="item in riskOptions" :key="item" :label="`R${item}`" :value="item" />
                </el-select>
              </div>
            </div>
          </template>
          <el-table :data="filteredHoldings" stripe>
            <el-table-column label="序号" width="68">
              <template #default="{ $index }">{{ $index + 1 }}</template>
            </el-table-column>
            <el-table-column label="基金名称" min-width="220">
              <template #default="{ row }">
                <el-select v-if="row.editing" v-model="row.fundId" filterable placeholder="选择基金" @change="syncFund(row)">
                  <el-option v-for="fund in funds" :key="fund.fundId" :label="`${cleanText(fund.fundName)} (${fund.fundCode})`" :value="fund.fundId" />
                </el-select>
                <div v-else>
                  <strong>{{ cleanText(row.fundName) || row.fundId || '-' }}</strong>
                  <p class="operation-muted">{{ row.companyName || '-' }}</p>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="基金代码" prop="fundCode" width="118" />
            <el-table-column label="基金类型" min-width="130">
              <template #default="{ row }">{{ cleanText(row.fundType) || '-' }}</template>
            </el-table-column>
            <el-table-column label="风险等级" width="100">
              <template #default="{ row }"><el-tag :type="riskType(row.riskLevel)" effect="light">{{ riskText(row.riskLevel) }}</el-tag></template>
            </el-table-column>
            <el-table-column label="最新净值" width="105">
              <template #default="{ row }">{{ displayNav(row.fundId) }}</template>
            </el-table-column>
            <el-table-column label="目标权重" width="150">
              <template #default="{ row }">
                <span v-if="!canEdit">{{ row.targetWeight }}%</span>
                <el-input-number v-else v-model="row.targetWeight" :min="0" :max="100" :precision="4" :step="1" controls-position="right" />
              </template>
            </el-table-column>
            <el-table-column label="当前权重" width="105">
              <template #default="{ row }">{{ measured ? numberPercent(actual(row)) : '—' }}</template>
            </el-table-column>
            <el-table-column label="偏离度" width="95">
              <template #default="{ row }">
                <strong :class="!measured ? 'info' : Math.abs(deviation(row)) > 0.2 ? 'operation-danger' : 'operation-success'">{{ measured ? signedPercent(deviation(row)) : '—' }}</strong>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="86">
              <template #default="{ row }">
                <el-tag :type="!measured ? 'info' : Math.abs(deviation(row)) > 0.2 ? 'warning' : 'success'" effect="light">
                  {{ !measured ? '未估值' : Math.abs(deviation(row)) > 0.2 ? '待校验' : '正常' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column v-if="canEdit" label="操作" width="170" fixed="right">
              <template #default="{ row, $index }">
                <el-button link type="primary" :disabled="!can(PERMISSIONS.PORTFOLIO_HOLDING_SAVE)" :title="can(PERMISSIONS.PORTFOLIO_HOLDING_SAVE) ? '' : NO_PERMISSION_TIP" @click="row.editing = !row.editing">{{ row.editing ? '完成' : '编辑权重' }}</el-button>
                <el-button link type="primary" :disabled="!can(PERMISSIONS.PORTFOLIO_HOLDING_SAVE)" :title="can(PERMISSIONS.PORTFOLIO_HOLDING_SAVE) ? '' : NO_PERMISSION_TIP" @click="replaceHolding(row)">替换</el-button>
                <el-button link type="danger" :disabled="!can(PERMISSIONS.PORTFOLIO_HOLDING_SAVE)" :title="can(PERMISSIONS.PORTFOLIO_HOLDING_SAVE) ? '' : NO_PERMISSION_TIP" @click="removeHolding(holdings.indexOf(row))">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <EmptyState v-if="holdings.length === 0" description="暂无成分基金" />
        </el-card>

        <div class="holding-bottom-grid">
          <el-card class="operation-card" shadow="never">
            <template #header>
              <div class="operation-card-header">
                <div>
                  <div class="operation-card-title">目标外实际持仓</div>
                </div>
                
              </div>
            </template>
            <div v-for="p in removed" :key="p.fundId" class="operation-list-row">
              <span>{{ p.name }}</span><strong>{{ numberPercent(p.weight) }}</strong>
            </div>
            <EmptyState v-if="!removed.length" description="暂无目标外实际持仓" />
          </el-card>

          <el-card v-if="canEdit" class="operation-card" shadow="never">
            <template #header>
              <div class="operation-card-header">
                <div>
                  <div class="operation-card-title">候选基金池</div>
                </div>
                
              </div>
            </template>
            <div class="candidate-list">
              <div v-for="fund in candidateFunds" :key="fund.fundId" class="operation-list-row">
                <div>
                  <strong>{{ cleanText(fund.fundName) }}</strong>
                  <p class="operation-muted">{{ fund.fundCode }} / {{ cleanText(fund.fundType) || '-' }}</p>
                </div>
                <el-button link type="primary" :disabled="!can(PERMISSIONS.PORTFOLIO_HOLDING_SAVE)" :title="can(PERMISSIONS.PORTFOLIO_HOLDING_SAVE) ? '' : NO_PERMISSION_TIP" @click="addCandidate(fund)">加入配置</el-button>
              </div>
            </div>
            <EmptyState v-if="candidateFunds.length === 0" description="暂无候选基金" />
          </el-card>
        </div>
      </div>

      <div class="holding-side">
        <el-card class="operation-card validation-card" shadow="never">
          <template #header><div class="operation-card-title">权重校验结果</div></template>
          <div class="validation-result" :class="{ 'is-pass': weightValid }">
            <span><el-icon><Check v-if="weightValid" /><Warning v-else /></el-icon></span>
            <div>
              <strong>{{ weightValid ? '校验通过' : '权重未完全匹配' }}</strong>
              <p>目标权重合计 {{ weightTotalText }}</p>
            </div>
          </div>
          <div class="summary-list">
            <div><span>目标权重合计</span><strong>{{ weightTotalText }}</strong></div>
            <div><span>当前权重合计</span><strong>{{ measured ? currentWeightTotalText : '—' }}</strong></div>
            <div><span>最大偏离度</span><strong :class="measured && maxDeviation > 0.2 ? 'operation-danger' : ''">{{ measured ? numberPercent(maxDeviation) : '—' }}</strong></div>
            <div><span>超限基金数量</span><strong>{{ measured ? exceededCount+' 只' : '—' }}</strong></div>
          </div>
          <div class="operation-muted">
            实际权重按有效非测试账户基金市值计算，不含现金。上次变动 {{ positions[0]?.lastChange || '暂无记录' }}。偏离超过 0.2 个百分点请复核。
          </div>
        </el-card>

        <ChartCard
          title="资产类别分布"
          source="/api/portfolio-holdings 前端聚合"
          :option="assetPieOption"
          :empty="assetDistribution.length === 0"
          height="280"
        />

        <el-card class="operation-card warning-card" shadow="never">
          <template #header><div class="operation-card-title">权重不匹配提示</div></template>
          <div v-if="weightValid && (!measured || exceededCount === 0)" class="operation-success">当前配置满足 100% 目标权重要求。</div>
          <div v-else class="operation-warning">保存前请将目标权重合计调整为 100%，并复核偏离度较高的基金。</div>
        </el-card>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Check, PieChart, Plus, RefreshRight, Upload, Warning } from '@element-plus/icons-vue'
import ChartCard from '@/components/chart/ChartCard.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import http from '@/api/http'
import { collectPages } from '@/utils/searchPages'
import StatusTag from '@/components/common/StatusTag.vue'
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import { PERMISSIONS, NO_PERMISSION_TIP } from '@/constants/permissions'
import { usePermission } from '@/composables/usePermission'
import { getFunds } from '@/api/fund'
import { toPercentWeight, toRatioWeight, weightUnits } from '@/utils/productWeights'
import { getPortfolioHoldings, getPortfolioProductDetail, savePortfolioHoldings } from '@/api/portfolio'
import { formatDecimal, cleanText, formatDate, riskText, riskType, toNumber } from '@/utils/format'
import { metricPieOption } from '@/utils/operationChart'
import type { ApiResponse, ChartMetricItem } from '@/types/common'
import type { FundListItem } from '@/types/fund'
import type { PortfolioHolding, PortfolioProductDetail } from '@/types/portfolio'

interface EditableHolding extends Omit<PortfolioHolding, 'fundId' | 'targetWeight'> {
  fundId: number | null
  targetWeight: number
  editing?: boolean
}

const route = useRoute()
const router = useRouter()
const { can } = usePermission()
const loading = ref(false)
const saving = ref(false)
const detail = ref<PortfolioProductDetail | null>(null)
const canEdit = computed(() => !detail.value?.investmentLocked && ['DRAFT','REJECTED'].includes(detail.value?.status || ''))
interface Position { fundId:number;name:string;weight:number|null;lastChange:string }
const positions=ref<Position[]>([])
const measured=computed(()=>positions.value.some(p=>p.weight!=null))
const removed=computed(()=>positions.value.filter(p=>!holdings.value.some(h=>h.fundId===p.fundId)))
function actual(row:EditableHolding){
  return Number(positions.value.find(p=>p.fundId===row.fundId)?.weight??0)
}
const holdings = ref<EditableHolding[]>([])
const funds = ref<FundListItem[]>([])
const keyword = ref('')
const riskFilter = ref<number | ''>('')
const riskOptions = [1, 2, 3, 4, 5]
const productId = computed(() => Number(route.params.id))

const filteredHoldings = computed(() => {
  const key = keyword.value.trim().toLowerCase()
  return holdings.value.filter((item) => {
    const matchKeyword = !key || `${item.fundName || ''}${item.fundCode || ''}`.toLowerCase().includes(key)
    const matchRisk = !riskFilter.value || Number(item.riskLevel) === Number(riskFilter.value)
    return matchKeyword && matchRisk
  })
})

const weightTotal = computed(() => holdings.value.reduce((sum, item) => sum + toNumber(item.targetWeight), 0))
const currentWeightTotal = computed(() => positions.value.reduce((sum,item)=>sum+Number(item.weight||0),0))
const weightValid = computed(() => Math.abs(weightTotal.value - 100) < 1e-6 && holdings.value.every(h=>h.fundId && h.targetWeight>0) && new Set(holdings.value.map(h=>h.fundId)).size===holdings.value.length)
const weightTotalText = computed(() => `${formatDecimal(weightTotal.value)}%`)
const currentWeightTotalText = computed(() => `${formatDecimal(currentWeightTotal.value)}%`)
const maxDeviation = computed(() => holdings.value.reduce((max, item) => Math.max(max, Math.abs(deviation(item))), Math.max(0,...removed.value.map(p=>Number(p.weight||0)))))
const exceededCount = computed(() => holdings.value.filter((item) => Math.abs(deviation(item)) > 0.2).length + removed.value.filter(p=>Number(p.weight||0)>0.2).length)
const averageRisk = computed(() => {
  const rows = holdings.value.filter((item) => item.riskLevel)
  if (!rows.length) return '-'
  return formatDecimal(rows.reduce((sum, item) => sum + Number(item.riskLevel || 0), 0) / rows.length)
})

const metricCards = computed(() => [
  { title: '成分基金数量', value: holdings.value.length, icon: PieChart },
  { title: '目标权重合计', value: weightTotalText.value, icon: Check, iconColor: '#16a34a' },
  { title: '平均风险等级', value: averageRisk.value, icon: Warning, iconColor: '#f97316' },
  { title: '最近更新时间', value: formatDate(detail.value?.updatedAt || detail.value?.createdAt), icon: RefreshRight, iconColor: '#5931b5' },
])

const assetDistribution = computed<ChartMetricItem[]>(() => {
  const bucket = new Map<string, number>()
  holdings.value.forEach((item) => {
    const name = cleanText(item.fundType) || '未分类'
    bucket.set(name, (bucket.get(name) || 0) + toNumber(item.targetWeight))
  })
  return Array.from(bucket.entries()).map(([name, value]) => ({ name, value }))
})
const assetPieOption = computed(() => metricPieOption('目标权重', assetDistribution.value, weightTotalText.value))
const candidateFunds = computed(() => funds.value.filter((fund) => !holdings.value.some((item) => item.fundId === fund.fundId)).slice(0, 4))

function displayNav(fundId?: number) {
  const latest = funds.value.find(f => f.fundId === fundId)?.latestNav
  return latest == null ? '—' : Number(latest).toFixed(4)
}

function numberPercent(value?: number | string | null) {
  return `${formatDecimal(value)}%`
}

function signedPercent(value: number) {
  const sign = value > 0 ? '+' : ''
  return `${sign}${formatDecimal(value)}%`
}

function deviation(row: EditableHolding) {
  return toNumber(actual(row)) - toNumber(row.targetWeight)
}

function syncFund(row: EditableHolding) {
  const fund = funds.value.find((item) => item.fundId === row.fundId)
  if (!fund) return
  row.fundName = fund.fundName
  row.fundCode = fund.fundCode
  row.fundType = fund.fundType || ''
  row.companyName = fund.companyName || ''
  row.riskLevel = fund.riskLevel || undefined
}

function toEditableHolding(item: PortfolioHolding, index: number): EditableHolding {
  const targetWeight = toPercentWeight(item.targetWeight)
  return {
    ...item,
    fundId: item.fundId || null,
    targetWeight,
    sortNo: item.sortNo || index + 1,
  }
}

function addHolding() {
  if (!requireHoldingSavePermission()) return
  const fund = candidateFunds.value[0]
  holdings.value.push({
    fundId: fund?.fundId || null,
    fundName: fund?.fundName || '',
    fundCode: fund?.fundCode || '',
    fundType: fund?.fundType || '',
    riskLevel: fund?.riskLevel || undefined,
    companyName: fund?.companyName || '',
    targetWeight: Math.max(0, Number((100 - weightTotal.value).toFixed(4))),
    sortNo: holdings.value.length + 1,
    editing: true,
  })
}

function addCandidate(fund: FundListItem) {
  if (!requireHoldingSavePermission()) return
  holdings.value.push({
    fundId: fund.fundId,
    fundName: fund.fundName,
    fundCode: fund.fundCode,
    fundType: fund.fundType || '',
    riskLevel: fund.riskLevel || undefined,
    companyName: fund.companyName || '',
    targetWeight: 0,
    sortNo: holdings.value.length + 1,
    editing: true,
  })
}

function replaceHolding(row: EditableHolding) {
  if (!requireHoldingSavePermission()) return
  row.editing = true
}

function removeHolding(index: number) {
  if (!requireHoldingSavePermission()) return
  holdings.value.splice(index, 1)
}

function checkWeight() {
  if(!weightValid.value) return ElMessage.warning('请检查目标权重与基金重复情况')
  ElMessage.success('已校验当前编辑内容，目标权重合计 100%')
}

function requireHoldingSavePermission() {
  if (!canEdit.value) return false
  if (can(PERMISSIONS.PORTFOLIO_HOLDING_SAVE)) return true
  ElMessage.warning(NO_PERMISSION_TIP)
  return false
}

async function importTargets() {
  if (!requireHoldingSavePermission()) return
  const answer = await ElMessageBox.prompt('每行填写基金代码和百分比，以逗号分隔。导入替换当前编辑内容，保存后生效。', '批量导入目标权重', {
    inputType: 'textarea', inputPlaceholder: '基金代码,权重百分比', confirmButtonText: '检查并导入', cancelButtonText: '取消'
  }).catch(() => null)
  if (!answer?.value) return
  const imported: EditableHolding[] = []
  for (const line of answer.value.trim().split(/\r?\n/)) {
    const [code, rate, extra] = line.trim().split(/[,，\s]+/)
    const fund = funds.value.find(f => f.fundCode === code)
    const weight = Number(rate?.replace(/%$/, ''))
    if (!fund || extra || !(weight>0 && weight<=100) || Math.abs(weight*10000-weightUnits(weight))>1e-6 || imported.some(h=>h.fundId===fund.fundId)) {
      ElMessage.error('第'+(imported.length+1)+'行基金代码无效、重复或权重格式不正确')
      return
    }
    const row: EditableHolding = {fundId:fund.fundId, targetWeight:weight,sortNo:imported.length+1}
    syncFund(row)
    imported.push(row)
  }
  if(Math.abs(imported.reduce((sum,r)=>sum+r.targetWeight,0)-100)>1e-6) return ElMessage.error('权重之和需等于 100%')
  holdings.value=imported
  keyword.value=''
  riskFilter.value=''
  ElMessage.success('已导入编辑区，请核对后保存配置')
}

async function saveConfig() {
  if (!requireHoldingSavePermission()) return
  if (!holdings.value.length) {
    ElMessage.warning('请至少配置一只成分基金')
    return
  }
  if (holdings.value.some((item) => !item.fundId)) {
    ElMessage.warning('成分基金必须选择基金')
    return
  }
  if (!weightValid.value) {
    ElMessage.warning('基金必须唯一，目标权重需大于零且合计为 100%')
    return
  }
  saving.value = true
  try {
    await savePortfolioHoldings({
      productId: productId.value,
      holdings: holdings.value.map((item, index) => ({
        fundId: Number(item.fundId),
        targetWeight: toRatioWeight(item.targetWeight),
        minWeight: item.minWeight ?? null,
        maxWeight: item.maxWeight ?? null,
        sortNo: index + 1,
      })),
    })
    ElMessage.success('成分基金配置已保存')
    await loadPage()
  } finally {
    saving.value = false
  }
}

async function loadPage() {
  if (!productId.value) return
  loading.value = true
  try {
    const [detailRes, holdingsRes, fundsRes, chartsRes] = await Promise.all([
      getPortfolioProductDetail(productId.value),
      getPortfolioHoldings(productId.value).catch(() => null),
      collectPages(pageNo=>getFunds({pageNo,pageSize:100})),
      http.get<unknown,ApiResponse<Position[]>>('/api/operation/product-data/'+productId.value+'/positions'),
    ])
    detail.value = detailRes.data
    positions.value = chartsRes.data || []
    funds.value = fundsRes
    holdings.value = (holdingsRes?.data || detailRes.data?.holdings || []).map(toEditableHolding)
  } finally {
    loading.value = false
  }
}

onMounted(loadPage)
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
  gap: 24px;
  flex-wrap: wrap;
  color: #64748b;
  font-size: 13px;
}

.holding-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 360px;
  gap: 16px;
  align-items: start;
}

.holding-main,
.holding-side {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.holding-bottom-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  gap: 16px;
}

.validation-result {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 16px;
  border: 1px solid #fed7aa;
  border-radius: 8px;
  background: #fff7ed;
  color: #f97316;
}

.validation-result.is-pass {
  border-color: #bbf7d0;
  background: #f0fdf4;
  color: #16a34a;
}

.validation-result span {
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: #fff;
  font-size: 24px;
}

.validation-result strong,
.validation-result p {
  margin: 0;
}

.summary-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin: 16px 0;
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

.candidate-list {
  display: flex;
  flex-direction: column;
}

@media (max-width: 1380px) {
  .holding-layout,
  .holding-bottom-grid {
    grid-template-columns: 1fr;
  }

  .product-hero :deep(.el-card__body) {
    flex-direction: column;
  }
}
</style>
