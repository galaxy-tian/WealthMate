import { expect, test, type APIRequestContext, type APIResponse, type Page } from '@playwright/test'
import {
  API_BASE_URL,
  apiHeaders,
  backendAvailable,
  collectBlockingConsoleErrors,
  expectAppReady,
  expectNoBlockingErrors,
} from './helpers/auth'

const blockedTextPatterns = [
  /\bDEMO_?/i,
  /\bE2E_?/i,
  /\bTEST_?/i,
  /Playwright/i,
  /\bmock\b/i,
  /portfolio product/i,
  /example\.test/i,
  /\bSIGNED\b/,
  /\bERROR_RETRY\b/,
  /\bPARTIAL_CONFIRMED\b/,
  /\bADVISORY_FEE\b/,
  /\bMONTHLY_REPORT\b/,
  /\bPRODUCT_HOLDERS\b/,
  /\bINDEX\b/,
  /undefined/i,
  /\bnull\b/i,
  /NaN/,
  /Infinity/,
  /null%/i,
]

interface ApiPayload<T> {
  success: boolean
  code?: number
  message?: string
  data: T
}

interface PageResult<T> {
  records: T[]
  total: number
  pageNo: number
  pageSize: number
}

interface PositionItem {
  positionId: number
  accountId: number
  productId: number
  productCode?: string
  productName?: string
  marketValue?: number | string
}

interface WealthAccount {
  wealthAccountId: number
  customerId: number
  productId: number
  availableCash?: number | string
  frozenAmount?: number | string
  totalAsset?: number | string
  createdAt?: string
}

interface ProductRule {
  lockPeriodDays?: number
  minBuyAmount?: number | string
  minAppendAmount?: number | string
  minRedeemAmount?: number | string
  minRedeemShare?: number | string
}

interface TradeOrder {
  orderId?: number
  id?: number
  status: string
  orderType?: string
  productId?: number
  wealthAccountId?: number
}

interface ClientOrderItem {
  orderId: number
  orderNo: string
  orderTypeLabel: string
  statusLabel: string
  applyAmount?: number | string
  confirmedAmount?: number | string
  feeAmount?: number | string
}

interface ClientFeeItem {
  feeId: number
  feeTypeLabel: string
  statusLabel: string
  productId: number
  orderId?: number
  orderNo?: string
  feeAmount?: number | string
}

interface ClientMessage {
  id: string
  category: string
  categoryLabel: string
  relatedType?: string
  relatedId?: number
  actionPath?: string
}

interface AcceptanceContext {
  token: string
  headers: Record<string, string>
  customerId: number
  productId: number
  accountId: number
  fundId: number
  orderId: number
  tradeId: number
  positionId: number
  disclosureId: number
  reportId: number
}

let hasBackend = false

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

test('client route patrol, page quality and charts are accepted', async ({ page, request }) => {
  test.setTimeout(300_000)
  const consoleErrors = collectBlockingConsoleErrors(page)
  const context = await prepareAcceptanceContext(page, request)

  try {
    const routes = [
      '/client/home',
      '/client/funds',
      `/client/funds/${context.fundId}`,
      '/portfolios',
      `/portfolios/${context.productId}`,
      '/client/product-compare',
      '/client/ai-advisor',
      '/client/risk-assessment',
      `/client/risk-result?productId=${context.productId}`,
      `/client/suitability?productId=${context.productId}`,
      `/client/agreement-sign?productId=${context.productId}`,
      `/client/open-account?productId=${context.productId}`,
      `/client/buy-confirm?productId=${context.productId}&accountId=${context.accountId}`,
      `/client/redeem-confirm?productId=${context.productId}&accountId=${context.accountId}`,
      '/client/orders',
      `/client/orders/${context.orderId}`,
      '/client/trades',
      `/client/trades/${context.tradeId}`,
      '/client/assets',
      '/client/positions',
      `/client/positions/${context.positionId}`,
      '/client/income',
      '/client/fees',
      '/client/cash-flows',
      '/client/disclosures',
      `/client/disclosures/${context.disclosureId}`,
      '/client/reports',
      `/client/reports/${context.reportId}`,
      '/client/watchlist',
      '/client/messages',
      '/client/profile',
    ]

    for (const route of routes) {
      await page.goto(route, { waitUntil: 'domcontentloaded' })
      await expectAppReady(page)
      await expect(page, `${route} should stay in client-accessible workspace`).not.toHaveURL(/\/login|\/dashboard$/)
      await expectCleanPage(page, route)
      if (chartRoutes.some((chartRoute) => route.startsWith(chartRoute))) {
        await expectRenderableChart(page, route)
      }
      if (route === '/client/home' || route === '/client/orders') {
        await page.reload({ waitUntil: 'domcontentloaded' })
        await expectAppReady(page)
        await expectCleanPage(page, `${route} after reload`)
      }
    }

    await expectNoBlockingErrors(consoleErrors)
  } finally {
    consoleErrors.dispose()
  }
})

