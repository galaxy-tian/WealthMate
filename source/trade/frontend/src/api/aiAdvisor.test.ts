import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import type { AiAdvisorContext, AiStreamEvent } from '@/types/aiAdvisor'
import {
  buildAiSuggestions,
  chatWithAiAdvisor,
  generateRuleAdvisorReply,
  getAiAdvisorContext,
  streamChatWithAiAdvisor,
} from './aiAdvisor'

const httpMock = vi.hoisted(() => ({
  get: vi.fn(),
  post: vi.fn(),
}))

const apiMocks = vi.hoisted(() => ({
  getAccountPositions: vi.fn(),
  currentCustomerList: vi.fn(),
  getIncomeDetails: vi.fn(),
  getRecommendations: vi.fn(),
  getClientHomeSummary: vi.fn(),
  currentAccounts: vi.fn(),
}))

vi.mock('@/api/http', () => ({
  default: httpMock,
}))

vi.mock('@/api/account', () => ({
  getAccountPositions: apiMocks.getAccountPositions,
}))
vi.mock('@/api/clientC2', () => ({
  getClientHomeSummary: apiMocks.getClientHomeSummary,
}))

vi.mock('@/api/client', () => ({
  getIncomeDetails: apiMocks.getIncomeDetails,
}))

vi.mock('@/api/currentClient', () => ({
  currentAccounts: apiMocks.currentAccounts,
  currentCustomerList: apiMocks.currentCustomerList,
}))

vi.mock('@/api/recommendations', () => ({
  getRecommendations: apiMocks.getRecommendations,
}))

function successPage(records: unknown[]) {
  return { data: { records } }
}

function streamFrom(text: string) {
  return new ReadableStream<Uint8Array>({
    start(controller) {
      controller.enqueue(new TextEncoder().encode(text))
      controller.close()
    },
  })
}

