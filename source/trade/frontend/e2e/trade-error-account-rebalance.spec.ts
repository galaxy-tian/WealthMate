import { expect, test, type APIRequestContext, type Page } from '@playwright/test'
import {
  API_BASE_URL,
  apiHeaders,
  backendAvailable,
  collectBlockingConsoleErrors,
  expectAppReady,
  expectNoBlockingErrors,
  loginAsAdmin,
} from './helpers/auth'

let hasBackend = false

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

test('trade error and account rebalance close real settlement loops', async ({ page, request }) => {
  const session = await loginAsAdmin(page, request)
  const headers = apiHeaders(session.token)

  const errorTrade = await findActionableErrorTrade(request, headers)
  expect(errorTrade?.errorId, 'an actionable error trade should exist').toBeGreaterThan(0)

  const errorDetail = await apiGet<ErrorTrade>(request, headers, `/api/error-trades/${errorTrade.errorId}`)
  expect(errorDetail.orderId, 'error trade should trace original order').toBeGreaterThan(0)
  expect(errorDetail.settlementId, 'error trade should trace failed settlement').toBeGreaterThan(0)

  const candidates = await ensureReplacementCandidates(request, headers, errorTrade.errorId)
  expect(candidates.length, 'replacement candidates should be generated').toBeGreaterThanOrEqual(3)
  const selectedCandidate = await selectValidCandidate(request, headers, errorTrade.errorId, candidates)

  const retryOne = await apiPost<{ orderId: number }>(
    request,
    headers,
    `/api/error-trades/${errorTrade.errorId}/create-retry-order`,
    {
      handleMethod: 'REPLACE_FUND',
      replacementFundId: selectedCandidate.fundId,
      operatorName: '验收人员',
      opinion: '选择同类替代基金并生成补单',
    },
  )
  const retryTwo = await apiPost<{ orderId: number }>(
    request,
    headers,
    `/api/error-trades/${errorTrade.errorId}/create-retry-order`,
    {
      handleMethod: 'REPLACE_FUND',
      replacementFundId: selectedCandidate.fundId,
      operatorName: '验收人员',
      opinion: '重复生成补单幂等校验',
    },
  )
  expect(retryOne.orderId).toBeGreaterThan(0)
  expect(retryTwo.orderId).toBe(retryOne.orderId)

  const resubmit = await apiPost<{ orderId: number }>(
    request,
    headers,
    `/api/error-trades/${errorTrade.errorId}/resubmit`,
    {},
  )
  expect(resubmit.orderId).toBe(retryOne.orderId)
  await confirmOrderSettlements(request, headers, retryOne.orderId)
  await apiPost(request, headers, `/api/error-trades/${errorTrade.errorId}/resolve`, {
    operatorName: '验收人员',
    opinion: '二次交割成功，差错已闭环',
  })
  const resolvedError = await apiGet<ErrorTrade>(request, headers, `/api/error-trades/${errorTrade.errorId}`)
  expect(resolvedError.handleStatus).toBe('RESOLVED')
  expect(resolvedError.logs.length, 'error handling logs should be retained').toBeGreaterThanOrEqual(3)

  const candidateAccount = await findRebalanceCandidate(request, headers)
  const rebalanceCreate = await apiPost<{ accountRebalanceId: number }>(
    request,
    headers,
    '/api/account-rebalances',
    {
      accountId: candidateAccount.account.wealthAccountId,
      productId: candidateAccount.account.productId,
      rebalanceReason: 'HOLDING_DEVIATION',
      creatorName: '验收人员',
    },
  )
  const rebalanceId = rebalanceCreate.accountRebalanceId
  expect(rebalanceId).toBeGreaterThan(0)

  const preview = await apiPost<AccountRebalancePreview>(
    request,
    headers,
    `/api/account-rebalances/${rebalanceId}/preview`,
    {},
  )
  expect(preview.beforeHoldings.length, 'preview should include before holdings').toBeGreaterThan(0)
  expect(preview.standardHoldings.length, 'preview should include standard holdings').toBeGreaterThan(0)
  expect(preview.suggestions.length, 'preview should include adjustment suggestions').toBeGreaterThan(0)

  const rebalanceValidation = await apiPost<ValidationResult>(
    request,
    headers,
    `/api/account-rebalances/${rebalanceId}/validate`,
    {},
  )
  expect(['PASS', 'WARNING']).toContain(rebalanceValidation.status)
  await apiPost(request, headers, `/api/account-rebalances/${rebalanceId}/confirm`, {
    operatorName: '验收人员',
    opinion: '确认账户级调仓方案',
  })

  const ordersOne = await apiPost<TradeOrder[]>(
    request,
    headers,
    `/api/account-rebalances/${rebalanceId}/generate-orders`,
    {},
  )
  const ordersTwo = await apiPost<TradeOrder[]>(
    request,
    headers,
    `/api/account-rebalances/${rebalanceId}/generate-orders`,
    {},
  )
  expect(ordersOne.length, 'confirmed account rebalance should generate orders').toBeGreaterThan(0)
  expect(ordersTwo.map((item) => item.orderId)).toEqual(ordersOne.map((item) => item.orderId))

  const accountOrderId = ordersOne[0].orderId
  await apiPost(request, headers, `/api/trade-orders/${accountOrderId}/submit`, {})
  await confirmOrderSettlements(request, headers, accountOrderId)
  const completedRebalance = await apiGet<AccountRebalance>(
    request,
    headers,
    `/api/account-rebalances/${rebalanceId}`,
  )
  expect(completedRebalance.accountId).toBe(candidateAccount.account.wealthAccountId)
  expect(completedRebalance.orders.length, 'rebalance detail should trace trade orders').toBeGreaterThan(0)
  expect(completedRebalance.settlements.length, 'rebalance detail should trace settlements').toBeGreaterThan(0)

  const consoleErrors = collectBlockingConsoleErrors(page)
  try {
    for (const route of [
      '/operation/trade-errors',
      `/operation/trade-errors/${errorTrade.errorId}`,
      '/operation/wealth-accounts',
      `/operation/wealth-accounts/${candidateAccount.account.wealthAccountId}`,
      '/operation/account-rebalance',
      `/operation/account-rebalance/create?accountId=${candidateAccount.account.wealthAccountId}`,
      `/operation/account-rebalance/${rebalanceId}`,
      '/client/positions',
      '/client/assets',
      '/client/trades',
      '/client/cash-flows',
      '/client/messages',
    ]) {
      await page.goto(route, { waitUntil: 'domcontentloaded' })
      await expectAppReady(page)
      await expectCleanBusinessPage(page)
    }
    await expectNoBlockingErrors(consoleErrors)
  } finally {
    consoleErrors.dispose()
  }
})