test('client buy and redeem loops settle once and keep ledgers consistent', async ({ page, request }) => {
  test.setTimeout(300_000)
  const consoleErrors = collectBlockingConsoleErrors(page)
  const context = await prepareAcceptanceContext(page, request)
  await ensureSuitability(request, context)
  await ensureSignedAgreement(request, context)

  try {
    const beforeBuyAccount = await getAccount(request, context)
    const beforeBuyMarketValue = await totalAccountMarketValue(request, context)
    const beforeBuyFees = await getClientFees(request, context)
    const beforeBuyFlows = await getFlows(request, context)
    const beforeBuyMessages = await getMessages(request, context)

    const buyOrderId = await createClientOrder(request, context, 'buy', 1000)
    await expect.poll(async () => (await getTradeOrder(request, context, buyOrderId)).status).toBe('SUBMITTED')
    await confirmDelivery(request, context, buyOrderId, 'SUCCESS')
    await expect.poll(async () => (await getTradeOrder(request, context, buyOrderId)).status).toBe('CONFIRMED')

    const buyDetail = await getClientOrderDetail(request, context, buyOrderId)
    expect(buyDetail.fundTrades.length, 'buy order should have fund trade items').toBeGreaterThan(0)
    expect(buyDetail.deliveries.length, 'buy order should have delivery records').toBeGreaterThan(0)
    expect(buyDetail.timeline.length, 'buy order should have timeline records').toBeGreaterThanOrEqual(3)
    expect(Number(buyDetail.overview.applyAmount || 0)).toBeCloseTo(sumAmount(buyDetail.fundTrades, 'applyAmount'), 1)
    expect(sumAmount(buyDetail.deliveries, 'confirmedAmount') + Number(buyDetail.overview.feeAmount || 0)).toBeGreaterThan(0)

    const afterBuyAccount = await getAccount(request, context)
    const afterBuyMarketValue = await totalAccountMarketValue(request, context)
    expect(afterBuyMarketValue, 'buy should increase account position value').toBeGreaterThan(beforeBuyMarketValue)
    expect(toNumber(afterBuyAccount.frozenAmount), 'buy frozen amount should be released after settlement').toBeLessThanOrEqual(toNumber(beforeBuyAccount.frozenAmount))
    expect(toNumber(afterBuyAccount.availableCash), 'buy settlement should only deduct fee after freeze release').toBeLessThanOrEqual(toNumber(beforeBuyAccount.availableCash))

    const afterBuyFees = await getClientFees(request, context)
    const buyFees = afterBuyFees.filter((fee) => fee.orderId === buyOrderId)
    expect(buyFees.length, 'buy fee should be traceable to the order').toBeGreaterThan(0)
    const afterBuyFlows = await getFlows(request, context)
    expect(afterBuyFlows.length, 'buy should create transaction flows').toBeGreaterThan(beforeBuyFlows.length)
    const afterBuyMessages = await getMessages(request, context)
    expect(afterBuyMessages.length, 'buy should create a client message').toBeGreaterThan(beforeBuyMessages.length)
    expect(afterBuyMessages.some((message) => Number(message.relatedId) === buyOrderId && message.actionPath === `/client/orders/${buyOrderId}`)).toBeTruthy()

    await confirmDelivery(request, context, buyOrderId, 'SUCCESS')
    expect((await getClientFees(request, context)).filter((fee) => fee.orderId === buyOrderId).length).toBe(buyFees.length)
    expect((await getFlows(request, context)).length).toBe(afterBuyFlows.length)
    expect((await getMessages(request, context)).filter((message) => Number(message.relatedId) === buyOrderId).length)
      .toBe(afterBuyMessages.filter((message) => Number(message.relatedId) === buyOrderId).length)

    const redeemStartAccount = await getAccount(request, context)
    const redeemStartMarketValue = await totalAccountMarketValue(request, context)
    const redeemStartFlows = await getFlows(request, context)

    const redeemOrderId = await createClientOrder(request, context, 'redeem', 500)
    await expect.poll(async () => (await getTradeOrder(request, context, redeemOrderId)).status).toBe('SUBMITTED')
    await confirmDelivery(request, context, redeemOrderId, 'SUCCESS')
    await expect.poll(async () => (await getTradeOrder(request, context, redeemOrderId)).status).toBe('CONFIRMED')

    const redeemDetail = await getClientOrderDetail(request, context, redeemOrderId)
    expect(redeemDetail.fundTrades.length, 'redeem order should have fund trade items').toBeGreaterThan(0)
    expect(redeemDetail.deliveries.length, 'redeem order should have delivery records').toBeGreaterThan(0)
    expect(redeemDetail.fundTrades.every((item: Record<string, unknown>) => toNumber(item.confirmedShare) >= 0)).toBeTruthy()

    const redeemEndAccount = await getAccount(request, context)
    const redeemEndMarketValue = await totalAccountMarketValue(request, context)
    expect(redeemEndMarketValue, 'redeem should not increase position value').toBeLessThanOrEqual(redeemStartMarketValue)
    expect(toNumber(redeemEndAccount.availableCash), 'redeem should increase available cash net of fee').toBeGreaterThan(toNumber(redeemStartAccount.availableCash))
    expect((await getClientFees(request, context)).some((fee) => fee.orderId === redeemOrderId), 'redeem fee should be traceable').toBeTruthy()
    expect((await getFlows(request, context)).length, 'redeem should create transaction flows').toBeGreaterThan(redeemStartFlows.length)
    expect((await getMessages(request, context)).some((message) => Number(message.relatedId) === redeemOrderId && message.actionPath === `/client/orders/${redeemOrderId}`)).toBeTruthy()

    const redeemFeeCount = (await getClientFees(request, context)).filter((fee) => fee.orderId === redeemOrderId).length
    const redeemFlowCount = (await getFlows(request, context)).length
    await confirmDelivery(request, context, redeemOrderId, 'SUCCESS')
    expect((await getClientFees(request, context)).filter((fee) => fee.orderId === redeemOrderId).length).toBe(redeemFeeCount)
    expect((await getFlows(request, context)).length).toBe(redeemFlowCount)

    await page.goto(`/client/orders/${buyOrderId}`, { waitUntil: 'domcontentloaded' })
    await expectAppReady(page)
    await expectCleanPage(page, `/client/orders/${buyOrderId}`)
    await page.goto(`/client/orders/${redeemOrderId}`, { waitUntil: 'domcontentloaded' })
    await expectAppReady(page)
    await expectCleanPage(page, `/client/orders/${redeemOrderId}`)

    expect(afterBuyFees.length, 'fee list should grow after buy').toBeGreaterThan(beforeBuyFees.length)
    await expectNoBlockingErrors(consoleErrors)
  } finally {
    consoleErrors.dispose()
  }
})

