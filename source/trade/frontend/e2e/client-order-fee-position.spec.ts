import { expect, test, type APIRequestContext, type Page } from '@playwright/test'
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
  /\bERROR_RETRY\b/,
  /\bPARTIAL_CONFIRMED\b/,
  /\bADVISORY_FEE\b/,
  /\bINDEX\b/,
  /undefined/i,
  /NaN/,
  /Infinity/,
  /null%/i,
]

let hasBackend = false

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

async function loginClient(page: Page, request: APIRequestContext) {
  const response = await request.post(`${API_BASE_URL}/api/auth/login`, {
    data: { username: 'client_demo', password: 'client123456' },
  })
  expect(response.ok(), `client login should be HTTP 2xx: ${response.status()}`).toBeTruthy()
  const payload = await response.json()
  const token = payload.data?.token
  expect(token, payload.message || 'client login should return token').toBeTruthy()
  await page.addInitScript((storedToken) => {
    window.localStorage.clear()
    window.sessionStorage.clear()
    window.localStorage.setItem('ra_token', storedToken)
  }, token)
  return token as string
}

async function expectCleanPage(page: Page, route: string) {
  await expectAppReady(page)
  const text = await page.locator('body').innerText()
  for (const pattern of blockedTextPatterns) {
    expect(text, `${route} should not contain ${pattern}`).not.toMatch(pattern)
  }
}

