<template>
  <div class="client-flow-page ai-advisor-page" v-loading="loading">
    <div class="ai-page-top">
      <div>
        <h1>智能投顾助手</h1>
      </div>
    </div>

    <div class="ai-grid">
      <main class="ai-main">
        <el-card class="ai-hero flow-card" shadow="never">
          <div class="ai-hero__content">
            <div class="capability-row">
              <button
                v-for="item in sceneOptions"
                :key="item.scene"
                type="button"
                :class="{ active: item.scene === currentScene, disabled: !item.enabled }"
                :aria-pressed="item.scene === currentScene"
                @click="selectScene(item)"
              >
                <span>{{ item.label }}</span>
                <em v-if="!item.enabled">建设中</em>
              </button>
            </div>

            <div class="ai-input">
              <el-input
                v-model="question"
                size="large"
                :placeholder="selectedSceneOption.placeholder"
                :disabled="chatLoading"
                @keyup.enter="askQuestion"
              />
              <el-button v-if="chatLoading" type="warning" @click="stopGeneration">停止生成</el-button>
              <el-button v-else type="primary" size="large" aria-label="发送问题" :icon="Promotion" :disabled="!question.trim()" @click="askQuestion" />
            </div>

            <div class="quick-question-row">
              <el-button
                v-for="item in quickQuestions"
                :key="item"
                link
                type="primary"
                size="small"
                :disabled="chatLoading"
                @click="askQuick(item)"
              >
                {{ item }}
              </el-button>
            </div>
          </div>

        </el-card>

        <el-card class="flow-card chat-card" shadow="never">
          <template #header>
            <div class="flow-card__header">
              <span>智能问答</span>
              <AdvisorHistory />
              <SourceTag :source="selectedSceneOption.source" />
            </div>
          </template>
          <div ref="chatListRef" class="chat-list">
            <div v-for="item in chats" :key="item.id" class="chat-bubble" :class="item.role">
              <strong>{{ item.role === 'assistant' ? '投顾助手' : '我' }}</strong>
              <div class="chat-content">
                {{ item.content }}<span v-if="item.streaming" class="stream-cursor">|</span>
              </div>
              <div v-if="item.role === 'assistant' && item.source" class="chat-meta" :class="{ mock: item.mock }">
                {{ item.source }}
              </div>
              <PortfolioDiagnosisPanel v-if="item.role === 'assistant' && item.diagnosis" :diagnosis="item.diagnosis" />
              <AiAnalysisPanel
                v-if="item.role === 'assistant' && item.analysis && item.scene"
                :scene="item.scene"
                :payload="item.analysis"
              />
              <el-alert
                v-else-if="item.role === 'assistant' && item.scene === 'PORTFOLIO_DIAGNOSIS' && item.completed && !item.diagnosis && !item.mock && !item.streaming"
                class="diagnosis-missing"
                title="本次未获取到结构化组合诊断数据"
                type="warning"
                :closable="false"
                show-icon
              />
              <el-alert
                v-else-if="item.role === 'assistant' && isAnalysisScene(item.scene) && item.completed && !item.analysis && !item.mock && !item.streaming"
                class="diagnosis-missing"
                title="本次未获取到结构化分析数据"
                type="warning"
                :closable="false"
                show-icon
              />
            </div>
          </div>
        </el-card>

        <el-card class="flow-card insight-card" shadow="never">
          <div class="advisor-tabs">
            <button
              v-for="tab in advisorTabs"
              :key="tab.key"
              type="button"
              :class="{ active: activeAdvisorTab === tab.key }"
              @click="activeAdvisorTab = tab.key"
            >
              {{ tab.label }}
            </button>
          </div>

          <section class="market-brief">
            <div>
              <h3>{{ activeAdvisorTabLabel }}</h3>
              <p>
                推荐范围取自已上架且风险等级不超过本人有效测评的组合，按等级接近度排列。
              </p>
            </div>
            <div class="sector-list">
              <div v-for="item in marketItems" :key="item.name">
                <span>{{ item.name }}</span>
                <strong>{{ item.value }}</strong>
              </div>
            </div>
          </section>
        </el-card>

        <el-card class="flow-card" shadow="never">
          <template #header>
            <div class="flow-card__header">
              <span>为你推荐组合</span>
              <router-link to="/portfolios">查看更多组合</router-link>
            </div>
          </template>
          <div class="portfolio-recommend">
            <ProductMiniCard
              v-for="item in recommendedPortfolios"
              :key="item.productId"
              :title="cleanText(item.productName)"
              :code="item.productCode"
              :risk="item.riskLevel"
              :return-value="item.summary?.returnSinceInception == null ? null : item.summary.returnSinceInception * 100"
              meta="成立以来收益"
              @detail="$router.push(`/portfolios/${item.productId}`)"
            />
          </div>
          <EmptyState v-if="recommendedPortfolios.length === 0" description="暂无与有效测评匹配的在售组合" />
        </el-card>

        <el-card class="flow-card advice-card" shadow="never">
          <template #header>
            <div class="flow-card__header">
              <span>最新建议</span>
              <SourceTag source="资产 / 风险数据生成" />
            </div>
          </template>
          <div class="suggestion-list">
            <div v-for="item in suggestions" :key="item.title" class="suggestion-item">
              <div class="suggestion-copy">
                <h3>{{ item.title }}</h3>
                <p>{{ item.content }}</p>
              </div>
              <el-button v-if="item.actionPath" type="primary" plain @click="$router.push(item.actionPath)">
                {{ item.actionText || '查看' }}
              </el-button>
            </div>
          </div>
        </el-card>
      </main>

      <aside class="ai-side">
        <el-card class="flow-card market-card" shadow="never">
          <template #header>
            <div class="flow-card__header">
              <span>组合概览</span>
              <SourceTag source="/api/client/recommendations" />
            </div>
          </template>
          <div class="market-news">
            <div v-for="item in marketItems" :key="item.name">
              <span>{{ item.name }}</span>
              <strong>{{ item.value }}</strong>
              <em>{{ item.note }}</em>
            </div>
          </div>
          <router-link class="more-link" to="/client/funds">查看更多</router-link>
        </el-card>

        <el-card class="flow-card profile-card" shadow="never">
          <template #header>
            <div class="flow-card__header">
              <span>你的投资画像</span>
              <SourceTag source="/api/customers + 资产接口" />
            </div>
          </template>
          <ChartCard title="账户资产构成" :option="riskDonutOption" :empty="!allocationRows.length" height="220" />
          <div class="profile-summary">
            <div><span>风险等级</span><strong>{{ riskText(context?.customer?.riskLevel) }}</strong></div>
            <div><span>持仓数量</span><strong>{{ context?.incompletePositions ? '未完整' : fundValues.length }}</strong></div>
            <div><span>总资产</span><strong>{{ formatMoney(totalAsset) }} 元</strong></div>
          </div>
          <details v-if="context?.portfolio?.balances?.length" class="account-list">
            <summary>分账户核对 · {{ context.portfolio.assetDate || '当前账面余额' }}</summary>
            <div v-for="row in context.portfolio.balances" :key="row.accountId">
              <span>{{ row.maskedNo }}</span><strong>{{ formatMoney(row.total) }} 元</strong>
            </div>
          </details>
        </el-card>

        <el-card class="flow-card diagnosis-overview" shadow="never">
          <template #header>
            <div class="flow-card__header">
              <span>持仓诊断（概览）</span>
              <SourceTag source="/api/wealth-accounts/{id}/positions" />
            </div>
          </template>
          <p v-if="!context">账户数据暂不可用</p>
          <template v-else>
            <p>{{ context.portfolio?.valuationNotice || ('估值日 ' + (context.portfolio?.assetDate || '暂无快照')) }}</p>
            <div class="diagnosis-grid">
              <div><span>可用现金</span><strong>{{ formatMoney(context.portfolio?.availableCash) }}</strong></div>
              <div><span>累计收益</span><strong>{{ formatMoney(context.portfolio?.accumulatedIncome) }}</strong></div>
              <div><span>组合市值</span><strong>{{ formatMoney(context.portfolio?.portfolioAsset) }}</strong></div>
              <div><span>最大单只基金占比</span><strong>{{ concentration }}</strong></div>
            </div>
            <p class="flow-muted">单只占比按当前已确认持仓的基金市值合并计算，分母为全部基金市值。</p>
          </template>
        </el-card>

        <el-card class="flow-card faq-card" shadow="never">
          <template #header>
            <div class="flow-card__header">
              <span>热门问答</span>
              <el-button link type="primary">换一换</el-button>
            </div>
          </template>
          <div class="faq-list">
            <button v-for="item in quickQuestions" :key="item" type="button" :disabled="chatLoading" @click="askQuick(item)">
              {{ item }}
            </button>
          </div>
          
        </el-card>
      </aside>
    </div>

    <el-dialog v-model="fundSelectorVisible" title="选择基金" width="640px" append-to-body>
      <div class="fund-selector">
        <el-input
          v-model="fundKeyword"
          clearable
          placeholder="搜索基金代码或名称"
          :disabled="fundLoading"
          @keyup.enter="searchFundOptions"
        >
          <template #append>
            <el-button :loading="fundLoading" @click="searchFundOptions">搜索</el-button>
          </template>
        </el-input>
        <div class="fund-option-list">
          <button v-for="item in fundOptions" :key="item.fundCode" type="button" @click="chooseFund(item)">
            <strong>{{ item.fundName || '数据暂不可用' }}</strong>
            <span>{{ item.fundCode }}</span>
            <em>{{ item.companyName || '数据暂不可用' }}</em>
          </button>
          <EmptyState v-if="!fundLoading && fundOptions.length === 0" description="数据暂不可用" />
        </div>
      </div>
      <template #footer>
        <el-button @click="fundSelectorVisible = false">取消</el-button>
      </template>
    </el-dialog>

    <div class="ai-disclaimer">
      智能生成内容仅供参考，不构成投资建议。投资有风险，决策需谨慎。
    </div>
  </div>