test('client data consistency, advisory linkage and permissions are accepted', async ({ page, request }) => {
  test.setTimeout(300_000)
  const consoleErrors = collectBlockingConsoleErrors(page)
  const context = await prepareAcceptanceContext(page, request)

  try {
    const orders = await getClientOrders(request, context, 200)
    expect(orders.filter((order) => order.orderTypeLabel === '买入').length).toBeGreaterThanOrEqual(3)
    expect(orders.filter((order) => order.orderTypeLabel === '赎回').length).toBeGreaterThanOrEqual(3)
    expect(orders.filter((order) => order.orderTypeLabel === '调仓').length).toBeGreaterThanOrEqual(3)
    expect(orders.filter((order) => order.orderTypeLabel === '差错补单').length).toBeGreaterThanOrEqual(2)

    for (const order of sampleOrdersByType(orders)) {
      const detail = await getClientOrderDetail(request, context, order.orderId)
      expect(detail.product.productName, 'order product should be named').toBeTruthy()
      expect(detail.tradeOrder.tradeOrderNo, 'trade order number should exist').toBeTruthy()
      expect(detail.fundTrades.length, 'order should have fund trade items').toBeGreaterThan(0)
      expect(detail.deliveries.length, 'order should have delivery records').toBeGreaterThan(0)
      expect(detail.fundTrades.every((item: Record<string, unknown>) => item.fundName && item.directionLabel && item.statusLabel)).toBeTruthy()
      expect(detail.deliveries.every((item: Record<string, unknown>) => (item.settlementNo || item.deliveryNo) && (item.statusLabel || item.resultLabel))).toBeTruthy()
      expect(Math.abs(Number(detail.overview.applyAmount || 0) - sumAmount(detail.fundTrades, 'applyAmount'))).toBeLessThanOrEqual(Math.max(1, Number(detail.overview.applyAmount || 0) * 0.02))
    }

    const feeSummary = await apiData<Record<string, unknown>>(await request.get(`${API_BASE_URL}/api/client/fees/summary`, { headers: context.headers }), 'fee summary')
    expect((feeSummary.trends as unknown[]).length).toBe(12)
    expect((feeSummary.typeAmounts as unknown[]).length).toBeGreaterThan(0)
    expect(toNumber(feeSummary.totalFee), 'total fee should not be zero').toBeGreaterThan(0)

    const positionDetail = await apiData<Record<string, unknown>>(await request.get(`${API_BASE_URL}/api/client/positions/${context.positionId}`, { headers: context.headers }), 'position detail')
    expect((positionDetail.incomeTrend as unknown[]).length).toBeGreaterThanOrEqual(180)
    expect((positionDetail.componentFunds as unknown[]).length).toBeGreaterThan(0)
    expect((positionDetail.assetAllocation as unknown[]).length).toBeGreaterThan(0)
    expect((positionDetail.historyTrades as unknown[]).length).toBeGreaterThan(0)
    expect((positionDetail.fees as unknown[]).length).toBeGreaterThan(0)

    const reportList = await apiData<PageResult<Record<string, unknown>>>(await request.get(`${API_BASE_URL}/api/client/reports?pageNo=1&pageSize=30`, { headers: context.headers }), 'report list')
    expect(reportList.records.filter((report) => report.reportTypeLabel === '月度报告').length).toBeGreaterThanOrEqual(3)
    expect(reportList.records.some((report) => report.reportTypeLabel === '季度报告')).toBeTruthy()
    const reportDetail = await apiData<Record<string, unknown>>(await request.get(`${API_BASE_URL}/api/client/reports/${context.reportId}`, { headers: context.headers }), 'report detail')
    expect(reportDetail.assetSummary).toBeTruthy()
    expect((reportDetail.curves as unknown[]).length).toBeGreaterThan(5)
    expect((reportDetail.positions as unknown[]).length).toBeGreaterThan(0)
    expect((reportDetail.allocations as unknown[]).length).toBeGreaterThan(0)
    expect((reportDetail.fees as unknown[]).length).toBeGreaterThan(0)
    expect((reportDetail.trades as unknown[]).length).toBeGreaterThan(0)
    expect(reportDetail.riskMetric).toBeTruthy()
    expect(String(reportDetail.riskNotice || '').length).toBeGreaterThan(20)

    const rebalanceOrders = orders.filter((order) => order.orderTypeLabel === '调仓')
    const rebalanceDisclosure = await apiData<PageResult<Record<string, unknown>>>(await request.get(`${API_BASE_URL}/api/client/disclosures?pageNo=1&pageSize=20&disclosureType=REBALANCE_NOTICE`, { headers: context.headers }), 'rebalance disclosures')
    const messages = await getMessages(request, context)
    expect(rebalanceOrders.length, 'rebalance orders should exist').toBeGreaterThanOrEqual(3)
    expect(rebalanceDisclosure.records.length, 'rebalance disclosures should exist').toBeGreaterThan(0)
    expect(messages.some((message) => message.categoryLabel === '调仓提醒' || message.category === 'REBALANCE'), 'rebalance message should exist').toBeTruthy()

    const invalidOrder = await request.get(`${API_BASE_URL}/api/client/orders/999999999`, { headers: context.headers })
    await expectNoDataOrForbidden(invalidOrder, 'invalid order should not expose data')
    const invalidPosition = await request.get(`${API_BASE_URL}/api/client/positions/999999999`, { headers: context.headers })
    await expectNoDataOrForbidden(invalidPosition, 'invalid position should not expose data')
    const invalidDisclosure = await request.get(`${API_BASE_URL}/api/client/disclosures/999999999`, { headers: context.headers })
    await expectNoDataOrForbidden(invalidDisclosure, 'invalid disclosure should not expose data')
    const invalidReport = await request.get(`${API_BASE_URL}/api/client/reports/999999999`, { headers: context.headers })
    await expectNoDataOrForbidden(invalidReport, 'invalid report should not expose data')

    await expectNoBlockingErrors(consoleErrors)
  } finally {
    consoleErrors.dispose()
  }
})

