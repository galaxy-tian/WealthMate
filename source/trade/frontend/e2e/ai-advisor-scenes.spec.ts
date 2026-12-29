import { createServer, type Server } from 'node:http'
import { readFileSync } from 'node:fs'
import type { AddressInfo } from 'node:net'
import { resolve } from 'node:path'
import { expect, test, type Page, type Route } from '@playwright/test'

type ChatRequestBody = {
  query: string
  conversationId?: string
  scene?: string
  fundCode?: string
}

type StreamEvent = {
  event: string
  data: Record<string, unknown>
}

const diagnosis = {
  dataTime: '2026-06-16T09:30:00+08:00',
  accountSummary: {
    totalAsset: 163192,
    availableCash: null,
    positionMarketValue: 150000,
    holdingCount: 2,
    totalFloatingProfitLoss: -1200,
    totalReturnRate: null,
  },
  assetAllocation: [
    { category: 'EQUITY', marketValue: 90000, weight: 60 },
    { category: 'BOND', marketValue: 60000, weight: 40 },
  ],
  holdings: [
    {
      productName: '稳健配置精选组合',
      productType: 'FUND',
      productRiskLevel: 'R3',
      marketValue: 90000,
      weight: 60,
      floatingProfitLoss: -600,
      returnRate: -0.66,
    },
  ],
  concentration: {
    maxSingleHoldingWeight: 60,
    topThreeHoldingWeight: 100,
  },
  riskSummary: {
    customerRiskLevel: 'C3',
    portfolioRiskLevel: 'R3',
    matched: null,
    reason: '客户风险与组合风险数据暂不完整',
  },
  warnings: [{ code: 'TOP_THREE_CONCENTRATION', level: 'HIGH', message: '前三大持仓集中度偏高' }],
  dataQualityWarnings: ['部分持仓缺少最新估值'],
}

test.beforeEach(async ({ page }) => {
  await mockAiAdvisorPage(page)
})

test('streams knowledge and portfolio scenes with separate conversation ids', async ({ page }) => {
  const chatRequests: ChatRequestBody[] = []
  await mockChat(page, chatRequests, (body) => {
    const isPortfolio = body.scene === 'PORTFOLIO_DIAGNOSIS'
    return [
      { event: 'started', data: { scene: body.scene } },
      ...(isPortfolio ? [{ event: 'diagnosis', data: diagnosis }] : []),
      { event: 'delta', data: { text: isPortfolio ? 'portfolio streamed answer' : 'knowledge streamed answer' } },
      {
        event: 'completed',
        data: {
          conversationId: isPortfolio ? 'conv-portfolio' : 'conv-knowledge',
          messageId: `${body.scene || 'default'}-message`,
          scene: body.scene,
        },
      },
    ]
  })

  await openAiAdvisor(page)
  await ask(page, 'what is max drawdown?')
  expect(chatRequests[0]).toMatchObject({ query: 'what is max drawdown?', scene: 'KNOWLEDGE_QA' })
  expect(chatRequests[0].conversationId).toBeUndefined()
  await expect(page.getByText('knowledge streamed answer')).toBeVisible()
  await expect(page.locator('.diagnosis-panel')).toHaveCount(0)

  await page.locator('.capability-row button').nth(1).click()
  await ask(page, 'diagnose my portfolio')
  expect(chatRequests[1]).toMatchObject({ query: 'diagnose my portfolio', scene: 'PORTFOLIO_DIAGNOSIS' })
  expect(chatRequests[1].conversationId).toBeUndefined()
  await expect(page.getByText('portfolio streamed answer')).toBeVisible()
  await expect(page.locator('.diagnosis-panel')).toHaveCount(1)

  await page.locator('.capability-row button').nth(3).click()
  await ask(page, 'continue knowledge')
  expect(chatRequests[2]).toMatchObject({
    query: 'continue knowledge',
    scene: 'KNOWLEDGE_QA',
    conversationId: 'conv-knowledge',
  })
})

