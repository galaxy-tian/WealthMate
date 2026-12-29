<template>
  <div class="operation-page product-performance-page" v-loading="loading">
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
            <span>投资者类型：{{ investorType }}</span>
            <span>对比组合：{{ benchmarkText }}</span>
            <span>成立日期：{{ formatDate(detail?.createdAt) }}</span>
            <span>最新净值：{{ formatDecimal(summary?.latestNav) }}</span>
            <span>上架状态：{{ detail?.status==='LISTED'?'在售':'未在售' }}</span>
          </div>
        </div>
      </div>
      <div class="operation-actions">
        <el-button type="primary" :icon="Download" @click="exportCsv" :disabled="!navLine.length">导出报告</el-button>
        <el-button type="primary" plain @click="compare">对比基准</el-button>
        <el-select v-if="choosing" v-model="benchmarkId" clearable filterable placeholder="选择在售对比组合" :loading="benchmarkBusy" style="width:205px" @change="chooseBenchmark">
          <el-option v-for="row in benchmarkChoices" :key="row.productId" :label="row.productName" :value="row.productId" />
        </el-select>
        <el-date-picker v-model="dateRange" type="daterange" range-separator="-" start-placeholder="开始日期" end-placeholder="结束日期" value-format="YYYY-MM-DD" />
      </div>
    </el-card>

    <el-alert
      title="对比组合以共同区间首日净值归一为 1，超额取相同期末收益之差。年化收益须满一年，月收益按相邻月末净值计算，未结束月份截至所选日期。"
      type="warning"
      show-icon
      :closable="false"
    />

    <el-row :gutter="14" class="operation-row">
      <el-col v-for="card in metricCards" :key="card.title" :xl="4" :lg="8" :md="8" :sm="12" :xs="24">
        <OperationMetricCard v-bind="card" />
      </el-col>
    </el-row>

    <div class="performance-layout">
      <div class="performance-main">
        <div class="chart-top-grid">
          <ChartCard
            title="净值走势对比"
            source="/api/portfolio-products/{id}/charts"
            :option="navCompareOption"
            :empty="benchmarkId ? aligned.length < 2 : navLine.length === 0"
            empty-text="暂无净值走势数据"
            height="340"
          />
          <ChartCard
            title="回撤曲线"
            source="/api/portfolio-products/{id}/charts 前端聚合"
            :option="drawdownOption"
            :empty="drawdownLine.length === 0"
            empty-text="暂无回撤曲线数据"
            height="340"
          />
        </div>

        <div class="chart-grid">
          <ChartCard
            title="月度收益"
            source="已有收益数据前端聚合"
            :option="monthlyReturnOption"
            :empty="monthlyReturns.length === 0"
            height="280"
          />
          <ChartCard
            title="日收益分布"
            source="已有收益数据前端聚合"
            :option="returnDistributionOption"
            :empty="returnDistribution.length === 0"
            height="280"
          />
          <ChartCard
            title="风险收益散点图"
            source="/api/portfolio-products/{id}/performance-summary"
            :option="riskReturnOption"
            :empty="!hasRiskReturnPoint"
            height="280"
          />
        </div>

        <div class="table-grid">
          <el-card class="operation-card" shadow="never">
            <template #header><div class="operation-card-title">区间收益表现</div></template>
            <el-table :data="intervalRows" stripe>
              <el-table-column label="指标" prop="name" min-width="140" />
              <el-table-column label="近 1 月" width="110">
                <template #default="{ row }">{{ row.m1 }}</template>
              </el-table-column>
              <el-table-column label="近 3 月" width="110">
                <template #default="{ row }">{{ row.m3 }}</template>
              </el-table-column>
              <el-table-column label="近 6 月" width="110">
                <template #default="{ row }">{{ row.m6 }}</template>
              </el-table-column>
              <el-table-column label="近 1 年" width="110">
                <template #default="{ row }">{{ row.y1 }}</template>
              </el-table-column>
              <el-table-column label="成立以来" width="120">
                <template #default="{ row }">{{ row.inception }}</template>
              </el-table-column>
            </el-table>
          </el-card>

          <el-card class="operation-card" shadow="never">
            <template #header>
              <div class="operation-card-header">
                <div class="operation-card-title">最近一次日终收益归因</div>
            <span v-if="contributions.length">{{ contributions[0].baseDate }} 至 {{ contributions[0].navDate }}</span>
              </div>
            </template>
            <el-table :data="attributionRows" stripe empty-text="暂无已完成的日终归因记录">
              <el-table-column label="贡献来源" prop="name" min-width="130" />
              <el-table-column label="基金收益" prop="returnValue" width="110" />
              <el-table-column label="加权贡献" prop="ratio" width="110" />

            </el-table>
          </el-card>
        </div>
      </div>

      <div class="performance-side">
        <el-card class="operation-card" shadow="never">
          <template #header><div class="operation-card-title">指标口径</div></template>
          <div class="summary-list">
            <div><span>首日净值</span><strong>{{ source?.firstDate ? source.firstDate+' · '+formatDecimal(source.firstNav) : '待估值' }}</strong></div>
            <div><span>初始来源</span><strong>{{ !source?.firstDate ? '暂无记录' : source.handedOff ? '交接产品课程初始值' : '历史净值记录' }}</strong></div>
            <div><span>最近净值来源</span><strong>{{ source?.runId ? '日终批次 '+source.runId : source?.lastDate ? '产品净值表' : '暂无记录' }}</strong></div>
            <div><span>净值日期</span><strong>{{ source?.lastDate || '暂无记录' }}</strong></div>
            <div><span>币种</span><strong>人民币</strong></div>
          </div>
          <SourceTag source="/api/portfolio-products/{id}/performance-summary + charts" />
        </el-card>

        <el-card class="operation-card" shadow="never">
          <template #header><div class="operation-card-title">策略说明</div></template>
            <p class="side-copy">{{ cleanText(detail?.description) || '暂无策略说明。' }}</p>
            <SourceTag source="产品描述字段" />
        </el-card>

        <el-card class="operation-card" shadow="never">
          <template #header><div class="operation-card-title">风险提示</div></template>
          <div class="risk-list">
            <div>本产品不保本，可能发生亏损。</div>
            <div>过往业绩不代表未来表现。</div>
            <div>市场有风险，投资需谨慎。</div>
          </div>
        </el-card>

        <el-card class="operation-card" shadow="never">
          <template #header><div class="operation-card-title">相关工具</div></template>
          <div class="tool-links">
            <el-button link type="primary" @click="router.push(`/operation/products/${productId}/rules`)">交易规则管理</el-button>
            <el-button link type="primary" @click="router.push(`/operation/products/${productId}/holdings`)">成分基金管理</el-button>
          </div>
        </el-card>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Download, TrendCharts, Warning, Aim, DataLine, Histogram, Trophy } from '@element-plus/icons-vue'
