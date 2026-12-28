import { expect, test, type Page } from '@playwright/test'
import {
  backendAvailable,
  collectBlockingConsoleErrors,
  expectAppReady,
  expectNoBlockingErrors,
  loginByApi,
} from './helpers/auth'
import { createRunId } from './helpers/testData'
import {
  createBuyOrder,
  createReplacedErrorTask,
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

test('empty-permission non-admin user cannot trigger sensitive operation actions', async ({ page, request }) => {
  const session = await loginByApi(request)
  const runId = createRunId('E2E_NOPERM')
  const context = await prepareTradeContext(request, session.token, runId)
  const buyOrderId = await createBuyOrder(request, session.token, context, 2000)
  const buyOrder = await getTradeOrder(request, session.token, buyOrderId)
  const errorTask = await createReplacedErrorTask(request, session.token, context, runId)
  const sensitiveRequests: string[] = []
  const consoleErrors = collectBlockingConsoleErrors(page)

  await page.route('**/api/auth/user-info', async (route) => {
    await route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({
        success: true,
        code: 200,
        message: 'OK',
        data: {
          userId: 900001,
          username: `viewer_${runId.toLowerCase()}`,
          displayName: '只读观察员',
          roles: [],
          permissions: [],
          menus: [],
        },
      }),
    })
  })
  page.on('request', (req) => {
    const method = req.method()
    const url = req.url()
    if (
      method === 'POST' &&
      (
        url.includes('/api/product-approvals/decision') ||
        url.includes('/api/portfolio-products/') && (url.includes('/list') || url.includes('/suspend') || url.includes('/status')) ||
        url.includes('/api/product-disclosures/') && url.includes('/status') ||
        url.includes('/api/delivery-orders/mock-confirm') ||
        url.includes(`/api/error-tasks/${errorTask.errorTaskId}/resubmit`) ||
        url.includes('/api/error-trades/') && url.includes('/resubmit')
      )
    ) {
      sensitiveRequests.push(`${method} ${url}`)
    }
  })

  await page.goto('/login')
  await page.evaluate((token) => window.localStorage.setItem('ra_token', token), session.token)

  try {
    await page.goto('/operation/products/approvals', { waitUntil: 'domcontentloaded' })
    await expectAppReady(page)
    await assertButtonsAbsentOrDisabled(page, '.approval-actions button')

    await page.goto(`/operation/products/disclosures?productId=${context.product.productId}`, { waitUntil: 'domcontentloaded' })
    await expectAppReady(page)
    await assertButtonsAbsentOrDisabled(page, '.disclosure-actions button')

    await page.goto('/operation/trades', { waitUntil: 'domcontentloaded' })
    await expectAppReady(page)
    const tradeRow = page.locator('.el-table__body tbody tr').filter({ hasText: buyOrder.orderNo || context.product.productName }).first()
    if (await tradeRow.count()) {
      await tradeRow.locator('button').nth(0).click()
    }
    await assertButtonsAbsentOrDisabled(page, '.trade-drawer__actions button')
    await expect.poll(async () => sensitiveRequests.filter((url) => url.includes(`/mock-confirm`)).length).toBe(0)

    await page.goto('/operation/trade-errors', { waitUntil: 'domcontentloaded' })
    await expectAppReady(page)
    const errorRow = page.locator('.el-table__body tbody tr').filter({ hasText: errorTask.errorTaskNo || String(errorTask.errorTaskId) }).first()
    if (await errorRow.count()) {
      await assertButtonsAbsentOrDisabled(page, '.el-table__body tbody tr button')
    }
    await assertButtonsAbsentOrDisabled(page, '.error-actions button')

    expect(sensitiveRequests, 'empty-permission user should not trigger sensitive POST endpoints').toEqual([])
    await expectNoBlockingErrors(consoleErrors)
    test.info().annotations.push({
      type: 'permission-simulation',
      description: `Used real token with mocked non-admin user-info; buy order ${buyOrderId} remained unconfirmed by UI.`,
    })
  } finally {
    consoleErrors.dispose()
  }
})

async function assertButtonsAbsentOrDisabled(page: Page, selector: string) {
  await expect.poll(async () => {
    return page.locator(selector).evaluateAll((buttons) =>
      buttons.every((button) => (button as HTMLButtonElement).disabled),
    )
  }, { message: `${selector} should be absent or disabled` }).toBeTruthy()
}