</template>

<script setup lang="ts">
import AdvisorHistory from './AdvisorHistory.vue'
import http from '@/api/http' 
import { collectPages } from '@/utils/searchPages'
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Promotion } from '@element-plus/icons-vue'
import ChartCard from '@/components/chart/ChartCard.vue'
import AiAnalysisPanel from '@/components/client/AiAnalysisPanel.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import PortfolioDiagnosisPanel from '@/components/client/PortfolioDiagnosisPanel.vue'
import ProductMiniCard from '@/components/product/ProductMiniCard.vue'
import { getFunds } from '@/api/fund'
import {
  aiQuickQuestionsByScene,
  aiSceneOptions,
  buildAiSuggestions,
  generateRuleAdvisorReply,
  getAiAdvisorContext,
  streamChatWithAiAdvisor,
  type AiSceneOption,
} from '@/api/aiAdvisor'
import { createPieOption } from '@/utils/chartOptions'
import { cleanText, formatMoney, riskText, toNumber } from '@/utils/format'
import type { AiAdvisorContext, AiChatMessage, AiChatScene } from '@/types/aiAdvisor'
import type { FundListItem } from '@/types/fund'
import type { EChartsOption } from 'echarts'

const loading = ref(false)
const chatLoading = ref(false)
const question = ref('')
const currentScene = ref<AiChatScene>('KNOWLEDGE_QA')
const conversationIds = reactive<Partial<Record<AiChatScene, string>>>({})
const activeAbortController = ref<AbortController | null>(null)
const chatListRef = ref<HTMLElement | null>(null)
const context = ref<AiAdvisorContext | null>(null)
const activeAdvisorTab = ref('recommend')
const fundSelectorVisible = ref(false)
const fundKeyword = ref('')
const fundOptions = ref<FundListItem[]>([])
const fundLoading = ref(false)
const selectedFund = ref<FundListItem | null>(null)
const chats = ref<AiChatMessage[]>([
  {
    id: 'welcome',
    role: 'assistant',
    content: '你好，我是智能投顾助手。我会通过本地大模型与知识库回答你的投顾问题，并结合系统内风险、资产和持仓数据提供解释性建议。',
    createdAt: new Date().toISOString(),
    source: '系统提示',
    mock: false,
    scene: 'KNOWLEDGE_QA',
  },
])