test('defers portfolio diagnosis panel until completion and renders it below the final answer', async ({ page }) => {
  let releaseCompletion: () => void = () => {}
  const waitForCompletion = new Promise<void>((resolveRelease) => {
    releaseCompletion = resolveRelease
  })
  const server = await routeToStreamingServer(page, async (_req, res) => {
    res.writeHead(200, streamHeaders())
    res.write(sse('started', { scene: 'PORTFOLIO_DIAGNOSIS' }))
    res.write(sse('diagnosis', diagnosis))
    res.write(sse('delta', { text: 'portfolio answer before completion' }))
    await waitForCompletion
    res.write(sse('completed', { conversationId: 'conv-deferred', messageId: 'msg-deferred', scene: 'PORTFOLIO_DIAGNOSIS' }))
    res.end()
  })

  try {
    await openAiAdvisor(page)
    await page.locator('.capability-row button').nth(1).click()
    await ask(page, 'diagnosis should wait')

    const assistant = page.locator('.chat-bubble.assistant').last()
    await expect(assistant.getByText('portfolio answer before completion')).toBeVisible()
    await expect(assistant.locator('.diagnosis-panel')).toHaveCount(0)
    await expect(assistant.locator('.diagnosis-missing')).toHaveCount(0)

    releaseCompletion()
    await expect(assistant.locator('.diagnosis-panel')).toBeVisible()

    const contentBox = await assistant.locator('.chat-content').boundingBox()
    const sourceBox = await assistant.locator('.chat-meta').boundingBox()
    const panelBox = await assistant.locator('.diagnosis-panel').boundingBox()
    expect(contentBox).not.toBeNull()
    expect(sourceBox).not.toBeNull()
    expect(panelBox).not.toBeNull()
    expect(contentBox!.y + contentBox!.height).toBeLessThanOrEqual(sourceBox!.y + 1)
    expect(sourceBox!.y + sourceBox!.height).toBeLessThanOrEqual(panelBox!.y + 1)
  } finally {
    releaseCompletion()
    await closeServer(server)
  }
})

test('creates an empty assistant message immediately and blocks duplicate submit while streaming', async ({ page }) => {
  const chatRequests: ChatRequestBody[] = []
  let releaseResponse: () => void = () => {}
  const waitForRelease = new Promise<void>((resolveRelease) => {
    releaseResponse = resolveRelease
  })
  await page.route('**/api/client/ai/chat/stream', async (route) => {
    chatRequests.push(route.request().postDataJSON() as ChatRequestBody)
    await waitForRelease
    await fulfillStream(route, [
      { event: 'started', data: { scene: 'KNOWLEDGE_QA' } },
      { event: 'delta', data: { text: 'delayed answer' } },
      { event: 'completed', data: { conversationId: 'conv-delayed', messageId: 'msg-delayed', scene: 'KNOWLEDGE_QA' } },
    ])
  })

  await openAiAdvisor(page)
  const input = page.locator('.ai-input input')
  await input.fill('what is NAV?')
  await input.press('Enter')

  await expect(input).toBeDisabled()
  await expect(page.getByRole('button', { name: '停止生成' })).toBeVisible()
  await expect(page.locator('.chat-bubble.assistant')).toHaveCount(2)
  await expect(page.locator('.chat-bubble.assistant').last().locator('.stream-cursor')).toBeVisible()
  await page.keyboard.press('Enter')
  await expect.poll(() => chatRequests.length).toBe(1)

  releaseResponse()
  await expect(page.getByText('delayed answer')).toBeVisible()
})

test('delta appends text and replace overwrites the current assistant answer', async ({ page }) => {
  const chatRequests: ChatRequestBody[] = []
  await mockChat(page, chatRequests, () => [
    { event: 'started', data: { scene: 'KNOWLEDGE_QA' } },
    { event: 'delta', data: { text: 'draft ' } },
    { event: 'delta', data: { text: 'text' } },
    { event: 'replace', data: { text: 'final answer' } },
    { event: 'completed', data: { conversationId: 'conv-replace', messageId: 'msg-replace', scene: 'KNOWLEDGE_QA' } },
  ])

  await openAiAdvisor(page)
  await ask(page, 'replace please')

  await expect(page.getByText('final answer')).toBeVisible()
  await expect(page.locator('.chat-bubble.assistant').last()).not.toContainText('draft text')
})