async function findActionableErrorTrade(request: APIRequestContext, headers: Record<string, string>) {
  for (const status of ['OPEN', 'ANALYZING', 'REPLACEMENT_SELECTED']) {
    const records = await firstPage<ErrorTrade>(
      request,
      headers,
      `/api/error-trades?handleStatus=${status}&pageNo=1&pageSize=30`,
    )
    const candidate = records.find((item) => Number(item.errorId) > 0)
    if (candidate) return candidate
  }
  const records = await firstPage<ErrorTrade>(request, headers, '/api/error-trades?pageNo=1&pageSize=30')
  return records.find((item) => !['RESOLVED', 'IGNORED', 'CLOSED'].includes(item.handleStatus))
}

async function ensureReplacementCandidates(
  request: APIRequestContext,
  headers: Record<string, string>,
  errorId: number,
) {
  let candidates = await apiGet<ReplacementCandidate[]>(
    request,
    headers,
    `/api/error-trades/${errorId}/replacement-candidates`,
  )
  if (candidates.length < 3) {
    candidates = await apiPost<ReplacementCandidate[]>(
      request,
      headers,
      `/api/error-trades/${errorId}/refresh-candidates`,
      {},
    )
  }
  return candidates
}

async function selectValidCandidate(
  request: APIRequestContext,
  headers: Record<string, string>,
  errorId: number,
  candidates: ReplacementCandidate[],
) {
  for (const candidate of candidates) {
    await apiPost(request, headers, `/api/error-trades/${errorId}/select-replacement`, {
      handleMethod: 'REPLACE_FUND',
      replacementFundId: candidate.fundId,
      operatorName: '验收人员',
      opinion: '选择替代基金',
    })
    const validation = await apiPost<ValidationResult>(request, headers, `/api/error-trades/${errorId}/validate`, {
      handleMethod: 'REPLACE_FUND',
      replacementFundId: candidate.fundId,
    })
    if (['PASS', 'WARNING'].includes(validation.status)) {
      return candidate
    }
  }
  throw new Error('no replacement candidate passed validation')
}