test('client trade exceptions return Chinese business messages', async ({ page, request }) => {
  test.setTimeout(180_000)
  const context = await prepareAcceptanceContext(page, request)

  await expectBusinessFailure(
    request.post(`${API_BASE_URL}/api/client/trades/buy`, {
      headers: context.headers,
      data: { customerId: context.customerId, productId: context.productId, wealthAccountId: context.accountId, amount: 0 },
    }),
    /交易金额必须大于0/,
  )
  await expectBusinessFailure(
    request.post(`${API_BASE_URL}/api/client/trades/buy`, {
      headers: context.headers,
      data: { customerId: context.customerId, productId: context.productId, wealthAccountId: context.accountId, amount: -1 },
    }),
    /交易金额必须大于0/,
  )
  await expectBusinessFailure(
    request.post(`${API_BASE_URL}/api/client/trades/buy`, {
      headers: context.headers,
      data: { customerId: context.customerId, productId: context.productId, wealthAccountId: context.accountId, amount: 100 },
    }),
    /低于|最低|起投/,
  )
  await expectBusinessFailure(
    request.post(`${API_BASE_URL}/api/client/trades/redeem`, {
      headers: context.headers,
      data: { customerId: context.customerId, productId: context.productId, wealthAccountId: context.accountId, amount: 999999999 },
    }),
    /持仓市值不足|超过|不足|锁定期/,
  )
  await expectBusinessFailure(
    request.post(`${API_BASE_URL}/api/client/trades/buy`, {
      headers: context.headers,
      data: { customerId: context.customerId + 999, productId: context.productId, wealthAccountId: context.accountId, amount: 1000 },
    }),
    /无权|403/,
  )

  const noAuthPage = await page.context().newPage()
  await noAuthPage.goto('/client/orders', { waitUntil: 'domcontentloaded' })
  await expect(noAuthPage).toHaveURL(/\/login/)
  await noAuthPage.close()
})