test('client orders, fees and position details are traceable and clean', async ({ page, request }) => {
  test.setTimeout(180_000)
  const consoleErrors = collectBlockingConsoleErrors(page)
  const token = await loginClient(page, request)
  const headers = apiHeaders(token)

  const ordersResponse = await request.get(`${API_BASE_URL}/api/client/orders?pageNo=1&pageSize=200`, { headers })
  expect(ordersResponse.ok()).toBeTruthy()
  const ordersPayload = await ordersResponse.json()
  expect(Number(ordersPayload.data?.total || 0)).toBeGreaterThanOrEqual(30)
  const orders = ordersPayload.data.records
  await expectClientOrderTotal(request, headers, 'BUY', 10)
  await expectClientOrderTotal(request, headers, 'REDEEM', 8)
  await expectClientOrderTotal(request, headers, 'REBALANCE', 6)
  await expectClientOrderTotal(request, headers, 'ERROR_RETRY', 3)
  await expectClientOrderStatusTotal(request, headers, 'PARTIAL_CONFIRMED', 1)
  await expectClientOrderStatusTotal(request, headers, 'FAILED', 1)

  const order = orders[0]
  const orderDetailResponse = await request.get(`${API_BASE_URL}/api/client/orders/${order.orderId}`, { headers })
  expect(orderDetailResponse.ok()).toBeTruthy()
  const orderDetailPayload = await orderDetailResponse.json()
  expect(orderDetailPayload.data.fundTrades.length).toBeGreaterThan(0)
  expect(orderDetailPayload.data.deliveries.length).toBeGreaterThan(0)
  expect(orderDetailPayload.data.timeline.length).toBeGreaterThanOrEqual(3)
  expect(orderDetailPayload.data.tradeOrder.tradeOrderNo).toBeTruthy()

  const orderFilterResponse = await request.get(`${API_BASE_URL}/api/client/orders?pageNo=1&pageSize=10&orderType=BUY`, { headers })
  const orderFilterPayload = await orderFilterResponse.json()
  expect(orderFilterPayload.data.records.every((item: { orderTypeLabel: string }) => item.orderTypeLabel === '买入')).toBeTruthy()

  const ignoredCustomerResponse = await request.get(`${API_BASE_URL}/api/client/orders?pageNo=1&pageSize=80&customerId=999999`, { headers })
  const ignoredCustomerPayload = await ignoredCustomerResponse.json()
  expect(Number(ignoredCustomerPayload.data?.total || 0)).toBe(Number(ordersPayload.data?.total || 0))

  const invalidOrderResponse = await request.get(`${API_BASE_URL}/api/client/orders/999999999`, { headers })
  const invalidOrderPayload = await invalidOrderResponse.json()
  expect(Boolean(invalidOrderPayload.success) && Boolean(invalidOrderPayload.data)).toBeFalsy()

  const feesResponse = await request.get(`${API_BASE_URL}/api/client/fees?pageNo=1&pageSize=80`, { headers })
  expect(feesResponse.ok()).toBeTruthy()
  const feesPayload = await feesResponse.json()
  expect(Number(feesPayload.data?.total || 0)).toBeGreaterThanOrEqual(30)
  expect(feesPayload.data.records.every((item: { feeTypeLabel: string; statusLabel: string; feeAmount: number }) => item.feeTypeLabel && item.statusLabel && Number(item.feeAmount) >= 0)).toBeTruthy()

  const feeSummaryResponse = await request.get(`${API_BASE_URL}/api/client/fees/summary`, { headers })
  expect(feeSummaryResponse.ok()).toBeTruthy()
  const feeSummaryPayload = await feeSummaryResponse.json()
  expect(feeSummaryPayload.data.trends.length).toBe(12)
  expect(feeSummaryPayload.data.typeAmounts.length).toBeGreaterThan(0)
  expect(feeSummaryPayload.data.productAmounts.length).toBeGreaterThan(0)

  const feeFilterResponse = await request.get(`${API_BASE_URL}/api/client/fees?pageNo=1&pageSize=20&feeType=ADVISORY_FEE`, { headers })
  const feeFilterPayload = await feeFilterResponse.json()
  expect(feeFilterPayload.data.records.every((item: { feeTypeLabel: string }) => item.feeTypeLabel === '投顾服务费')).toBeTruthy()

  const invalidFeeResponse = await request.get(`${API_BASE_URL}/api/client/fees/999999999`, { headers })
  const invalidFeePayload = await invalidFeeResponse.json()
  expect(Boolean(invalidFeePayload.success) && Boolean(invalidFeePayload.data)).toBeFalsy()

  const positionsResponse = await request.get(`${API_BASE_URL}/api/client/positions?pageNo=1&pageSize=20`, { headers })
  expect(positionsResponse.ok()).toBeTruthy()
  const positionsPayload = await positionsResponse.json()
  expect(Number(positionsPayload.data?.total || 0)).toBeGreaterThanOrEqual(3)
  const position = positionsPayload.data.records[0]
  const positionDetailResponse = await request.get(`${API_BASE_URL}/api/client/positions/${position.positionId}`, { headers })
  expect(positionDetailResponse.ok()).toBeTruthy()
  const positionDetailPayload = await positionDetailResponse.json()
  expect(positionDetailPayload.data.incomeTrend.length).toBeGreaterThanOrEqual(180)
  expect(positionDetailPayload.data.componentFunds.length).toBeGreaterThan(0)
  expect(positionDetailPayload.data.assetAllocation.length).toBeGreaterThan(0)
  expect(positionDetailPayload.data.historyTrades.length).toBeGreaterThan(0)
  expect(positionDetailPayload.data.fees.length).toBeGreaterThan(0)
  expect(positionDetailPayload.data.disclosureReport.latestDisclosure || positionDetailPayload.data.disclosureReport.latestMonthlyReport || positionDetailPayload.data.disclosureReport.latestQuarterlyReport).toBeTruthy()

  await page.goto('/client/orders', { waitUntil: 'domcontentloaded' })
  await expect(page.getByRole('heading', { name: '委托查询' })).toBeVisible()
  await expect(page.getByText(order.orderNo)).toBeVisible()
  await expectCleanPage(page, '/client/orders')

  await page.goto(`/client/orders/${order.orderId}`, { waitUntil: 'domcontentloaded' })
  await expect(page.getByRole('heading', { name: '委托详情' })).toBeVisible()
  await expect(page.getByText('基金交易明细')).toBeVisible()
  await expect(page.getByText('交割确认')).toBeVisible()
  await expect(page.getByText('时间线')).toBeVisible()
  await expectCleanPage(page, `/client/orders/${order.orderId}`)

  await page.goto('/client/fees', { waitUntil: 'domcontentloaded' })
  await expect(page.getByRole('heading', { name: '费用明细' })).toBeVisible()
  await expect(page.getByText('近 12 个月费用趋势')).toBeVisible()
  await expect(page.getByText('费用计算说明')).toHaveCount(0)
  await expect(page.locator('canvas').first()).toBeVisible()
  await expectCleanPage(page, '/client/fees')

  await page.goto('/client/positions', { waitUntil: 'domcontentloaded' })
  await expect(page.getByRole('heading', { name: '我的持仓' })).toBeVisible()
  await expect(page.getByText('持仓产品', { exact: true })).toBeVisible()
  await expect(page.getByText(position.productCode)).toBeVisible()
  await expectCleanPage(page, '/client/positions')

  await page.goto(`/client/positions/${position.positionId}`, { waitUntil: 'domcontentloaded' })
  await expect(page.getByRole('heading', { name: '持仓详情' })).toBeVisible()
  await expect(page.getByText('持仓收益走势')).toBeVisible()
  await expect(page.getByText('成分基金', { exact: true })).toBeVisible()
  await expect(page.getByText('大类资产配置', { exact: true })).toBeVisible()
  await expect(page.getByText('披露与报告', { exact: true })).toBeVisible()
  await expect(page.getByText('风险信息', { exact: true })).toBeVisible()
  await expect(page.locator('canvas').first()).toBeVisible()
  await expectCleanPage(page, `/client/positions/${position.positionId}`)

  await expectNoBlockingErrors(consoleErrors)
  consoleErrors.dispose()
})

async function expectClientOrderTotal(
  request: APIRequestContext,
  headers: Record<string, string>,
  orderType: string,
  minimum: number,
) {
  const response = await request.get(`${API_BASE_URL}/api/client/orders?pageNo=1&pageSize=1&orderType=${orderType}`, { headers })
  expect(response.ok()).toBeTruthy()
  const payload = await response.json()
  expect(Number(payload.data?.total || 0), `${orderType} orders should have enough traceable records`).toBeGreaterThanOrEqual(minimum)
}

async function expectClientOrderStatusTotal(
  request: APIRequestContext,
  headers: Record<string, string>,
  status: string,
  minimum: number,
) {
  const response = await request.get(`${API_BASE_URL}/api/client/orders?pageNo=1&pageSize=1&orderStatus=${status}`, { headers })
  expect(response.ok()).toBeTruthy()
  const payload = await response.json()
  expect(Number(payload.data?.total || 0), `${status} orders should exist`).toBeGreaterThanOrEqual(minimum)
}