test('stop generation aborts the browser request without local fallback or pending diagnosis', async ({ page }) => {
  let closed = false
  const server = await routeToStreamingServer(page, (req, res) => {
    res.writeHead(200, streamHeaders())
    res.write(sse('started', { scene: 'PORTFOLIO_DIAGNOSIS' }))
    res.write(sse('diagnosis', diagnosis))
    res.write(sse('delta', { text: 'partial answer' }))
    req.on('close', () => {
      closed = true
      res.end()
    })
  })

  try {
    await openAiAdvisor(page)
    await page.locator('.capability-row button').nth(1).click()
    await ask(page, 'please stop')
    await expect(page.getByText('partial answer')).toBeVisible()
    await page.getByRole('button', { name: '停止生成' }).click()

    await expect.poll(() => closed).toBe(true)
    await expect(page.getByText(/回答已停止生成/)).toBeVisible()
    await expect(page.getByText(/本地规则降级/)).toHaveCount(0)
    const assistant = page.locator('.chat-bubble.assistant').last()
    await expect(assistant.locator('.diagnosis-panel')).toHaveCount(0)
    await expect(assistant.locator('.diagnosis-missing')).toHaveCount(0)
  } finally {
    await closeServer(server)
  }
})

test('failure before visible content uses local fallback without fake diagnosis', async ({ page }) => {
  const chatRequests: ChatRequestBody[] = []
  await page.route('**/api/client/ai/chat/stream', async (route) => {
    chatRequests.push(route.request().postDataJSON() as ChatRequestBody)
    await route.fulfill({ status: 503, body: 'service unavailable' })
  })

  await openAiAdvisor(page)
  await page.locator('.capability-row button').nth(1).click()
  await ask(page, 'portfolio failure')

  expect(chatRequests).toHaveLength(1)
  expect(chatRequests[0].scene).toBe('PORTFOLIO_DIAGNOSIS')
  await expect(page.locator('.chat-meta.mock')).toBeVisible()
  await expect(page.locator('.chat-meta.mock')).toHaveText('本地规则降级')
  await expect(page.locator('.diagnosis-panel')).toHaveCount(0)
  await expect(page.locator('.diagnosis-missing')).toHaveCount(0)
})

test('failure after partial content keeps the partial answer and drops pending diagnosis', async ({ page }) => {
  const server = await routeToStreamingServer(page, (_req, res) => {
    res.writeHead(200, streamHeaders())
    res.write(sse('started', { scene: 'PORTFOLIO_DIAGNOSIS' }))
    res.write(sse('diagnosis', diagnosis))
    res.write(sse('delta', { text: 'partial AI content' }))
    setTimeout(() => res.destroy(new Error('network interrupted')), 30)
  })

  try {
    await openAiAdvisor(page)
    await page.locator('.capability-row button').nth(1).click()
    await ask(page, 'interrupt after partial')

    await expect(page.getByText(/partial AI content/)).toBeVisible()
    await expect(page.getByText(/回答生成中断/)).toBeVisible()
    await expect(page.getByText(/本地规则降级/)).toHaveCount(0)
    const assistant = page.locator('.chat-bubble.assistant').last()
    await expect(assistant.locator('.diagnosis-panel')).toHaveCount(0)
    await expect(assistant.locator('.diagnosis-missing')).toHaveCount(0)
  } finally {
    await closeServer(server)
  }
})