const sceneOptions = aiSceneOptions
const selectedSceneOption = computed(() => sceneOptions.find((item) => item.scene === currentScene.value) || sceneOptions.find((item) => item.scene === 'KNOWLEDGE_QA')!)
const quickQuestions = computed(() => aiQuickQuestionsByScene[currentScene.value] || aiQuickQuestionsByScene.KNOWLEDGE_QA)
const STREAM_DIAGNOSIS_SOURCE = '本地 model-gateway 流式组合诊断'
const STOPPED_MESSAGE = '回答已停止生成'
const INTERRUPTED_MESSAGE = '回答生成中断，请稍后重试'
const LOCAL_FALLBACK_SOURCE = '本地规则降级'
const STREAM_FALLBACK_PREFIX = '真实智能服务请求暂时失败，以下为本地规则降级回答：'
const PAGE_DATA_LOADING_FALLBACK = '智能投顾服务暂时不可用，当前页面数据仍在加载，建议稍后重试或先查看风险画像、持仓和组合信息。'
const defaultScenePrompts: Partial<Record<AiChatScene, string>> = {
  MARKET_ANALYSIS: '请基于系统内最新有效数据进行市场解读。',
  STRATEGY_ADVICE: '请基于我的有效风险等级和当前资产配置给出策略方向。',
  RISK_ASSESSMENT: '请评估我的风险承受能力及当前组合风险。',
}

