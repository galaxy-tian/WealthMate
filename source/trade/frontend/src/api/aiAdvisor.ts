import { currentCustomerList, currentAccounts } from '@/api/currentClient'
import http from '@/api/http'
import { getAccountPositions } from '@/api/account'
import { getClientHomeSummary } from '@/api/clientC2'
import { getRecommendations } from '@/api/recommendations'
import { cleanText, filterDisplayRecords, formatMoney, riskText, toNumber } from '@/utils/format'
import { resolveCustomer } from '@/utils/clientFlow'
import type { ApiResponse } from '@/types/common'
import type {
  AiAdvisorContext,
  AiAnalysisPayload,
  AiChatRequest,
  AiChatResponse,
  AiChatScene,
  AiStreamEvent,
  AiSuggestion,
  PortfolioDiagnosisResponse,
} from '@/types/aiAdvisor'

export interface AiSceneOption {
  label: string
  scene: AiChatScene
  enabled: boolean
  placeholder: string
  source: string
}

export const aiQuickQuestions = [
  '什么是最大回撤？',
  '什么是基金净值？',
  '为什么需要资产配置？',
  '风险等级如何划分？',
]

export const portfolioDiagnosisQuickQuestions = [
  '帮我分析当前持仓',
  '我的组合风险是否过高？',
  '当前资产配置是否均衡？',
  '我的持仓集中度如何？',
  '当前组合与我的风险等级是否匹配？',
]

export const aiQuickQuestionsByScene: Record<AiChatScene, string[]> = {
  KNOWLEDGE_QA: aiQuickQuestions,
  MARKET_ANALYSIS: ['请基于系统内最新有效数据进行市场解读。'],
  PORTFOLIO_DIAGNOSIS: portfolioDiagnosisQuickQuestions,
  FUND_DIAGNOSIS: ['请选择基金后进行诊断。'],
  FUND_SCREENING: ['请选择基金后进行诊断。'],
  STRATEGY_ADVICE: ['请基于我的有效风险等级和当前资产配置给出策略方向。'],
  RISK_ASSESSMENT: ['请评估我的风险承受能力及当前组合风险。'],
}

export const aiSceneOptions: AiSceneOption[] = [
  {
    label: '市场解读',
    scene: 'MARKET_ANALYSIS',
    enabled: true,
    placeholder: '请基于系统内最新有效数据进行市场解读。',
    source: '本地大模型 model-gateway 与市场样本分析',
  },
  {
    label: '组合诊断',
    scene: 'PORTFOLIO_DIAGNOSIS',
    enabled: true,
    placeholder: '请输入您希望了解的组合风险、资产配置或持仓问题',
    source: '本地大模型 model-gateway 与组合诊断',
  },
  {
    label: '基金诊断',
    scene: 'FUND_DIAGNOSIS',
    enabled: true,
    placeholder: '请选择基金后进行诊断。',
    source: '本地大模型 model-gateway 与基金诊断',
  },
  {
    label: '投资问答',
    scene: 'KNOWLEDGE_QA',
    enabled: true,
    placeholder: '请输入基金、风险、资产配置或系统使用问题',
    source: '本地大模型 model-gateway 与知识库',
  },
  {
    label: '策略建议',
    scene: 'STRATEGY_ADVICE',
    enabled: true,
    placeholder: '请基于我的有效风险等级和当前资产配置给出策略方向。',
    source: '本地大模型 model-gateway 与策略规则',
  },
  {
    label: '风险评估',
    scene: 'RISK_ASSESSMENT',
    enabled: true,
    placeholder: '请评估我的风险承受能力及当前组合风险。',
    source: '本地大模型 model-gateway 与风险评估',
  },
]

export function chatWithAiAdvisor(data: AiChatRequest) {
  return http.post<unknown, ApiResponse<AiChatResponse>>('/api/client/ai/chat', data, { timeout: 600000 })
}

export const chatWithAi = chatWithAiAdvisor