const chartRoutes = [
  '/client/home',
  '/client/funds',
  '/portfolios/',
  '/client/positions/',
  '/client/fees',
  '/client/reports/',
]

async function prepareAcceptanceContext(page: Page, request: APIRequestContext): Promise<AcceptanceContext> {
  const token = await loginClient(page, request)
  const headers = apiHeaders(token)
  const positions = await apiData<PageResult<PositionItem>>(await request.get(`${API_BASE_URL}/api/client/positions?pageNo=1&pageSize=20`, { headers }), 'client positions')
  expect(positions.records.length, 'client should have positions').toBeGreaterThan(0)
  const { position, account } = await selectTradablePosition(request, headers, positions.records)
  const orders = await apiData<PageResult<ClientOrderItem>>(await request.get(`${API_BASE_URL}/api/client/orders?pageNo=1&pageSize=20`, { headers }), 'client orders')
  expect(orders.records.length, 'client should have orders').toBeGreaterThan(0)
  const disclosures = await apiData<PageResult<Record<string, unknown>>>(await request.get(`${API_BASE_URL}/api/client/disclosures?pageNo=1&pageSize=20`, { headers }), 'client disclosures')
  expect(disclosures.records.length, 'client should have disclosures').toBeGreaterThan(0)
  const reports = await apiData<PageResult<Record<string, unknown>>>(await request.get(`${API_BASE_URL}/api/client/reports?pageNo=1&pageSize=20`, { headers }), 'client reports')
  expect(reports.records.length, 'client should have reports').toBeGreaterThan(0)
  const funds = await apiData<PageResult<Record<string, unknown>>>(await request.get(`${API_BASE_URL}/api/funds?pageNo=1&pageSize=1`, { headers }), 'funds')
  expect(funds.records.length, 'fund list should have records').toBeGreaterThan(0)

  return {
    token,
    headers,
    customerId: Number(account.customerId),
    productId: Number(position.productId),
    accountId: Number(position.accountId),
    fundId: Number(funds.records[0].fundId),
    orderId: Number(orders.records[0].orderId),
    tradeId: Number(orders.records[0].orderId),
    positionId: Number(position.positionId),
    disclosureId: Number(disclosures.records[0].disclosureId),
    reportId: Number(reports.records[0].reportId),
  }
}