const advisorTabs = [
  { key: 'recommend', label: '为你推荐' },
  { key: 'market', label: '市场解读' },
  { key: 'diagnosis', label: '组合诊断' },
  { key: 'advice', label: '投资建议' },
  { key: 'funds', label: '基金筛选' },
]

const activeAdvisorTabLabel = computed(() => advisorTabs.find((item) => item.key === activeAdvisorTab.value)?.label || '为你推荐')
const recommendedPortfolios = computed(() => context.value?.recommendedPortfolios.slice(0, 2) || [])
const suggestions = computed(() => (context.value ? buildAiSuggestions(context.value) : []))
const totalAsset = computed(() => context.value?.portfolio?.totalAsset)
const marketItems = computed(() => [
  { name: '在售组合', value: context.value?.listedCount ?? '—', note: '全部在售' },
  { name: '风险匹配', value: context.value?.recommendedPortfolios.length ?? '—', note: '符合本人测评' },
  { name: '财富账户', value: context.value?.portfolio?.accountCount ?? '—', note: '本人有效账户' },
])
const allocationRows = computed(() => (context.value?.portfolio?.allocations ?? [])
  .filter(a => a.amount > 0).map(a => ({name: a.assetTypeLabel, value: a.amount})))
const riskDonutOption = computed<EChartsOption>(() => createPieOption('资产金额', allocationRows.value))
const fundValues = computed(() => {
  const values = new Map<number,number>()
  for (const line of context.value?.positions ?? []) {
    if (line.fundId == null || toNumber(line.marketValue)<=0) continue
    values.set(line.fundId, (values.get(line.fundId) ?? 0) + toNumber(line.marketValue))
  }
  return [...values.values()]
})
const concentration = computed(() => {
  const sum = fundValues.value.reduce((a,b) => a+b,0)
  return !sum || context.value?.incompletePositions ? '暂无数据' : (Math.max(...fundValues.value)*100/sum).toFixed(2)+'%'
})

let scrollTimer: number | null = null
const STREAM_SENTENCE_BREAKS = new Set([0x000a, 0x0021, 0x003f, 0x3002, 0xff01, 0xff1f])
const STREAM_SHORT_PAUSES = new Set([0x002c, 0x003b, 0x3001, 0xff0c, 0xff1b])

function sleep(ms: number) {
  return new Promise<void>((resolve) => {
    window.setTimeout(resolve, ms)
  })
}

function scheduleScroll() {
  if (scrollTimer !== null) return
  scrollTimer = window.setTimeout(async () => {
    scrollTimer = null
    await nextTick()
    if (chatListRef.value) {
      chatListRef.value.scrollTop = chatListRef.value.scrollHeight
    }
  }, 80)
}

function splitAssistantStreamText(text: string) {
  const chunks: string[] = []
  let buffer = ''
  for (const char of text) {
    buffer += char
    const shouldFlush = isStreamSentenceBreak(char) || isStreamShortPause(char) || buffer.length >= 2
    if (shouldFlush) {
      chunks.push(buffer)
      buffer = ''
    }
  }
  if (buffer) chunks.push(buffer)
  return chunks
}

function isStreamSentenceBreak(char: string) {
  const code = char.codePointAt(0)
  return code !== undefined && STREAM_SENTENCE_BREAKS.has(code)
}

function isStreamShortPause(char: string) {
  const code = char.codePointAt(0)
  return code !== undefined && STREAM_SHORT_PAUSES.has(code)
}

function getAssistantStreamDelay(chunk: string) {
  if ([...chunk].some(isStreamSentenceBreak)) return 46
  if ([...chunk].some(isStreamShortPause)) return 30
  return 14 + Math.floor(Math.random() * 5)
}

async function renderAssistantMessageStream(
  message: AiChatMessage,
  text: string,
  shouldStop: () => boolean = () => false,
) {
  for (const chunk of splitAssistantStreamText(text)) {
    if (shouldStop()) break
    message.content += chunk
    scheduleScroll()
    await sleep(getAssistantStreamDelay(chunk))
  }
}