export async function streamChatWithAiAdvisor(
  data: AiChatRequest,
  onEvent: (event: AiStreamEvent) => void,
  signal?: AbortSignal,
) {
  const token = sessionStorage.getItem('ra_token') || ''
  const response = await fetch('/api/client/ai/chat/stream', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'text/event-stream',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: JSON.stringify(data),
    signal,
  })
  if (!response.ok || !response.body) {
    throw new Error('AI stream request failed')
  }

  const reader = response.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''
  while (true) {
    const { value, done } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    buffer = buffer.replace(/\r\n/g, '\n').replace(/\r/g, '\n')
    let boundary = buffer.indexOf('\n\n')
    while (boundary >= 0) {
      const rawEvent = buffer.slice(0, boundary)
      buffer = buffer.slice(boundary + 2)
      dispatchSseEvent(rawEvent, onEvent)
      boundary = buffer.indexOf('\n\n')
    }
  }
  buffer += decoder.decode()
  buffer = buffer.replace(/\r\n/g, '\n').replace(/\r/g, '\n')
  if (buffer.trim()) {
    dispatchSseEvent(buffer, onEvent)
  }
}

function dispatchSseEvent(rawEvent: string, onEvent: (event: AiStreamEvent) => void) {
  let eventName = 'message'
  const dataLines: string[] = []
  for (const line of rawEvent.split('\n')) {
    if (!line || line.startsWith(':')) continue
    if (line.startsWith('event:')) {
      eventName = line.slice('event:'.length).trim()
      continue
    }
    if (line.startsWith('data:')) {
      const value = line.slice('data:'.length)
      dataLines.push(value.startsWith(' ') ? value.slice(1) : value)
    }
  }
  if (!dataLines.length) return
  const payload = JSON.parse(dataLines.join('\n')) as Record<string, unknown>
  switch (eventName) {
    case 'started':
      onEvent({ type: 'started', scene: payload.scene as AiChatScene | undefined })
      break
    case 'diagnosis':
      onEvent({ type: 'diagnosis', diagnosis: payload as unknown as PortfolioDiagnosisResponse })
      break
    case 'analysis':
      onEvent({
        type: 'analysis',
        scene: payload.scene as AiChatScene | undefined,
        payload: (payload.payload || payload) as AiAnalysisPayload,
      })
      break
    case 'delta':
      onEvent({ type: 'delta', text: String(payload.text || '') })
      break
    case 'replace':
      onEvent({ type: 'replace', text: String(payload.text || '') })
      break
    case 'completed':
      onEvent({
        type: 'completed',
        conversationId: payload.conversationId as string | undefined,
        messageId: payload.messageId as string | undefined,
        scene: payload.scene as AiChatScene | undefined,
      })
      break
    case 'error': {
      const message = String(payload.message || 'AI stream request failed')
      onEvent({ type: 'error', message })
      throw new Error(message)
    }
    default:
      break
  }
}

export async function getAiAdvisorContext(): Promise<AiAdvisorContext> {
  const [customerRes, accountRes, recommendations, home] = await Promise.all([
    currentCustomerList(), currentAccounts(), getRecommendations().catch(() => null), getClientHomeSummary(),
  ])
  const customer = resolveCustomer(customerRes.data?.records || [])
  if (customer.id && recommendations) customer.riskLevel = recommendations.data.riskLevel || undefined
  const accounts = (accountRes.data?.records || []).filter(row => ['ACTIVE','OPEN'].includes(row.status || ''))
  const portfolio = home.data.assetSummary
  const holdings = await Promise.allSettled(accounts.map(row => getAccountPositions(row.wealthAccountId)))
  const positions = holdings.flatMap(row => row.status === 'fulfilled' ? row.value.data || [] : [])
    .filter(row => toNumber(row.shareAmount) > 0)
  return {
    customer, accounts, portfolio, positions, assets: [], incomeDetails: [],
    incompletePositions: holdings.some(row => row.status === 'rejected') || (portfolio.accountCount != null && portfolio.accountCount !== accounts.length),
    listedCount: recommendations?.data.listedCount,
    recommendedPortfolios: filterDisplayRecords(recommendations?.data.records || [], ['productCode','productName','description']),
  }
}