async function selectTradablePosition(request: APIRequestContext, headers: Record<string, string>, positions: PositionItem[]) {
  const candidates: Array<{ position: PositionItem; account: WealthAccount; unlocked: boolean; availableCash: number; marketValue: number }> = []
  for (const position of positions) {
    if (!position.accountId || !position.productId) {
      continue
    }
    const account = await apiData<WealthAccount>(await request.get(`${API_BASE_URL}/api/wealth-accounts/${position.accountId}`, { headers }), `wealth account ${position.accountId}`)
    const rule = await apiData<ProductRule>(await request.get(`${API_BASE_URL}/api/client/products/${position.productId}/rule`, { headers }), `product rule ${position.productId}`).catch(() => ({}))
    const lockDays = Number(rule.lockPeriodDays || 0)
    const createdAt = account.createdAt ? new Date(account.createdAt).getTime() : 0
    const unlocked = !createdAt || Date.now() - createdAt >= lockDays * 24 * 60 * 60 * 1000
    candidates.push({
      position,
      account,
      unlocked,
      availableCash: toNumber(account.availableCash),
      marketValue: toNumber(position.marketValue),
    })
  }
  const selected = candidates
    .filter((candidate) => candidate.unlocked && candidate.availableCash >= 1000 && candidate.marketValue >= 500)
    .sort((left, right) => new Date(left.account.createdAt || '1970-01-01').getTime() - new Date(right.account.createdAt || '1970-01-01').getTime())[0]
    || candidates.find((candidate) => candidate.availableCash >= 1000 && candidate.marketValue >= 500)
    || candidates[0]
  expect(selected, 'client should have a tradable position').toBeTruthy()
  return selected
}

async function loginClient(page: Page, request: APIRequestContext) {
  const response = await request.post(`${API_BASE_URL}/api/auth/login`, {
    data: { username: 'client_demo', password: 'client123456' },
  })
  const payload = await parsePayload<Record<string, unknown>>(response, 'client login')
  const token = String(payload.data?.token || '')
  expect(token, payload.message || 'client login should return token').toBeTruthy()
  await page.addInitScript((storedToken) => {
    window.localStorage.clear()
    window.sessionStorage.clear()
    window.localStorage.setItem('ra_token', storedToken)
  }, token)
  await page.evaluate((storedToken) => {
    window.localStorage.clear()
    window.sessionStorage.clear()
    window.localStorage.setItem('ra_token', storedToken)
  }, token).catch(() => undefined)
  return token
}