test('empty and per-message pending diagnosis state is isolated across portfolio messages', async ({ page }) => {
  const chatRequests: ChatRequestBody[] = []
  await mockChat(page, chatRequests, (body) => {
    const hasDiagnosis = body.query.includes('first')
    return [
      { event: 'started', data: { scene: 'PORTFOLIO_DIAGNOSIS' } },
      ...(hasDiagnosis ? [{ event: 'diagnosis', data: diagnosis }] : []),
      { event: 'delta', data: { text: hasDiagnosis ? 'first portfolio answer' : 'second portfolio answer' } },
      {
        event: 'completed',
        data: {
          conversationId: hasDiagnosis ? 'conv-first-portfolio' : 'conv-second-portfolio',
          messageId: hasDiagnosis ? 'msg-first-portfolio' : 'msg-second-portfolio',
          scene: 'PORTFOLIO_DIAGNOSIS',
        },
      },
    ]
  })

  await openAiAdvisor(page)
  await page.locator('.capability-row button').nth(1).click()

  await ask(page, 'first portfolio diagnosis')
  let assistant = page.locator('.chat-bubble.assistant').last()
  await expect(assistant.getByText('first portfolio answer')).toBeVisible()
  await expect(assistant.locator('.diagnosis-panel')).toBeVisible()
  expect(chatRequests[0]).toMatchObject({ query: 'first portfolio diagnosis', scene: 'PORTFOLIO_DIAGNOSIS' })
  expect(chatRequests[0].conversationId).toBeUndefined()

  await ask(page, 'second portfolio no diagnosis')
  assistant = page.locator('.chat-bubble.assistant').last()
  await expect(assistant.getByText('second portfolio answer')).toBeVisible()
  await expect(assistant.locator('.diagnosis-panel')).toHaveCount(0)
  await expect(assistant.locator('.diagnosis-missing')).toBeVisible()
  expect(chatRequests[1]).toMatchObject({
    query: 'second portfolio no diagnosis',
    scene: 'PORTFOLIO_DIAGNOSIS',
  })
  expect(chatRequests[1].conversationId).toBeUndefined()
})

test('logs stream performance timings without query, holdings, or sensitive data', async ({ page }) => {
  const infoLogs: string[] = []
  page.on('console', (message) => {
    if (message.type() === 'info') {
      infoLogs.push(message.text())
    }
  })
  await page.addInitScript(() => {
    let now = 0
    Date.now = () => now
    ;(window as unknown as { __setAiNow: (value: number) => void }).__setAiNow = (value: number) => {
      now = value
    }
  })

  let releaseDelta: () => void = () => {}
  let releaseCompletion: () => void = () => {}
  const waitForDelta = new Promise<void>((resolveRelease) => {
    releaseDelta = resolveRelease
  })
  const waitForCompletion = new Promise<void>((resolveRelease) => {
    releaseCompletion = resolveRelease
  })
  const server = await routeToStreamingServer(page, async (_req, res) => {
    res.writeHead(200, streamHeaders())
    res.write(sse('started', { scene: 'PORTFOLIO_DIAGNOSIS' }))
    await waitForDelta
    res.write(sse('delta', { text: 'timed answer' }))
    await waitForCompletion
    res.write(sse('completed', { conversationId: 'conv-timed', messageId: 'msg-timed', scene: 'PORTFOLIO_DIAGNOSIS' }))
    res.end()
  })

  try {
    await openAiAdvisor(page)
    await page.locator('.capability-row button').nth(1).click()
    await setAiNow(page, 1000)
    await ask(page, 'sensitive query with 稳健配置精选组合 and test-token')

    await setAiNow(page, 1250)
    releaseDelta()
    await expect(page.getByText('timed answer')).toBeVisible()

    await setAiNow(page, 1800)
    releaseCompletion()
    await expect.poll(() => infoLogs.find((item) => item.startsWith('AI stream performance:'))).toBeTruthy()

    const log = infoLogs.find((item) => item.startsWith('AI stream performance:')) || ''
    expect(log).toContain('scene=PORTFOLIO_DIAGNOSIS')
    expect(log).toContain('firstTokenMs=250')
    expect(log).toContain('totalDurationMs=800')
    expect(log).not.toContain('sensitive query')
    expect(log).not.toContain('稳健配置精选组合')
    expect(log).not.toContain('test-token')
    expect(log).not.toContain('163192')
  } finally {
    releaseDelta()
    releaseCompletion()
    await closeServer(server)
  }
})