import ChartCard from '@/components/chart/ChartCard.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import StatusTag from '@/components/common/StatusTag.vue'
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import { getPortfolioProducts, getPortfolioCharts, getPortfolioPerformanceSummary, getPortfolioProductDetail, getProductPerformance } from '@/api/portfolio'
import { formatDecimal, cleanText, formatDate, riskText, riskType } from '@/utils/format'
import { createScatterOption } from '@/utils/chartOptions'
import { metricBarOption, multiLineOption } from '@/utils/operationChart'
import type { ChartMetricItem, ApiResponse } from '@/types/common'
import { collectPages } from '@/utils/searchPages'
import { drawdowns, monthlyChanges, periodMetrics, type Quote } from '@/utils/navMetrics'
import http from '@/api/http'
import type { PortfolioProduct, PortfolioCharts, PortfolioPerformanceSummary, PortfolioProductDetail, ProductPerformance } from '@/types/portfolio'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const detail = ref<PortfolioProductDetail | null>(null)
const summary = ref<PortfolioPerformanceSummary | null>(null)
const charts = ref<PortfolioCharts | null>(null)
const performances = ref<ProductPerformance[]>([])
const dateRange = ref<[string, string] | []>([])
const productId = computed(() => Number(route.params.id))

const investorType = computed(() => detail.value?.suitableCustomer || '未设置')
const benchmarkId = ref<number>()
const benchmarkChoices = ref<PortfolioProduct[]>([])
const benchmarkQuotes = ref<Quote[]>([])
const benchmarkText = computed(()=>benchmarkChoices.value.find(row=>row.productId===benchmarkId.value)?.productName || '未选择')
const benchmarkBusy = ref(false)
const choosing = ref(false)
const allQuotes = computed<Quote[]>(()=> {
  const navs = charts.value?.navLine?.length
    ? charts.value.navLine.map(q=>({date:String(q.date),value:Number(q.value)}))
    : performances.value.map(q=>({date:String(q.performanceDate || ''),value:Number(q.nav)}))
  return navs.filter(q=>q.value>0 && q.date).sort((a,b)=>a.date.localeCompare(b.date))
})
const navLine = computed(()=>allQuotes.value.filter(inRange))
function inRange(q:{date:string}) {
  const [from,to]=dateRange.value || []
  return !from || !to || q.date>=from && q.date<=to
}
const dailyReturns = computed(()=>allQuotes.value.slice(1).map((row,i)=>({
  date:row.date,value:(row.value/allQuotes.value[i].value-1)*100,
})).filter(inRange))
const drawdownLine = computed(()=> drawdowns(navLine.value).map(row=>({...row,value:row.value*100})))
const monthlyReturns = computed(()=>monthlyChanges(allQuotes.value.filter(row=>!dateRange.value?.[1] || row.date<=dateRange.value[1]))
  .filter(row=>!dateRange.value?.[0] || row.name>=dateRange.value[0].slice(0,7)).slice(-8))

