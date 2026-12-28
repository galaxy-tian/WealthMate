import { expect, test } from '@playwright/test'
import {
  backendAvailable,
  collectBlockingConsoleErrors,
  expectAppReady,
  expectNoBlockingErrors,
  loginAsAdmin,
} from './helpers/auth'
import { cleanupE2ETestData } from './helpers/cleanup'
import { createRunId } from './helpers/testData'
import {
  confirmDelivery,
  createBuyOrder,
  createRedeemOrder,
  getPositions,
  getTradeOrder,
  getTransactionFlows,
  prepareTradeContext,
} from './helpers/tradeData'

let hasBackend = false

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

test('client buy and redeem flow creates real orders and settles positions', async ({ page, request }) => {
  const session = await loginAsAdmin(page, request)
  const runId = createRunId('E2E_TRADE')
  const consoleErrors = collectBlockingConsoleErrors(page)

  try {
    const context = await prepareTradeContext(request, session.token, runId)

    await page.goto(`/client/buy-confirm?productId=${context.product.productId}`, { waitUntil: 'domcontentloaded' })
    await expectAppReady(page)

    const buyOrderId = await createBuyOrder(request, session.token, context, 2000)
    await expect.poll(async () => {
      return (await getTradeOrder(request, session.token, buyOrderId)).status
    }, { message: 'buy order should be submitted through real backend' }).toBe('SUBMITTED')

    await page.goto(`/client/trades/${buyOrderId}`, { waitUntil: 'domcontentloaded' })
    await expectAppReady(page)

    await confirmDelivery(request, session.token, buyOrderId, 'SUCCESS', runId)
    await expect.poll(async () => {
      return (await getTradeOrder(request, session.token, buyOrderId)).status
    }, { message: 'buy order should become confirmed after settlement' }).toBe('CONFIRMED')

    const positionsAfterBuy = await getPositions(request, session.token, context.wealthAccountId)
    expect(positionsAfterBuy.length, 'buy settlement should create account positions').toBeGreaterThan(0)
    const marketValueAfterBuy = totalMarketValue(positionsAfterBuy)
    expect(marketValueAfterBuy, 'position market value should increase after buy settlement').toBeGreaterThan(0)

    const redeemOrderId = await createRedeemOrder(request, session.token, context, 500)
    await confirmDelivery(request, session.token, redeemOrderId, 'SUCCESS', runId)
    await expect.poll(async () => {
      return (await getTradeOrder(request, session.token, redeemOrderId)).status
    }, { message: 'redeem order should become confirmed after settlement' }).toBe('CONFIRMED')

    const positionsAfterRedeem = await getPositions(request, session.token, context.wealthAccountId)
    expect(totalMarketValue(positionsAfterRedeem), 'redeem settlement should not increase position value').toBeLessThanOrEqual(marketValueAfterBuy)
    const flows = await getTransactionFlows(request, session.token, context.wealthAccountId)
    expect(flows.length, 'buy/redeem flow should create transaction flow records').toBeGreaterThan(0)

    await page.goto(`/client/trades/${redeemOrderId}`, { waitUntil: 'domcontentloaded' })
    await expectAppReady(page)

    await page.goto('/client/trades', { waitUntil: 'domcontentloaded' })
    await expectAppReady(page)
    await expectNoBlockingErrors(consoleErrors)

    const cleanup = await cleanupE2ETestData(request, session.token, runId)
    test.info().annotations.push({ type: 'cleanup', description: `${cleanup.retained.length} E2E records retained safely` })
  } finally {
    consoleErrors.dispose()
  }
})

function totalMarketValue(positions: Array<{ marketValue?: number | string | null }>) {
  return positions.reduce((sum, position) => sum + Number(position.marketValue || 0), 0)
}