async function findRebalanceCandidate(request: APIRequestContext, headers: Record<string, string>) {
  const accounts = await firstPage<WealthAccount>(
    request,
    headers,
    '/api/wealth-accounts?status=ACTIVE&pageNo=1&pageSize=100',
  )
  for (const account of accounts.filter((item) => item.productId)) {
    const [holdings, deviation] = await Promise.all([
      apiGet<AccountHolding[]>(request, headers, `/api/wealth-accounts/${account.wealthAccountId}/holdings`),
      apiPost<AccountDeviation>(request, headers, `/api/wealth-accounts/${account.wealthAccountId}/deviation-analysis`, {}),
    ])
    const suggestions = deviation.deviations.filter((item) => {
      return ['BUY', 'SELL'].includes(item.adjustmentDirection) && numberValue(item.adjustmentAmount) >= 1
    })
    if (!holdings.length || !suggestions.length) continue

    const buyAmount = suggestions
      .filter((item) => item.adjustmentDirection === 'BUY')
      .reduce((sum, item) => sum + numberValue(item.adjustmentAmount), 0)
    if (buyAmount > numberValue(account.availableCash)) continue

    const shareByFund = new Map(holdings.map((item) => [item.fundId, numberValue(item.shareAmount)]))
    const sellOk = suggestions.every((item) => {
      return item.adjustmentDirection !== 'SELL' || numberValue(item.estimatedShare) <= (shareByFund.get(item.fundId) || 0)
    })
    if (sellOk) {
      return { account, deviation }
    }
  }
  throw new Error('no wealth account passed rebalance pre-check')
}

async function confirmOrderSettlements(request: APIRequestContext, headers: Record<string, string>, orderId: number) {
  const settlements = await apiGet<Settlement[]>(request, headers, `/api/trade-orders/${orderId}/settlements`)
  expect(settlements.length, `order ${orderId} should have settlements`).toBeGreaterThan(0)
  for (const settlement of settlements) {
    await apiPost(request, headers, `/api/settlements/${settlement.deliveryId}/confirm`, { result: 'SUCCESS' })
  }
}

async function firstPage<T>(request: APIRequestContext, headers: Record<string, string>, path: string) {
  const data = await apiGet<PageLike<T> | T[]>(request, headers, path)
  return Array.isArray(data) ? data : data.records || []
}

async function apiGet<T = unknown>(request: APIRequestContext, headers: Record<string, string>, path: string) {
  const response = await request.get(`${API_BASE_URL}${path}`, { headers })
  expect(response.ok(), `${path} should be HTTP 2xx: ${response.status()}`).toBeTruthy()
  const payload = await response.json()
  expect(payload.success, payload.message || `${path} should succeed`).toBeTruthy()
  return payload.data as T
}

async function apiPost<T = unknown>(
  request: APIRequestContext,
  headers: Record<string, string>,
  path: string,
  data: unknown,
) {
  const response = await request.post(`${API_BASE_URL}${path}`, { headers, data })
  expect(response.ok(), `${path} should be HTTP 2xx: ${response.status()}`).toBeTruthy()
  const payload = await response.json()
  expect(payload.success, payload.message || `${path} should succeed`).toBeTruthy()
  return payload.data as T
}

async function expectCleanBusinessPage(page: Page) {
  const text = await page.locator('body').innerText()
  expect(text).not.toMatch(/\b(DEMO|E2E|TEST|Playwright|mock|portfolio product|undefined|NaN|Infinity|null%)\b/i)
  expect(text).not.toMatch(/\b(ERROR_RETRY|ACCOUNT_REBALANCE|OVERWEIGHT|RESUBMITTED)\b/)
}

function numberValue(value: unknown) {
  if (value === null || value === undefined || value === '') return 0
  return Number(value)
}

interface PageLike<T> {
  records?: T[]
}

interface ErrorTrade {
  errorId: number
  settlementId: number
  orderId: number
  handleStatus: string
  logs: unknown[]
}

interface ReplacementCandidate {
  fundId: number
}

interface ValidationResult {
  status: string
}

interface WealthAccount {
  wealthAccountId: number
  productId: number
  availableCash: number
}

interface AccountHolding {
  fundId: number
  shareAmount: number
}

interface AccountDeviation {
  deviations: Array<{
    fundId: number
    adjustmentDirection: string
    adjustmentAmount: number
    estimatedShare: number
  }>
}

interface AccountRebalancePreview {
  beforeHoldings: unknown[]
  standardHoldings: unknown[]
  suggestions: unknown[]
}

interface TradeOrder {
  orderId: number
}

interface Settlement {
  deliveryId: number
}

interface AccountRebalance {
  accountId: number
  orders: unknown[]
  settlements: unknown[]
}