async function apiData<T>(response: APIResponse, label: string): Promise<T> {
  const payload = await parsePayload<T>(response, label)
  expect(payload.success, payload.message || `${label} should succeed`).toBeTruthy()
  expect(payload.data, `${label} should return data`).toBeTruthy()
  return payload.data
}

async function apiOk<T>(response: APIResponse, label: string): Promise<ApiPayload<T>> {
  const payload = await parsePayload<T>(response, label)
  expect(payload.success, payload.message || `${label} should succeed`).toBeTruthy()
  return payload
}

async function parsePayload<T>(response: APIResponse, label: string): Promise<ApiPayload<T>> {
  expect(response.ok(), `${label} should be HTTP 2xx: ${response.status()}`).toBeTruthy()
  return await response.json()
}

async function expectCleanPage(page: Page, route: string) {
  const text = await page.locator('body').innerText()
  expect(text.trim().length, `${route} should not be empty`).toBeGreaterThan(20)
  expect(text, `${route} should not show 404`).not.toMatch(/\b404\b|页面不存在|Not Found/i)
  for (const pattern of blockedTextPatterns) {
    expect(text, `${route} should not contain ${pattern}`).not.toMatch(pattern)
  }
}

async function expectRenderableChart(page: Page, route: string) {
  await expect.poll(async () => page.locator('canvas').count(), { message: `${route} should render chart canvas` }).toBeGreaterThan(0)
  const canvases = await page.locator('canvas').evaluateAll((items) => items.map((item) => {
    const canvas = item as HTMLCanvasElement
    return { width: canvas.width, height: canvas.height, dataLength: canvas.toDataURL().length }
  }))
  expect(canvases.some((canvas) => canvas.width > 0 && canvas.height > 0 && canvas.dataLength > 500), `${route} chart should be non-empty`).toBeTruthy()
}

async function ensureSignedAgreement(request: APIRequestContext, context: AcceptanceContext) {
  const existing = await apiData<PageResult<Record<string, unknown>>>(await request.get(`${API_BASE_URL}/api/investment-agreements?customerId=${context.customerId}&productId=${context.productId}&status=SIGNED&pageNo=1&pageSize=10`, { headers: context.headers }), 'investment agreements')
  if (existing.records.length > 0) {
    return
  }
  const templates = await apiData<PageResult<Record<string, unknown>>>(await request.get(`${API_BASE_URL}/api/agreement-templates?status=ACTIVE&pageNo=1&pageSize=1`, { headers: context.headers }), 'agreement templates')
  expect(templates.records.length, 'active agreement template should exist').toBeGreaterThan(0)
  await apiData<Record<string, unknown>>(await request.post(`${API_BASE_URL}/api/investment-agreements/sign`, {
    headers: context.headers,
    data: {
      customerId: context.customerId,
      productId: context.productId,
      templateId: templates.records[0].id,
      remark: '客户已确认线上协议。',
    },
  }), 'sign agreement')
}

async function ensureSuitability(request: APIRequestContext, context: AcceptanceContext) {
  await apiData<Record<string, unknown>>(await request.post(`${API_BASE_URL}/api/suitability-checks/check`, {
    headers: context.headers,
    data: {
      customerId: context.customerId,
      productId: context.productId,
      customerConfirmed: true,
    },
  }), 'suitability check')
}

async function getAccount(request: APIRequestContext, context: AcceptanceContext) {
  return await apiData<WealthAccount>(await request.get(`${API_BASE_URL}/api/wealth-accounts/${context.accountId}`, { headers: context.headers }), 'wealth account')
}

async function totalAccountMarketValue(request: APIRequestContext, context: AcceptanceContext) {
  const positions = await apiData<Array<Record<string, unknown>>>(await request.get(`${API_BASE_URL}/api/wealth-accounts/${context.accountId}/positions`, { headers: context.headers }), 'account positions')
  return positions.reduce((sum, position) => sum + toNumber(position.marketValue), 0)
}

async function createClientOrder(request: APIRequestContext, context: AcceptanceContext, type: 'buy' | 'redeem', amount: number) {
  const orderId = await apiData<number>(await request.post(`${API_BASE_URL}/api/client/trades/${type}`, {
    headers: context.headers,
    data: {
      customerId: context.customerId,
      productId: context.productId,
      wealthAccountId: context.accountId,
      amount,
    },
  }), `${type} client order`)
  expect(Number(orderId), `${type} order id should be returned`).toBeGreaterThan(0)
  return Number(orderId)
}

