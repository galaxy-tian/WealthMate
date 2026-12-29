import { expect, test, type APIRequestContext } from '@playwright/test'
import {
  API_BASE_URL,
  apiHeaders,
  backendAvailable,
  collectBlockingConsoleErrors,
  expectAppReady,
  expectNoBlockingErrors,
  loginAsAdmin,
} from './helpers/auth'
import { createRunId } from './helpers/testData'
import {
  confirmDelivery,
  createBuyOrder,
  getTradeOrder,
  prepareTradeContext,
} from './helpers/tradeData'

let hasBackend = false

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

test('trade management lifecycle closes rebalance, order and settlement loop', async ({ page, request }) => {
  const session = await loginAsAdmin(page, request)
  const headers = apiHeaders(session.token)

  const runId = createRunId('E2E_TRADE_LIFECYCLE')
  const context = await prepareTradeContext(request, session.token, runId)
  const buyOrderId = await createBuyOrder(request, session.token, context, 50_000)
  await confirmDelivery(request, session.token, buyOrderId, 'SUCCESS', runId)
  await expect.poll(async () => {
    return (await getTradeOrder(request, session.token, buyOrderId)).status
  }, { message: 'seed buy order should create sellable positions before rebalance' }).toBe('CONFIRMED')

  const productId = context.product.productId

  const createPayload = await apiPost<{ taskId: number }>(request, headers, '/api/rebalance-tasks', {
    taskName: `Trade lifecycle acceptance ${Date.now()}`,
    productId,
    triggerReason: 'Trade lifecycle acceptance task',
    sourceType: 'PRODUCT_REBALANCE',
  })
  const taskId = Number(createPayload.taskId)
  expect(taskId).toBeGreaterThan(0)

  const validation = await apiPost<{ status: string }>(request, headers, `/api/rebalance-tasks/${taskId}/validate`, {})
  expect(['PASS', 'WARNING']).toContain(validation.status)
  await apiPost(request, headers, `/api/rebalance-tasks/${taskId}/submit`, { reason: 'submit for approval' })
  await apiPost(request, headers, `/api/rebalance-tasks/${taskId}/approve`, { reason: 'approval passed' })

  const firstGenerate = await apiPost<Array<{ orderId: number }>>(
    request,
    headers,
    `/api/rebalance-tasks/${taskId}/generate-orders`,
    {},
  )
  const secondGenerate = await apiPost<Array<{ orderId: number }>>(
    request,
    headers,
    `/api/rebalance-tasks/${taskId}/generate-orders`,
    {},
  )
  expect(firstGenerate.length, 'approved rebalance should generate trade orders').toBeGreaterThan(0)
  expect(secondGenerate.map((item) => item.orderId)).toEqual(firstGenerate.map((item) => item.orderId))

  const orderId = firstGenerate[0].orderId
  await apiPost(request, headers, `/api/trade-orders/${orderId}/submit`, {})
  const settlements = await firstPage<{ deliveryId: number }>(request, headers, `/api/trade-orders/${orderId}/settlements`)
  expect(settlements.length, 'submitted order should create pending settlements').toBeGreaterThan(0)
  await apiPost(request, headers, `/api/settlements/${settlements[0].deliveryId}/confirm`, { result: 'SUCCESS' })
  await apiPost(request, headers, `/api/settlements/${settlements[0].deliveryId}/confirm`, { result: 'SUCCESS' })

  const rejectableOrderId = await createPendingRebalanceOrder(request, session.token, headers)
  await apiPost(request, headers, `/api/trade-orders/${rejectableOrderId}/reject`, {
    rejectReason: 'rejected by acceptance test',
  })

  const partialOrderId = await createSubmittedBuyOrder(request, session.token, 2_000)
  const partialOrder = await apiGet<{ items: Array<{ orderItemId: number; amount: number | string }> }>(
    request,
    headers,
    `/api/trade-orders/${partialOrderId}`,
  )
  const partialItem = partialOrder.items?.[0]
  expect(partialItem?.orderItemId, 'partial settlement should have an order item').toBeTruthy()
  const confirmedAmount = Math.max(0.01, Number(partialItem.amount || 2000) / 2)
  await apiPost(request, headers, '/api/trades/settlements/confirm', {
    orderId: partialOrderId,
    result: 'PARTIAL_SUCCESS',
    items: partialOrder.items.map((item, index) => index === 0
      ? {
          orderItemId: item.orderItemId,
          result: 'PARTIAL_SUCCESS',
          confirmedAmount,
          errorReason: 'simulated partial settlement failure',
        }
      : {
          orderItemId: item.orderItemId,
          result: 'FAILED',
          errorReason: 'simulated partial settlement failure',
        }),
  })

  const failedOrderId = await createSubmittedBuyOrder(request, session.token, 2_000)
  await apiPost(request, headers, '/api/trades/settlements/confirm', {
    orderId: failedOrderId,
    result: 'FAILED',
    errorReason: 'simulated settlement failure',
  })

  const consoleErrors = collectBlockingConsoleErrors(page)
  try {
    for (const route of [
      '/operation/rebalance',
      '/operation/rebalance/approval',
      `/operation/rebalance/${taskId}`,
      '/operation/trades',
      `/operation/trades/${orderId}`,
      '/operation/settlements',
      `/operation/settlements/${settlements[0].deliveryId}`,
      '/client/trades',
      '/client/positions',
      '/client/assets',
      '/client/cash-flows',
      '/client/messages',
    ]) {
      await page.goto(route, { waitUntil: 'domcontentloaded' })
      await expectAppReady(page)
      await expectCleanTradePage(page)
    }
    await expectNoBlockingErrors(consoleErrors)
  } finally {
    consoleErrors.dispose()
  }
})