async function revealLatestDiagnosisStart() {
  await nextTick()
  const container = chatListRef.value
  if (!container) return
  const panels = container.querySelectorAll<HTMLElement>('.diagnosis-panel, .analysis-panel, .diagnosis-missing')
  const panel = panels.item(panels.length - 1)
  if (!panel) return
  const containerRect = container.getBoundingClientRect()
  const panelRect = panel.getBoundingClientRect()
  const targetTop = container.scrollTop + panelRect.top - containerRect.top - 24
  const gentleLimit = container.scrollTop + Math.max(container.clientHeight * 0.65, 220)
  const maxScrollTop = Math.max(container.scrollHeight - container.clientHeight, 0)
  const nextTop = Math.max(Math.min(targetTop, gentleLimit, maxScrollTop), 0)
  container.scrollTo({ top: nextTop, behavior: 'smooth' })
}

function askQuick(text: string) {
  if (chatLoading.value) return
  question.value = text
  askQuestion()
}

function selectScene(option: AiSceneOption) {
  if (chatLoading.value) return
  if (!option.enabled) {
    ElMessage.info('该智能服务场景正在建设中，暂未开放')
    return
  }
  currentScene.value = option.scene === 'FUND_SCREENING' ? 'FUND_DIAGNOSIS' : option.scene
  if (currentScene.value === 'FUND_DIAGNOSIS') {
    selectedFund.value = null
    openFundSelector()
    return
  }
  const prompt = defaultScenePrompts[currentScene.value]
  if (prompt) {
    question.value = prompt
    askQuestion()
  }
}

function stopGeneration() {
  activeAbortController.value?.abort()
}

function isAnalysisScene(scene?: AiChatScene) {
  return Boolean(scene && ['MARKET_ANALYSIS', 'FUND_DIAGNOSIS', 'FUND_SCREENING', 'STRATEGY_ADVICE', 'RISK_ASSESSMENT'].includes(scene))
}

async function openFundSelector() {
  fundSelectorVisible.value = true
  fundKeyword.value = ''
  fundOptions.value = []
  await searchFundOptions()
}

async function searchFundOptions() {
  fundLoading.value = true
  try {
    const keyword = fundKeyword.value.trim() || undefined
    fundOptions.value = await collectPages(pageNo => getFunds({keyword, pageNo, pageSize:100}))
  } finally {
    fundLoading.value = false
  }
}

function chooseFund(fund: FundListItem) {
  selectedFund.value = fund
  fundSelectorVisible.value = false
  currentScene.value = 'FUND_DIAGNOSIS'
  question.value = `请诊断基金 ${fund.fundName || fund.fundCode}。`
  askQuestion()
}