async function getTradeOrder(request: APIRequestContext, context: AcceptanceContext, orderId: number) {
  return await apiData<TradeOrder>(await request.get(`${API_BASE_URL}/api/trade-orders/${orderId}`, { headers: context.headers }), 'trade order')
}

async function confirmDelivery(request: APIRequestContext, context: AcceptanceContext, orderId: number, result: 'SUCCESS' | 'FAILED') {
  await apiOk<null>(await request.post(`${API_BASE_URL}/api/delivery-orders/mock-confirm`, {
    headers: context.headers,
    data: { orderId, result },
  }), 'mock delivery confirm')
}

async function getClientOrderDetail(request: APIRequestContext, context: AcceptanceContext, orderId: number) {
  return await apiData<Record<string, any>>(await request.get(`${API_BASE_URL}/api/client/orders/${orderId}`, { headers: context.headers }), 'client order detail')
}

async function getClientOrders(request: APIRequestContext, context: AcceptanceContext, pageSize: number) {
  const result = await apiData<PageResult<ClientOrderItem>>(await request.get(`${API_BASE_URL}/api/client/orders?pageNo=1&pageSize=${pageSize}`, { headers: context.headers }), 'client orders')
  return result.records
}

async function getClientFees(request: APIRequestContext, context: AcceptanceContext) {
  const result = await apiData<PageResult<ClientFeeItem>>(await request.get(`${API_BASE_URL}/api/client/fees?pageNo=1&pageSize=200`, { headers: context.headers }), 'client fees')
  return result.records
}

async function getFlows(request: APIRequestContext, context: AcceptanceContext) {
  const result = await apiData<PageResult<Record<string, unknown>>>(await request.get(`${API_BASE_URL}/api/transaction-flows?accountId=${context.accountId}&pageNo=1&pageSize=200`, { headers: context.headers }), 'transaction flows')
  return result.records
}

async function getMessages(request: APIRequestContext, context: AcceptanceContext) {
  return await apiData<ClientMessage[]>(await request.get(`${API_BASE_URL}/api/client/messages`, { headers: context.headers }), 'client messages')
}

function sampleOrdersByType(orders: ClientOrderItem[]) {
  const samples: ClientOrderItem[] = []
  for (const label of ['买入', '赎回', '调仓', '差错补单']) {
    samples.push(...orders.filter((order) => order.orderTypeLabel === label).slice(0, label === '差错补单' ? 2 : 3))
  }
  return samples
}

async function expectNoDataOrForbidden(response: APIResponse, label: string) {
  expect([200, 401, 403, 404].includes(response.status()), `${label}: HTTP status ${response.status()}`).toBeTruthy()
  const payload = await response.json().catch(() => null)
  if (payload) {
    expect(Boolean(payload.success) && Boolean(payload.data), label).toBeFalsy()
    expect(JSON.stringify(payload), label).not.toMatch(/SQL|Exception|StackTrace|NullPointer|java\./i)
  }
}

async function expectBusinessFailure(responsePromise: Promise<APIResponse>, messagePattern: RegExp) {
  const response = await responsePromise
  expect([200, 400, 401, 403, 404].includes(response.status()), `business failure HTTP status ${response.status()}`).toBeTruthy()
  const payload = await response.json().catch(() => null)
  expect(Boolean(payload?.success), 'business response should not succeed').toBeFalsy()
  const message = String(payload?.message || payload?.msg || '')
  expect(message, 'error message should be Chinese business text').toMatch(messagePattern)
  expect(message).not.toMatch(/Request failed|Error|500|Exception/i)
}

function sumAmount(items: Array<Record<string, unknown>>, key: string) {
  return items.reduce((sum, item) => sum + toNumber(item[key]), 0)
}

function toNumber(value: unknown) {
  const numberValue = Number(value ?? 0)
  return Number.isFinite(numberValue) ? numberValue : 0
}