test('SSE parser handles split chunks, CRLF, comments, multiline data and Chinese text', async ({ page }) => {
  const server = await routeToStreamingServer(page, (_req, res) => {
    res.writeHead(200, streamHeaders())
    const chunks = [
      ': ping\r\n\r\n',
      'event: started\r\n',
      'data: {"scene":"KNOWLEDGE_QA"}\r\n\r\n',
      'event: delta\r\n',
      'data: {"text":"中文',
      '增量"}\r\n\r\n',
      'event: completed\r\n',
      'data: {"conversationId":"conv-split",',
      '"messageId":"msg-split","scene":"KNOWLEDGE_QA"}\r\n\r\n',
    ]
    chunks.forEach((chunk, index) => setTimeout(() => res.write(chunk), index * 10))
    setTimeout(() => res.end(), chunks.length * 10 + 20)
  })

  try {
    await openAiAdvisor(page)
    await ask(page, 'split chunks')

    await expect(page.getByText('中文增量')).toBeVisible()
  } finally {
    await closeServer(server)
  }
})

test('remaining AI scenes are open and send structured scene requests', async ({ page }) => {
  const chatRequests: ChatRequestBody[] = []
  await mockChat(page, chatRequests, (body) => {
    const analysis = {
      event: 'analysis',
      scene: body.scene,
      payload: {
        status: body.scene === 'STRATEGY_ADVICE' ? 'OK' : 'VALID',
        dataTime: '2026-06-16T09:30:00+08:00',
        summary: `${body.scene} structured summary`,
        fundCode: body.fundCode,
        fundName: body.fundCode ? '稳健收益债券基金' : undefined,
        fundSampleCount: 10,
        fundCategoryCount: 3,
        officialRiskLevel: 'C3',
        assessmentStatus: 'VALID',
        currentAllocation: [{ assetClass: '权益类', weight: 30 }],
        targetRanges: [{ assetClass: '权益类', lower: 20, upper: 35 }],
        dimensions: [{ name: '组合风险', level: '可控', description: '组合风险可控' }],
      },
    }
    return [
      { event: 'started', data: { scene: body.scene } },
      { event: 'analysis', data: analysis },
      { event: 'delta', data: { text: `${body.scene} streamed answer` } },
      {
        event: 'completed',
        data: {
          conversationId: `conv-${body.scene}`,
          messageId: `msg-${body.scene}`,
          scene: body.scene,
        },
      },
    ]
  })

  await openAiAdvisor(page)
  const sceneButtons = page.locator('.capability-row button')

  await sceneButtons.nth(0).click()
  await expect(page.getByText('MARKET_ANALYSIS streamed answer')).toBeVisible()
  expect(chatRequests[0]).toMatchObject({ scene: 'MARKET_ANALYSIS' })
  expect(chatRequests[0].conversationId).toBeUndefined()

  await sceneButtons.nth(4).click()
  await expect(page.getByText('STRATEGY_ADVICE streamed answer')).toBeVisible()
  expect(chatRequests[1]).toMatchObject({ scene: 'STRATEGY_ADVICE' })
  expect(chatRequests[1].conversationId).toBeUndefined()

  await sceneButtons.nth(5).click()
  await expect(page.getByText('RISK_ASSESSMENT streamed answer')).toBeVisible()
  expect(chatRequests[2]).toMatchObject({ scene: 'RISK_ASSESSMENT' })
  expect(chatRequests[2].conversationId).toBeUndefined()

  await sceneButtons.nth(2).click()
  await expect(page.getByRole('dialog', { name: '选择基金' })).toBeVisible()
  expect(chatRequests).toHaveLength(3)
  await page.getByRole('button', { name: /稳健收益债券基金/ }).click()
  await expect(page.getByText('FUND_DIAGNOSIS streamed answer')).toBeVisible()
  expect(chatRequests[3]).toMatchObject({
    scene: 'FUND_DIAGNOSIS',
    fundCode: 'F000001',
  })
  expect(chatRequests[3].conversationId).toBeUndefined()
})