async function apiPost<T = unknown>(request: APIRequestContext, headers: Record<string, string>, path: string, data: unknown) {
  const response = await request.post(`${API_BASE_URL}${path}`, { headers, data })
  expect(response.ok(), `${path} should be HTTP 2xx: ${response.status()}`).toBeTruthy()
  const payload = await response.json()
  expect(payload.success, payload.message || `${path} should succeed`).toBeTruthy()
  return payload.data as T
}

async function apiGet<T = unknown>(request: APIRequestContext, headers: Record<string, string>, path: string) {
  const response = await request.get(`${API_BASE_URL}${path}`, { headers })
  expect(response.ok(), `${path} should be HTTP 2xx: ${response.status()}`).toBeTruthy()
  const payload = await response.json()
  expect(payload.success, payload.message || `${path} should succeed`).toBeTruthy()
  return payload.data as T
}

async function createSubmittedBuyOrder(request: APIRequestContext, token: string, amount: number) {
  const runId = createRunId('E2E_TRADE_LIFECYCLE_BUY')
  const context = await prepareTradeContext(request, token, runId)
  return createBuyOrder(request, token, context, amount)
}

async function createPendingRebalanceOrder(
  request: APIRequestContext,
  token: string,
  headers: Record<string, string>,
) {
  const runId = createRunId('E2E_TRADE_LIFECYCLE_REJECT')
  const context = await prepareTradeContext(request, token, runId)
  const createPayload = await apiPost<{ taskId: number }>(request, headers, '/api/rebalance-tasks', {
    taskName: `Trade lifecycle reject ${Date.now()}`,
    productId: context.product.productId,
    triggerReason: 'Trade lifecycle reject task',
    sourceType: 'PRODUCT_REBALANCE',
  })
  const taskId = Number(createPayload.taskId)
  await apiPost(request, headers, `/api/rebalance-tasks/${taskId}/submit`, { reason: 'submit for reject check' })
  await apiPost(request, headers, `/api/rebalance-tasks/${taskId}/approve`, { reason: 'approval passed' })
  const orders = await apiPost<Array<{ orderId: number }>>(
    request,
    headers,
    `/api/rebalance-tasks/${taskId}/generate-orders`,
    {},
  )
  expect(orders[0]?.orderId, 'reject check should create a pending rebalance order').toBeTruthy()
  return orders[0].orderId
}

async function firstPage<T>(request: APIRequestContext, headers: Record<string, string>, path: string) {
  const response = await request.get(`${API_BASE_URL}${path}`, { headers })
  expect(response.ok(), `${path} should be HTTP 2xx: ${response.status()}`).toBeTruthy()
  const payload = await response.json()
  expect(payload.success, payload.message || `${path} should succeed`).toBeTruthy()
  return (payload.data?.records || payload.data || []) as T[]
}

async function expectCleanTradePage(page: { locator: (selector: string) => any }) {
  const text = await page.locator('body').innerText()
  expect(text).not.toMatch(/\b(DEMO|E2E|TEST|Playwright|mock|portfolio product|undefined|NaN|Infinity|null%)\b/i)
  expect(text).not.toMatch(/\b(REBALANCE|SUBMITTED|PARTIAL_CONFIRMED|INDEX)\b/)
}