async function askQuestion() {
  const text = question.value.trim()
  if (!text || chatLoading.value) return
  // General questions have no account facts. Route balance lookups to the signed-in portfolio context.
  if (currentScene.value === 'KNOWLEDGE_QA' && /我的账户余额|我的持仓|总资产|可用现金|我的资产|持仓市值/.test(text)) {
    currentScene.value = 'PORTFOLIO_DIAGNOSIS'
  }
  const scene = currentScene.value
  const requestFund = selectedFund.value
  if (scene === 'FUND_DIAGNOSIS' && !requestFund?.fundCode) {
    ElMessage.warning('请先选择基金')
    openFundSelector()
    return
  }
  const sceneOption = selectedSceneOption.value
  chats.value.push({ id: `user-${Date.now()}`, role: 'user', content: text, createdAt: new Date().toISOString(), scene })
  const assistantMessage = reactive<AiChatMessage>({
    id: `assistant-${Date.now()}`,
    role: 'assistant',
    content: '',
    createdAt: new Date().toISOString(),
    source: scene === 'PORTFOLIO_DIAGNOSIS' ? STREAM_DIAGNOSIS_SOURCE : sceneOption.source,
    mock: false,
    streaming: true,
    scene,
    diagnosis: null,
    pendingDiagnosis: null,
    analysis: null,
    pendingAnalysis: null,
    completed: false,
  })
  chats.value.push(assistantMessage)
  question.value = ''
  chatLoading.value = true
  scheduleScroll()

  const abortController = new AbortController()
  activeAbortController.value = abortController
  let receivedVisibleContent = false
  let renderCancelled = false
  let renderVersion = 0
  let streamCompletedEvent: { conversationId?: string; messageId?: string; scene?: AiChatScene } | null = null
  let renderQueue = Promise.resolve()
  const streamTiming = {
    requestStartedAt: Date.now(),
    firstDeltaAt: null as number | null,
    completedAt: null as number | null,
  }

  const recordFirstDelta = () => {
    if (streamTiming.firstDeltaAt === null) {
      streamTiming.firstDeltaAt = Date.now()
    }
  }

  const logStreamPerformance = () => {
    const completedAt = streamTiming.completedAt ?? Date.now()
    const firstTokenMs =
      streamTiming.firstDeltaAt === null
        ? 'N/A'
        : Math.max(Math.round(streamTiming.firstDeltaAt - streamTiming.requestStartedAt), 0)
    const totalDurationMs = Math.max(Math.round(completedAt - streamTiming.requestStartedAt), 0)
    console.info(`AI stream performance: scene=${scene} firstTokenMs=${firstTokenMs} totalDurationMs=${totalDurationMs}`)
  }

  const enqueueAssistantText = (text: string) => {
    if (!text) return renderQueue
    const currentVersion = renderVersion
    renderQueue = renderQueue.then(() =>
      renderAssistantMessageStream(
        assistantMessage,
        text,
        () => renderCancelled || abortController.signal.aborted || currentVersion !== renderVersion,
      ),
    )
    return renderQueue
  }

  const enqueueAssistantReplacement = (text: string) => {
    renderVersion += 1
    assistantMessage.content = ''
    scheduleScroll()
    return enqueueAssistantText(text)
  }

  const finalizeAssistantMessage = (event?: { conversationId?: string; messageId?: string; scene?: AiChatScene }) => {
    if (scene === 'KNOWLEDGE_QA' && event?.scene === scene && event.conversationId) {
      conversationIds.KNOWLEDGE_QA = event.conversationId
    }
    assistantMessage.messageId = event?.messageId
    assistantMessage.streaming = false
    assistantMessage.completed = true
    if (scene === 'PORTFOLIO_DIAGNOSIS') {
      assistantMessage.diagnosis = assistantMessage.pendingDiagnosis || null
      assistantMessage.pendingDiagnosis = null
    }
    if (isAnalysisScene(scene)) {
      assistantMessage.analysis = assistantMessage.pendingAnalysis || null
      assistantMessage.pendingAnalysis = null
    }
    streamTiming.completedAt = Date.now()
    if (scene === 'PORTFOLIO_DIAGNOSIS' || isAnalysisScene(scene)) {
      revealLatestDiagnosisStart()
    } else {
      scheduleScroll()
    }
  }

  try {
    await streamChatWithAiAdvisor(
      {
        query: text,
        conversationId: scene === 'KNOWLEDGE_QA' ? conversationIds.KNOWLEDGE_QA || undefined : undefined,
        scene,
        fundCode: scene === 'FUND_DIAGNOSIS' ? requestFund?.fundCode : undefined,
      },
      (event) => {
        if (event.type === 'diagnosis' && scene === 'PORTFOLIO_DIAGNOSIS') {
          assistantMessage.pendingDiagnosis = event.diagnosis
          return
        }
        if (event.type === 'analysis' && event.scene === scene) {
          assistantMessage.pendingAnalysis = event.payload
          return
        }
        if (event.type === 'delta') {
          if (event.text) recordFirstDelta()
          receivedVisibleContent = receivedVisibleContent || Boolean(event.text)
          void enqueueAssistantText(event.text)
          return
        }
        if (event.type === 'replace') {
          if (event.text) recordFirstDelta()
          receivedVisibleContent = Boolean(event.text)
          void enqueueAssistantReplacement(event.text)
          return
        }
        if (event.type === 'completed') {
          streamCompletedEvent = event
        }
      },
      abortController.signal,
    )
    await renderQueue
    if (abortController.signal.aborted) {
      assistantMessage.stopped = true
      assistantMessage.content = assistantMessage.content
        ? `${assistantMessage.content}\n\n${STOPPED_MESSAGE}`
        : STOPPED_MESSAGE
      scheduleScroll()
      return
    }
    finalizeAssistantMessage(streamCompletedEvent || undefined)
  } catch {
    renderCancelled = true
    await renderQueue.catch(() => undefined)
    assistantMessage.pendingDiagnosis = null
    assistantMessage.pendingAnalysis = null
    if (abortController.signal.aborted) {
      assistantMessage.stopped = true
      assistantMessage.content = assistantMessage.content
        ? `${assistantMessage.content}\n\n${STOPPED_MESSAGE}`
        : STOPPED_MESSAGE
      scheduleScroll()
      return
    }
    if (receivedVisibleContent) {
      assistantMessage.interrupted = true
      assistantMessage.content = `${assistantMessage.content}\n\n${INTERRUPTED_MESSAGE}`
      scheduleScroll()
      return
    }
    const fallback = context.value
      ? generateRuleAdvisorReply(text, context.value, scene)
      : PAGE_DATA_LOADING_FALLBACK
    assistantMessage.source = LOCAL_FALLBACK_SOURCE
    assistantMessage.mock = true
    assistantMessage.scene = scene
    assistantMessage.diagnosis = null
    assistantMessage.pendingDiagnosis = null
    assistantMessage.analysis = null
    assistantMessage.pendingAnalysis = null
    assistantMessage.streaming = true
    await renderAssistantMessageStream(
      assistantMessage,
      `${STREAM_FALLBACK_PREFIX}${fallback}`,
      () => abortController.signal.aborted,
    )
    if (abortController.signal.aborted) {
      assistantMessage.stopped = true
      assistantMessage.content = assistantMessage.content
        ? `${assistantMessage.content}\n\n${STOPPED_MESSAGE}`
        : STOPPED_MESSAGE
      scheduleScroll()
      return
    }
    assistantMessage.completed = true
    if (context.value) {
      try {
        await http.post('/api/client/ai/local-turns',{scene, query:text, answer:assistantMessage.content})
      } catch {
        assistantMessage.source = LOCAL_FALLBACK_SOURCE + ' · 未保存记录'
      }
    }
    scheduleScroll()
  } finally {
    renderCancelled = true
    assistantMessage.streaming = false
    if (!assistantMessage.completed) {
      assistantMessage.pendingDiagnosis = null
      assistantMessage.pendingAnalysis = null
    }
    if (scene === 'FUND_DIAGNOSIS') {
      selectedFund.value = null
    }
    logStreamPerformance()
    chatLoading.value = false
    if (activeAbortController.value === abortController) {
      activeAbortController.value = null
    }
  }
}

