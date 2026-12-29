import { expect, test } from '@playwright/test'
import {
  backendAvailable,
  collectBlockingConsoleErrors,
  expectAppReady,
  expectNoBlockingErrors,
  loginAsAdmin,
} from './helpers/auth'

let hasBackend = false

const coreRoutes = [
  '/client/home',
  '/client/ai-advisor',
  '/client/reports',
  '/funds',
  '/fund-companies',
  '/fund-managers',
  '/research-baskets',
  '/factors',
  '/factors/import',
  '/factor-trees',
  '/derived-factors',
  '/style-factors',
  '/style-profiles',
  '/factor-calculations',
  '/factor-import-logs',
  '/portfolios',
  '/product-compare',
  '/dashboard',
  '/system/users',
  '/system/operation-logs',
  '/operation/workbench',
  '/operation/products',
  '/operation/products/approvals',
  '/operation/products/disclosures',
  '/operation/strategies',
  '/operation/strategies/create',
  '/operation/strategies/1',
  '/operation/strategies/1/funds',
  '/operation/strategies/1/backtest',
  '/operation/strategy-backtests',
  '/operation/backtests/compare',
  '/operation/rebalance/approval',
  '/operation/trades',
  '/operation/trade-errors',
]

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

for (const route of coreRoutes) {
  test(`route smoke: ${route}`, async ({ page, request }) => {
    const consoleErrors = collectBlockingConsoleErrors(page)
    await loginAsAdmin(page, request)
    await page.goto(route, { waitUntil: 'domcontentloaded' })

    await expect(page).not.toHaveURL(/\/login/)
    await expect(page.locator('#app')).toBeVisible()
    await expectAppReady(page)
    await expectNoBlockingErrors(consoleErrors)
    consoleErrors.dispose()
  })
}

test('legacy A1 behavior analytics entry is removed', async ({ page, request }) => {
  const consoleErrors = collectBlockingConsoleErrors(page)
  await loginAsAdmin(page, request)

  await page.goto('/dashboard', { waitUntil: 'domcontentloaded' })
  await expect(page.locator('.main-menu')).not.toContainText('A1 行为分析')
  await expect(page.locator('.main-menu')).not.toContainText('行为看板')
  await expect(page.locator('.main-menu')).not.toContainText('行为事件')
  await expect(page.locator('.main-menu')).not.toContainText('用户画像')
  await expect(page.locator('.main-menu')).not.toContainText('用户分群')

  await page.goto('/behavior/dashboard', { waitUntil: 'domcontentloaded' })
  await expect(page).toHaveURL(/\/dashboard$/)
  await expect(page.locator('#app')).toBeVisible()
  await expectAppReady(page)
  await expectNoBlockingErrors(consoleErrors)
  consoleErrors.dispose()
})