describe('ai advisor business logic', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    localStorage.clear()
    sessionStorage.clear()
  })

  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('posts normal chat requests with long timeout for slow model answers', () => {
    const payload = { query: 'hello', scene: 'KNOWLEDGE_QA' } as const

    chatWithAiAdvisor(payload)

    expect(httpMock.post).toHaveBeenCalledWith('/api/client/ai/chat', payload, { timeout: 600000 })
  })

  it('aggregates context from mocked APIs and filters display-only test products', async () => {
    apiMocks.currentCustomerList.mockResolvedValue(successPage([
      { id: 1, customerNo: 'CUST20260001', customerName: '张明远', riskLevel: 'MEDIUM' },
    ]))
    apiMocks.currentAccounts.mockResolvedValue(successPage([
      { wealthAccountId: 88, status: 'ACTIVE', accountNo: 'WA20260001', customerNo: 'CUST20260001', totalAsset: 32000 },
    ]))
    apiMocks.getRecommendations.mockResolvedValue(successPage([
      { productId: 1, productCode: 'TEST_PRODUCT', productName: 'Playwright smoke test product' },
      { productId: 21, productCode: 'RA2026001', productName: '核心资产均衡组合' },
    ]))
    apiMocks.getAccountPositions.mockResolvedValue({ data: [{ shareAmount: 5, fundCode: 'F001', fundName: '稳健债券基金' }] })
    apiMocks.getClientHomeSummary.mockResolvedValue({data:{assetSummary:{totalAsset:32000}}})
    apiMocks.getIncomeDetails.mockResolvedValue(successPage([{ incomeAmount: 18.5 }]))

    const context = await getAiAdvisorContext()

    expect(context.customer?.customerNo).toBe('CUST20260001')
    expect(context.accounts).toHaveLength(1)
    expect(context.positions).toHaveLength(1)
    expect(context.recommendedPortfolios).toEqual([
      { productId: 21, productCode: 'RA2026001', productName: '核心资产均衡组合' },
    ])
    expect(apiMocks.getAccountPositions).toHaveBeenCalledWith(88)
  })

  it('uses the consolidated day and all active accounts instead of the first balance', async () => {
    apiMocks.currentCustomerList.mockResolvedValue(successPage([{ id: 1 }]))
    apiMocks.currentAccounts.mockResolvedValue(successPage([
      { wealthAccountId: 88, status: 'ACTIVE', totalAsset: 12 },
      { wealthAccountId: 99, status: 'OPEN', totalAsset: 28 },
      { wealthAccountId: 100, status: 'CLOSED', totalAsset: 900 },
    ]))
    apiMocks.getRecommendations.mockResolvedValue({data:{riskLevel:'LOW',records:[],listedCount:5}})
    apiMocks.getClientHomeSummary.mockResolvedValue({data:{assetSummary:{totalAsset:40,accountCount:2}}})
    apiMocks.getAccountPositions.mockResolvedValue({data:[{shareAmount:1,fundId:10}]})
    const result = await getAiAdvisorContext()
    expect(result.portfolio?.totalAsset).toBe(40)
    expect(result.positions).toHaveLength(2)
    expect(apiMocks.getAccountPositions).not.toHaveBeenCalledWith(100)
    expect(result.recommendedPortfolios).toEqual([])
    expect(result.listedCount).toBe(5)
  })

  it('returns a partial context when no account can be resolved', async () => {
    apiMocks.currentCustomerList.mockResolvedValue(successPage([]))
    apiMocks.currentAccounts.mockResolvedValue(successPage([]))
    apiMocks.getClientHomeSummary.mockResolvedValue({data:{assetSummary:{totalAsset:0}}})
    apiMocks.getRecommendations.mockRejectedValue(new Error('portfolio api unavailable'))

    const context = await getAiAdvisorContext()

    expect(context.customer).toEqual({ id: 0, status: 'UNBOUND' })
    expect(context.accounts).toEqual([])
    expect(context.positions).toEqual([])
    expect(context.recommendedPortfolios).toEqual([])
    expect(apiMocks.getAccountPositions).not.toHaveBeenCalled()
  })

  it('builds suggestions and rule fallback replies from account context', () => {
    const context: AiAdvisorContext = {
      customer: { id: 1, customerName: '张明远', riskLevel: 'MEDIUM' },
      accounts: [{ wealthAccountId: 88, totalAsset: 100000 }],
      positions: [{ fundCode: 'F001', fundName: '核心债券基金' }],
      assets: [{ totalAsset: 100000 }],
      incomeDetails: [{ incomeAmount: 128.5 }],
      recommendedPortfolios: [{ productId: 21, productName: '核心资产均衡组合' } as never],
    }

    const suggestions = buildAiSuggestions(context)
    expect(suggestions[0].actionPath).toBe('/client/assets')
    expect(suggestions[1].productId).toBe(21)

    expect(generateRuleAdvisorReply('请分析我的持仓', context)).toContain('当前检测到 1 个持仓')
    expect(generateRuleAdvisorReply('我的风险等级如何', context)).toContain('您的当前风险画像为 中风险')
    expect(generateRuleAdvisorReply('帮我分析组合', context, 'PORTFOLIO_DIAGNOSIS')).toContain('真实 AI 组合诊断暂时不可用')
  })

  it('builds fallback suggestions when no account or portfolio is available', () => {
    const context: AiAdvisorContext = {
      customer: null,
      accounts: [],
      positions: [],
      assets: [],
      incomeDetails: [],
      recommendedPortfolios: [],
    }

    const suggestions = buildAiSuggestions(context)

    expect(suggestions[0].actionPath).toBe('/portfolios')
    expect(suggestions[1].actionPath).toBe('/portfolios')
    expect(generateRuleAdvisorReply('plain question', context)).toBeTruthy()
  })

  it('parses SSE stream events and sends bearer token when present', async () => {
    localStorage.setItem('ra_token', 'other-tab')
    sessionStorage.setItem('ra_token', 'token-123')
    const fetchMock = vi.fn().mockResolvedValue({
      ok: true,
      body: streamFrom(
        'event: started\n' +
          'data: {"scene":"KNOWLEDGE_QA"}\n\n' +
          'event: delta\n' +
          'data: {"text":"第一段"}\n\n' +
          'event: completed\n' +
          'data: {"conversationId":"c1","messageId":"m1","scene":"KNOWLEDGE_QA"}\n\n',
      ),
    })
    vi.stubGlobal('fetch', fetchMock)
    const events: AiStreamEvent[] = []

    await streamChatWithAiAdvisor({ query: '你好', scene: 'KNOWLEDGE_QA' }, (event) => events.push(event))

    expect(fetchMock).toHaveBeenCalledWith('/api/client/ai/chat/stream', expect.objectContaining({
      method: 'POST',
      headers: expect.objectContaining({ Authorization: 'Bearer token-123' }),
    }))
    expect(events).toEqual([
      { type: 'started', scene: 'KNOWLEDGE_QA' },
      { type: 'delta', text: '第一段' },
      { type: 'completed', conversationId: 'c1', messageId: 'm1', scene: 'KNOWLEDGE_QA' },
    ])
  })

  it('parses diagnosis, analysis, replace and trailing SSE chunks', async () => {
    const fetchMock = vi.fn().mockResolvedValue({
      ok: true,
      body: streamFrom(
        ': keep-alive\r\n' +
          'event: diagnosis\r\n' +
          'data: {"riskSummary":{"level":"MEDIUM"}}\r\n\r\n' +
          'event: analysis\r\n' +
          'data: {"scene":"MARKET_ANALYSIS","payload":{"summary":"ok"}}\r\n\r\n' +
          'event: replace\r\n' +
          'data: {"text":"final answer"}',
      ),
    })
    vi.stubGlobal('fetch', fetchMock)
    const events: AiStreamEvent[] = []

    await streamChatWithAiAdvisor({ query: 'diagnose' }, (event) => events.push(event))

    expect(events).toEqual([
      { type: 'diagnosis', diagnosis: { riskSummary: { level: 'MEDIUM' } } },
      { type: 'analysis', scene: 'MARKET_ANALYSIS', payload: { summary: 'ok' } },
      { type: 'replace', text: 'final answer' },
    ])
  })

  it('dispatches SSE error events before throwing model fallback errors', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
      ok: true,
      body: streamFrom('event: error\n' + 'data: {"message":"model timeout"}\n\n'),
    }))
    const events: AiStreamEvent[] = []

    await expect(streamChatWithAiAdvisor({ query: 'timeout' }, (event) => events.push(event))).rejects.toThrow('model timeout')
    expect(events).toEqual([{ type: 'error', message: 'model timeout' }])
  })

  it('throws when the stream response is not readable', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue({ ok: false, body: null }))

    await expect(streamChatWithAiAdvisor({ query: '失败' }, () => undefined)).rejects.toThrow('AI stream request failed')
  })
})