async function loadData() {
  loading.value = true
  try {
    context.value = await getAiAdvisorContext()
  } finally {
    loading.value = false
  }
}

onMounted(loadData)
</script>

<style scoped>
.account-list{margin-top:14px;font-size:13px}
.account-list summary{cursor:pointer;color:#5036a3}
.account-list div{display:flex;justify-content:space-between;gap:8px;padding:9px 0;border-bottom:1px solid #ebedf3}
.ai-advisor-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.ai-page-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.ai-page-top h1 {
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 0;
  color: #111827;
  font-size: 28px;
}

.ai-page-top p {
  display: none;
}

.ai-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 340px;
  gap: 16px;
  align-items: start;
}

.ai-main,
.ai-side {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.flow-card {
  border: 1px solid #e6edf6;
  box-shadow: 0 16px 38px rgba(15, 23, 42, 0.05);
}

.flow-card__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  color: #211d32;
  font-weight: 800;
}

.flow-card__header a,
.more-link {
  color: #5931b5;
  font-size: 13px;
  font-weight: 800;
  text-decoration: none;
}

.capability-row,
.quick-question-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 24px;
}
.capability-row {
  margin-bottom: 20px;
  border-bottom: 1px solid var(--rule);
}
.capability-row button {
  padding: 0 0 12px;
  background: transparent;
  border: 0;
  color: var(--ink);
  font: inherit;
  font-size: 15px;
  cursor: pointer;
}
.capability-row button:hover, .capability-row button.active { color: var(--fp); }
.capability-row button.active { font-weight: 600; box-shadow: 0 2px var(--fp); }
.capability-row button.disabled { color: var(--muted); cursor: not-allowed; }
.capability-row button em { margin-left: 4px; font-style: normal; font-size: 12px; }
.ai-input {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 12px;
}
.quick-question-row { margin-top: 14px; }
.quick-question-row :deep(.el-button) {
  white-space: normal;
  text-align: left;
  height: auto;
  line-height: 1.6;
  margin: 0;
  padding: 0;
  font-size: 13px;
}