export function buildAiSuggestions(context: AiAdvisorContext): AiSuggestion[] {
  const riskLevel = context.customer?.riskLevel
  const firstPortfolio = context.recommendedPortfolios[0]
  return [
    {
      title: '配置节奏建议',
      content: context.accounts.length ? '已检测到财富账户，可结合风险等级分批配置，避免一次性集中买入。' : '当前未检测到财富账户，建议先完成开户再进行配置。',
      actionText: context.accounts.length ? '查看资产' : '选择组合',
      actionPath: context.accounts.length ? '/client/assets' : '/portfolios',
    },
    {
      title: '风险匹配建议',
      content: `当前风险等级为 ${riskText(riskLevel)}，建议优先查看不高于自身风险承受能力的组合。`,
      productId: firstPortfolio?.productId,
      productName: cleanText(firstPortfolio?.productName),
      actionText: firstPortfolio ? '查看组合' : '查看组合列表',
      actionPath: firstPortfolio ? `/portfolios/${firstPortfolio.productId}` : '/portfolios',
    },
  ]
}

export function generateRuleAdvisorReply(question: string, context: AiAdvisorContext, scene: AiChatScene = 'KNOWLEDGE_QA') {
  const normalized = question.trim()
  const totalAsset = toNumber(context.portfolio?.totalAsset)
  const income = context.portfolio?.accumulatedIncome
  const riskLevel = riskText(context.customer?.riskLevel)
  const holdingNames = context.positions.slice(0, 3).map((item) => cleanText(item.fundName) || item.fundCode).filter(Boolean)
  const prefix = '投顾助手：'

  if (scene === 'PORTFOLIO_DIAGNOSIS') {
    return `${prefix}当前真实 AI 组合诊断暂时不可用。基于页面已加载的账户概览，可看到 ${context.positions.length} 个持仓、资产总额约 ${formatMoney(totalAsset)} 元。此为本地规则降级说明，不包含结构化组合诊断卡片，也不构成投资建议。`
  }

  if (normalized.includes('持仓') || normalized.includes('分析')) {
    return `${prefix}当前检测到 ${context.positions.length} 个持仓，资产总额约 ${formatMoney(totalAsset)} 元，累计收益约 ${formatMoney(income)} 元。${holdingNames.length ? `重点持仓包括 ${holdingNames.join('、')}。` : '暂无持仓时建议先完成开户和适当性检查。'}以上为基于账户和持仓数据的规则分析，不构成投资建议。`
  }
  if (normalized.includes('推荐') || normalized.includes('组合')) {
    const names = context.recommendedPortfolios.slice(0, 3).map((item) => cleanText(item.productName)).filter(Boolean)
    return `${prefix}结合您的风险等级 ${riskLevel}，可优先查看 ${names.length ? names.join('、') : '投顾组合列表中的低于或匹配风险等级产品'}。推荐逻辑基于风险等级和产品列表规则筛选，并非真实大模型结论。`
  }
  if (normalized.includes('风险')) {
    return `${prefix}您的当前风险画像为 ${riskLevel}。如果拟购买产品风险等级高于该等级，系统应先在适当性检查页进行拦截或提示，请不要追求保证收益。`
  }
  if (normalized.includes('优化') || normalized.includes('配置')) {
    return `${prefix}可以从三步优化：先确认风险测评有效，再查看持仓是否过度集中，最后用组合产品分散配置。当前建议仅基于规则和现有接口数据生成。`
  }
  return `${prefix}我会基于您的风险等级、账户资产、持仓和组合产品数据给出规则化回答。相关内容仅供参考，不构成投资建议。`
}
