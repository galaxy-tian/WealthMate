import { expect, test } from '@playwright/test'
import {
  API_BASE_URL,
  backendAvailable,
  collectBlockingConsoleErrors,
  expectAppReady,
  expectNoBlockingErrors,
  loginAsAdmin,
} from './helpers/auth'
import { cleanupE2ETestData } from './helpers/cleanup'
import { createRunId } from './helpers/testData'
import {
  createBuyOrder,
  getPositions,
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

test('operation trade page confirms delivery through UI and backend state refreshes', async ({ page, request }) => {
  const session = await loginAsAdmin(page, request)
  const runId = createRunId('E2E_SETTLE')
  const context = await prepareTradeContext(request, session.token, runId)
  const buyOrderId = await createBuyOrder(request, session.token, context, 2000)
  const buyOrder = await getTradeOrder(request, session.token, buyOrderId)
  const consoleErrors = collectBlockingConsoleErrors(page)

  try {
    await page.goto('/operation/trades', { waitUntil: 'domcontentloaded' })
    await expectAppReady(page)
    await page.locator('input[placeholder="按订单号筛选"]').fill(buyOrder.orderNo || '')
    await page.getByRole('button', { name: '查询' }).click()

    const rowKey = buyOrder.orderNo || context.product.productName
    const productRow = page.locator('.el-table__body tbody tr').filter({ hasText: rowKey }).first()
    await expect(productRow).toBeVisible()
    await productRow.getByRole('button', { name: '查看交割' }).click()

    const confirmResponsePromise = page.waitForResponse((response) =>
      response.url().includes('/api/delivery-orders/mock-confirm') && response.request().method() === 'POST',
    )
    const confirmButton = page.getByRole('button', { name: '交割确认' })
    await expect(confirmButton).toBeEnabled()
    await confirmButton.click()
    const confirmResponse = await confirmResponsePromise
    expect(confirmResponse.ok(), 'UI delivery confirmation should call backend successfully').toBeTruthy()

    await expect.poll(async () => {
      return (await getTradeOrder(request, session.token, buyOrderId)).status
    }, { message: 'UI delivery confirmation should confirm the buy order' }).toBe('CONFIRMED')

    const positions = await getPositions(request, session.token, context.wealthAccountId)
    expect(positions.length, 'UI settlement should create positions').toBeGreaterThan(0)

    const duplicateResponse = await request.post(`${API_BASE_URL}/api/delivery-orders/mock-confirm`, {
      headers: { Authorization: `Bearer ${session.token}` },
      data: { orderId: buyOrderId, result: 'SUCCESS' },
    })
    expect(duplicateResponse.ok(), 'duplicate SUCCESS confirmation should be idempotent').toBeTruthy()

    await expectNoBlockingErrors(consoleErrors)
    const cleanup = await cleanupE2ETestData(request, session.token, runId)
    test.info().annotations.push({ type: 'cleanup', description: `${cleanup.retained.length} E2E records retained safely` })
  } finally {
    consoleErrors.dispose()
  }
})