.chat-list {
  max-height: 430px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.chat-bubble {
  padding: 12px 0;
  color: var(--ink);
  overflow-wrap: anywhere;
}
.chat-bubble + .chat-bubble { border-top: 1px solid var(--rule); }
.chat-bubble.user strong { color: var(--fp); }

.chat-bubble strong,
.chat-bubble .chat-content {
  display: block;
  margin: 0;
}

.chat-bubble .chat-content {
  margin-top: 8px;
  line-height: 1.8;
  white-space: pre-wrap;
}

.stream-cursor {
  display: inline-block;
  margin-left: 2px;
  color: #5931b5;
  animation: blink 1s steps(2, start) infinite;
}

@keyframes blink {
  to {
    opacity: 0;
  }
}

.chat-meta {
  display: inline-flex;
  margin-top: 12px;
  padding: 3px 8px;
  background: #e0f2fe;
  color: #0369a1;
  font-size: 12px;
  font-weight: 700;
}

.chat-meta.mock {
  background: #fff7ed;
  color: #c2410c;
}

.diagnosis-missing {
  margin-top: 12px;
}

.advisor-tabs {
  display: flex;
  gap: 28px;
  margin-bottom: 20px;
  border-bottom: 1px solid #edf2f7;
}

.advisor-tabs button {
  position: relative;
  border: none;
  padding: 0 0 12px;
  background: transparent;
  color: #475569;
  font-weight: 800;
  cursor: pointer;
}

.advisor-tabs button.active {
  color: #5931b5;
}

.advisor-tabs button.active::after {
  position: absolute;
  left: 0;
  right: 0;
  bottom: -1px;
  height: 3px;
  background: #5931b5;
  content: "";
}

.market-brief {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 220px;
  gap: 16px;
  align-items: stretch;
}

.market-brief h3 {
  margin: 0;
  color: #211d32;
  font-size: 18px;
}

.market-brief p {
  color: #475569;
  line-height: 1.8;
}

.market-brief span {
  color: #94a3b8;
  font-size: 13px;
}

.sector-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 12px;
  background: var(--paper);
}

.sector-list div,
.profile-summary div,
.diagnosis-grid div {
  display: flex;
  justify-content: space-between;
  gap: 12px;
}

.sector-list span,
.profile-summary span,
.diagnosis-grid span {
  color: #64748b;
}

.sector-list strong {
  color: #ef4444;
}

.portfolio-recommend,
.suggestion-list {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.suggestion-item {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  padding: 12px 0;
  border-top: 1px solid var(--rule);
}

.suggestion-copy {
  min-width: 0;
}

.suggestion-list h3 {
  margin: 0;
  color: #211d32;
}

.suggestion-list p {
  margin: 8px 0 0;
  color: #64748b;
  line-height: 1.8;
}

.market-news {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.market-news div {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: baseline;
  gap: 4px;
  padding: 0 0 12px;
  border-bottom: 1px solid var(--rule);
}
.market-news div em { grid-column: 1 / -1; font-size: 13px; }

.market-news span,
.market-news strong,
.market-news em {
  display: block;
}

.market-news span,
.market-news em {
  color: #64748b;
  font-style: normal;
}

.market-news strong {
  color: var(--ink);
  font-size: 18px;
}

.more-link {
  display: inline-flex;
  margin-top: 16px;
}

.profile-summary,
.diagnosis-grid {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin-top: 16px;
}

.profile-summary div,
.diagnosis-grid div {
  padding-bottom: 12px;
  border-bottom: 1px solid #eef2f7;
}

.profile-summary strong,
.diagnosis-grid strong,
.diagnosis-score strong {
  color: #211d32;
}

.diagnosis-score strong {
  display: block;
  color: #10b981;
  font-size: 28px;
}

.diagnosis-score span {
  display: block;
  margin: 8px 0 16px;
  color: #64748b;
}

.faq-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.faq-list button {
  padding: 12px 0;
  border: none;
  border-bottom: 1px solid #eef2f7;
  background: transparent;
  color: #334155;
  text-align: left;
  cursor: pointer;
}

.faq-list button:disabled {
  color: #94a3b8;
  cursor: not-allowed;
}

.ai-disclaimer {
  color: #64748b;
  font-size: 13px;
  text-align: center;
}

.fund-selector {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.fund-option-list {
  max-height: 360px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.fund-option-list button {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 110px minmax(0, 160px);
  gap: 12px;
  align-items: center;
  width: 100%;
  padding: 12px 12px;
  border: 1px solid #e6edf6;
  background: #fff;
  color: #334155;
  text-align: left;
  cursor: pointer;
}

.fund-option-list button:hover {
  border-color: #93c5fd;
  background: var(--paper);
}

.fund-option-list strong,
.fund-option-list span,
.fund-option-list em {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.fund-option-list em {
  color: #64748b;
  font-style: normal;
}

@media (max-width: 1280px) {
  .ai-grid,
  .portfolio-recommend,
  .suggestion-list,
  .market-brief {
    grid-template-columns: 1fr;
  }

}

@media (max-width: 760px) {
  .ai-page-top {
    align-items: stretch;
    flex-direction: column;
  }

  .capability-row { gap: 12px; }
  .ai-grid, .market-brief { grid-template-columns: minmax(0, 1fr); }
  .advisor-tabs { gap: 16px; flex-wrap: wrap; }

  .fund-option-list button {
    grid-template-columns: 1fr;
  }
}
</style>