const aligned = computed(()=>{
  const benchmark = new Map(benchmarkQuotes.value.map(x=>[x.date,x.value]))
  const points = navLine.value.filter(row=>benchmark.has(row.date))
  if(!benchmarkId.value || !points.length) return []
  return points.map(row=>({date:row.date,primary:row.value/points[0].value,base:benchmark.get(row.date)!/benchmark.get(points[0].date)!}))
})
const comparison = computed(()=>{
  if(!benchmarkId.value) return [{name:'本产品净值',data:navLine.value}]
  return [
    {name:'本产品',data:aligned.value.map(row=>({date:row.date,value:row.primary}))},
    {name:benchmarkText.value,data:aligned.value.map(row=>({date:row.date,value:row.base}))},
  ]
})
const summaryMetrics=computed(()=>periodMetrics(navLine.value))
const hasRiskReturnPoint=computed(()=>summaryMetrics.value?.vol!=null)
const navCompareOption=computed(()=>multiLineOption(comparison.value))
const drawdownOption=computed(()=>multiLineOption([{name:'回撤（%）',data:drawdownLine.value}]))
const monthlyReturnOption=computed(()=>metricBarOption('月度收益（%）',monthlyReturns.value,false))
const returnDistribution = computed<ChartMetricItem[]>(() => {
  if (!dailyReturns.value.length) return []
  const bounds=[-Infinity,-3,-1,0,1,3,Infinity]
  const labels=['低于 -3%','-3% 至 -1%','-1% 至 0','0 至 1%','1% 至 3%','3% 及以上']
  return labels.map((name,i)=>({name,value:dailyReturns.value.filter(row=>row.value>=bounds[i]&&row.value<bounds[i+1]).length}))
})
const returnDistributionOption=computed(()=>metricBarOption('净值日数',returnDistribution.value,false))
const riskReturnOption=computed(()=>createScatterOption('本产品',
    hasRiskReturnPoint.value ? [[summaryMetrics.value!.vol!*100,summaryMetrics.value!.ret*100]] : [],
    {xName:'年化波动率（%）',yName:'区间收益（%）'}))