test('frontend AI advisor source does not include Dify API keys or bearer tokens', () => {
  const files = [
    'src/api/aiAdvisor.ts',
    'src/types/aiAdvisor.ts',
    'src/views/client/AiAdvisorView.vue',
    'src/components/client/PortfolioDiagnosisPanel.vue',
  ]
  const source = files.map((file) => readFileSync(resolve(process.cwd(), file), 'utf-8')).join('\n')

  expect(source).not.toMatch(/(?:DIFY_(?:API_)?KEY|api[_-]?key|secret|password)\s*[:=]/i)
  expect(source).not.toMatch(/Bearer\s+[A-Za-z0-9._-]+/)
  expect(source).not.toMatch(/sk-[A-Za-z0-9]{20,}/)
})

test('AI chat keeps sync compatibility and configures a non-buffered stream path', () => {
  const aiAdvisorSource = readFileSync(resolve(process.cwd(), 'src/api/aiAdvisor.ts'), 'utf-8')
  const httpSource = readFileSync(resolve(process.cwd(), 'src/api/http.ts'), 'utf-8')
  const nginxSource = readFileSync(resolve(process.cwd(), 'nginx.conf'), 'utf-8')

  expect(aiAdvisorSource).toMatch(/\/api\/client\/ai\/chat['"],\s*data,\s*\{\s*timeout:\s*600000\s*\}/)
  expect(aiAdvisorSource).toContain("fetch('/api/client/ai/chat/stream'")
  expect(aiAdvisorSource).toContain("Accept: 'text/event-stream'")
  expect(aiAdvisorSource).toContain('getReader()')
  expect(aiAdvisorSource).not.toContain('new EventSource')
  expect(httpSource).toMatch(/timeout:\s*15000/)
  expect(nginxSource).toMatch(/location\s+=\s+\/api\/client\/ai\/chat\/stream/)
  expect(nginxSource).toMatch(/proxy_buffering\s+off;/)
  expect(nginxSource).toMatch(/proxy_cache\s+off;/)
  expect(nginxSource).toMatch(/gzip\s+off;/)
  expect(nginxSource).toMatch(/proxy_read_timeout\s+600s;/)
  expect(nginxSource).toMatch(/send_timeout\s+600s;/)
})

async function openAiAdvisor(page: Page) {
  await page.addInitScript(() => {
    window.localStorage.clear()
    window.sessionStorage.clear()
    window.localStorage.setItem('ra_token', 'test-token')
  })
  await page.goto('/client/ai-advisor')
  await expect(page.locator('#app')).toBeVisible()
  await expect(page.locator('.ai-advisor-page h1')).toContainText('AI 投顾助手')
}

async function ask(page: Page, question: string) {
  const input = page.locator('.ai-input input')
  await input.fill(question)
  await input.press('Enter')
}

async function setAiNow(page: Page, value: number) {
  await page.evaluate((now) => {
    ;(window as unknown as { __setAiNow: (value: number) => void }).__setAiNow(now)
  }, value)
}

async function mockAiAdvisorPage(page: Page) {
  await page.route('**/api/auth/user-info', async (route) => {
    await route.fulfill({
      json: {
        success: true,
        code: 0,
        message: 'success',
        data: {
          userId: 7,
          username: 'client_demo',
          displayName: '客户演示',
          roles: ['CLIENT'],
          permissions: [],
          menus: [{ id: 1, name: 'AI 投顾助手', path: '/client/ai-advisor' }],
        },
      },
    })
  })
  await page.route('**/api/system/menus/tree**', async (route) => {
    await route.fulfill({ json: { success: true, code: 0, message: 'success', data: [] } })
  })
  await page.route('**/api/customers**', async (route) => {
    await route.fulfill({
      json: {
        success: true,
        code: 0,
        message: 'success',
        data: { records: [{ customerId: 88, customerName: '客户演示', riskLevel: 'C3' }], total: 1, pageNo: 1, pageSize: 1 },
      },
    })
  })
  await page.route('**/api/wealth-accounts**', async (route) => {
    const url = route.request().url()
    if (url.includes('/positions')) {
      await route.fulfill({
        json: {
          success: true,
          code: 0,
          message: 'success',
          data: [{ fundName: '稳健配置精选组合', marketValue: 90000, costAmount: 90600 }],
        },
      })
      return
    }
    await route.fulfill({
      json: {
        success: true,
        code: 0,
        message: 'success',
        data: { records: [{ wealthAccountId: 11, totalAsset: 163192, availableCash: 13192 }], total: 1, pageNo: 1, pageSize: 20 },
      },
    })
  })
  await page.route('**/api/wealth-account-assets**', async (route) => {
    await route.fulfill({
      json: {
        success: true,
        code: 0,
        message: 'success',
        data: { records: [{ accountId: 11, totalAsset: 163192, marketValue: 150000 }], total: 1, pageNo: 1, pageSize: 20 },
      },
    })
  })
  await page.route('**/api/income-details**', async (route) => {
    await route.fulfill({ json: { success: true, code: 0, message: 'success', data: { records: [], total: 0, pageNo: 1, pageSize: 20 } } })
  })
  await page.route('**/api/portfolio-products**', async (route) => {
    await route.fulfill({
      json: {
        success: true,
        code: 0,
        message: 'success',
        data: {
          records: [{ productId: 21, productName: '稳健配置精选组合', productCode: 'RA2026001', riskLevel: 'R3', status: 'LISTED' }],
          total: 1,
          pageNo: 1,
          pageSize: 6,
        },
      },
    })
  })
  await page.route('**/api/dashboard/summary', async (route) => {
    await route.fulfill({ json: { success: true, code: 0, message: 'success', data: { fundCount: 10, portfolioProductCount: 2, riskWarningCount: 1 } } })
  })
  await page.route('**/api/funds**', async (route) => {
    await route.fulfill({
      json: {
        success: true,
        code: 0,
        message: 'success',
        data: {
          records: [
            {
              fundId: 1,
              fundCode: 'F000001',
              fundName: '稳健收益债券基金',
              fundType: 'BOND',
              riskLevel: 2,
              companyName: '稳健基金公司',
            },
          ],
          total: 1,
          pageNo: 1,
          pageSize: 8,
        },
      },
    })
  })
}

async function mockChat(
  page: Page,
  requests: ChatRequestBody[],
  resolveEvents: (body: ChatRequestBody) => StreamEvent[],
) {
  await page.route('**/api/client/ai/chat/stream', async (route) => {
    const body = route.request().postDataJSON() as ChatRequestBody
    requests.push(body)
    try {
      await fulfillStream(route, resolveEvents(body))
    } catch {
      await route.fulfill({ status: 503, body: 'service unavailable' })
    }
  })
}

async function fulfillStream(route: Route, events: StreamEvent[]) {
  await route.fulfill({
    status: 200,
    contentType: 'text/event-stream; charset=utf-8',
    headers: { 'Cache-Control': 'no-cache', 'X-Accel-Buffering': 'no' },
    body: events.map((item) => sse(item.event, item.data)).join(''),
  })
}

function sse(event: string, data: Record<string, unknown>) {
  return `event: ${event}\ndata: ${JSON.stringify(data)}\n\n`
}

function streamHeaders() {
  return {
    'Content-Type': 'text/event-stream; charset=utf-8',
    'Cache-Control': 'no-cache',
    'Connection': 'keep-alive',
  }
}

async function routeToStreamingServer(
  page: Page,
  handler: Parameters<typeof createServer>[0],
) {
  const server = createServer(handler)
  await new Promise<void>((resolveListen) => server.listen(0, '127.0.0.1', resolveListen))
  const port = (server.address() as AddressInfo).port
  await page.route('**/api/client/ai/chat/stream', async (route) => {
    await route.continue({ url: `http://127.0.0.1:${port}/stream` })
  })
  return server
}

async function closeServer(server: Server) {
  await new Promise<void>((resolveClose, rejectClose) => {
    server.close((error) => (error ? rejectClose(error) : resolveClose()))
  })
}