const excess = computed(()=>{
  const rows=aligned.value
  if(rows.length<2) return null
  return rows[rows.length-1].primary-rows[rows.length-1].base
})
function pct(x:number | undefined | null) {
  return x==null || !Number.isFinite(x)?'—':formatDecimal(x*100)+'%'
}
const metricCards=computed(()=>[
  {title:'年化收益率',value:pct(summaryMetrics.value?.annual),icon:TrendCharts},
  {title:'区间收益',value:pct(summaryMetrics.value?.ret),icon:Trophy},
  {title:'最大回撤',value:pct(summaryMetrics.value?.peakLoss),icon:Warning},
  {title:'净值日数',value:String(navLine.value.length),icon:Aim},
  {title:'年化波动率',value:pct(summaryMetrics.value?.vol),icon:DataLine},
  {title:'超额收益',value:pct(excess.value),icon:Histogram},
])
const intervalRows=computed(()=>{
  const rows = [1,3,6,12,undefined].map(m=>periodMetrics(allQuotes.value,m))
  return (['ret','peakLoss','vol'] as const).map((key,i)=>({
    name:['本产品','最大回撤','年化波动率'][i],
    m1:pct(rows[0]?.[key]),m3:pct(rows[1]?.[key]),m6:pct(rows[2]?.[key]),
    y1:pct(rows[3]?.[key]),inception:pct(rows[4]?.[key]),
  }))
})
type Contribution={name:string;fundReturn:number;contribution:number;baseDate:string;navDate:string}
type ValuationSource = {firstDate?:string;firstNav?:number;lastDate?:string;handedOff:boolean;runId?:number}
const source = ref<ValuationSource>()
const contributions=ref<Contribution[]>([])
const attributionRows=computed(()=>contributions.value.map(row=>({
  name:row.name,returnValue:pct(Number(row.fundReturn)),ratio:pct(Number(row.contribution)),
})))
async function chooseBenchmark(id?:number) {
  benchmarkQuotes.value=[]
  if(!id)return
  benchmarkBusy.value=true
  try{
    const res=await getPortfolioCharts(id)
    if(benchmarkId.value!==id)return
    benchmarkQuotes.value=(res.data.navLine || []).map(x=>({date:String(x.date),value:Number(x.value)})).filter(x=>x.value>0)
    if(aligned.value.length<2) ElMessage.warning('该区间内不足两个共同净值日')
  } finally{benchmarkBusy.value=false}
}
async function compare() {
  choosing.value=true
  if(benchmarkChoices.value.length)return
  const choices=await collectPages(pageNo=>getPortfolioProducts({pageNo,pageSize:100,status:'LISTED'}))
  benchmarkChoices.value=choices.filter(row=>row.productId!==productId.value)
}
function exportCsv(){
  const lines=['净值日,产品净值,区间回撤(%),对比组合归一净值']
  const base=new Map(aligned.value.map(q=>[q.date,q.base]))
  navLine.value.forEach((q,i)=>lines.push([q.date,q.value,drawdownLine.value[i].value.toFixed(6),base.get(q.date)??''].join(',')))
  const url=URL.createObjectURL(new Blob(['\ufeff'+lines.join('\r\n')],{type:'text/csv;charset=utf-8'}))
  const link=document.createElement('a')
  link.href=url
  link.download='组合绩效-'+productId.value+'.csv'
  link.click()
  setTimeout(()=>URL.revokeObjectURL(url),500)
}

async function loadPage() {
  if (!productId.value) return
  loading.value = true
  try {
    const [detailRes, summaryRes, chartsRes, performanceRes, attributionRes, sourceRes] = await Promise.all([
      getPortfolioProductDetail(productId.value),
      getPortfolioPerformanceSummary(productId.value).catch(() => null),
      getPortfolioCharts(productId.value).catch(() => null),
      getProductPerformance(productId.value).catch(() => null),
      http.get<unknown,ApiResponse<Contribution[]>>('/api/operation/valuation/products/'+productId.value+'/contributions').catch(()=>null),
      http.get<unknown,ApiResponse<ValuationSource>>('/api/operation/valuation/products/'+productId.value+'/source').catch(()=>null),
    ])
    source.value = sourceRes?.data
    contributions.value = attributionRes?.data || []
    detail.value = detailRes.data
    summary.value = summaryRes?.data || null
    charts.value = chartsRes?.data || null
    performances.value = performanceRes?.data || detailRes.data?.performanceList || []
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

.performance-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 320px;
  gap: 16px;
  align-items: start;
}

.performance-main,
.performance-side {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.chart-top-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(0, 0.65fr);
  gap: 16px;
}

.chart-grid,
.table-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.table-grid {
  grid-template-columns: minmax(0, 1fr) minmax(0, 0.85fr);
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

.side-copy {
  margin: 0 0 12px;
  color: #53627a;
  line-height: 1.7;
}

.risk-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  color: #f97316;
}

.tool-links {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 8px;
}

@media (max-width: 1380px) {
  .performance-layout,
  .chart-top-grid,
  .chart-grid,
  .table-grid {
    grid-template-columns: 1fr;
  }

  .product-hero :deep(.el-card__body) {
    flex-direction: column;
  }
}
</style>
