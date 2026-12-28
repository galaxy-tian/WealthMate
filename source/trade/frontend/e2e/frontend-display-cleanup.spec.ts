import { expect, test, type APIRequestContext, type Page } from '@playwright/test'
import {
  API_BASE_URL,
  backendAvailable,
  collectBlockingConsoleErrors,
  expectAppReady,
  expectNoBlockingErrors,
  loginAsAdmin,
} from './helpers/auth'

const adminRoutes = [
  '/dashboard',
  '/product-compare',
  '/style-factors/8',
  '/operation/workbench',
  '/operation/rebalance/approval',
  '/operation/account-rebalance',
  '/operation/trades',
  '/operation/products/disclosures',
  '/operation/wealth-accounts',
]

const clientRoutes = ['/client/assets']

const blockedVisiblePatterns = [
  /业务数据[:：]?/,
  /页面统计[:：]?/,
  /数据来源[:：]?/,
  /真实接口/,
  /\/api\//i,
  /Dashboard \/ charts/i,
  /运营端真实接口优先/,
  /资产快照真实/,
  /\b(?:STYLE_QUALITY|MEDIUM_LOW|MEDIUM_HIGH|PARTIAL_CONFIRMED|ERROR_RETRY|ADVISORY_FEE|MONTHLY_REPORT|PRODUCT_HOLDERS)\b/,
  /\b(?:THRESHOLD|PERIODIC|HOLDING_DEVIATION|STRATEGY_REBALANCE|PRODUCT_REBALANCE|RISK_WARNING)\b/,
]

const dashboardRawPatterns = [/\bSTOCK\b/, /\bBOND\b/, /\bMIXED\b/, /\bINDEX\b/, /\bMEDIUM_LOW\b/, /\bMEDIUM_HIGH\b/, /\bPARTIAL_CONFIRMED\b/]

let hasBackend = false

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

test('指定页面不再显示来源标识、接口路径和原始业务枚举', async ({ page, request }) => {
  test.setTimeout(150_000)
  await page.setViewportSize({ width: 1600, height: 900 })

  await loginAsAdmin(page, request)
  for (const route of adminRoutes) {
    const consoleErrors = collectBlockingConsoleErrors(page)
    await visit(page, route)
    await expectCleanVisibleText(page, route)
    await expect(page.locator('.source-tag, .source-badge, [data-source]'), `${route} should not render source badges`).toHaveCount(0)
    await expectNoBlockingErrors(consoleErrors)
    consoleErrors.dispose()
  }

  const clientToken = await loginAsClient(page, request)
  await page.evaluate((token) => {
    window.localStorage.clear()
    window.sessionStorage.clear()
    window.localStorage.setItem('ra_token', token)
  }, clientToken)
  for (const route of clientRoutes) {
    const consoleErrors = collectBlockingConsoleErrors(page)
    await visit(page, route)
    await expectCleanVisibleText(page, route)
    await expectNoBlockingErrors(consoleErrors)
    consoleErrors.dispose()
  }
})

test('Dashboard 图表展示中文枚举并使用可渲染图表区域', async ({ page, request }) => {
  await page.setViewportSize({ width: 1600, height: 900 })
  await loginAsAdmin(page, request)
  await visit(page, '/dashboard')

  const bodyText = await page.locator('body').innerText()
  for (const pattern of dashboardRawPatterns) {
    expect(bodyText, `/dashboard should not show raw dashboard enum ${pattern}`).not.toMatch(pattern)
  }
  await expect(page.getByText('基金类型分布')).toBeVisible()
  await expect(page.getByText('产品风险等级')).toBeVisible()
  await expect(page.getByText('客户风险等级')).toBeVisible()
  await expect(page.getByText('交易状态分布')).toBeVisible()
  await expect(page.locator('.dashboard-page .base-chart').first()).toBeVisible()
  expect(await page.locator('.dashboard-page .base-chart').count(), 'dashboard should render chart containers').toBeGreaterThanOrEqual(4)
})

test('产品对比、资产中心和信息披露关键图表布局正常', async ({ page, request }) => {
  await page.setViewportSize({ width: 1600, height: 900 })
  await loginAsAdmin(page, request)

  await visit(page, '/product-compare')
  const aiCard = page.locator('.ai-card')
  await expect(aiCard).toBeVisible()
  const aiBox = await aiCard.boundingBox()
  expect(aiBox?.width || 0, 'AI comparison card should span a normal row').toBeGreaterThan(900)
  const aiTitleBox = await aiCard.getByText('AI 对比结论与建议').boundingBox()
  expect(aiTitleBox?.width || 0, 'AI title should be horizontal').toBeGreaterThan((aiTitleBox?.height || 1) * 3)
  await expectNoDocumentOverflow(page, '/product-compare')

  await visit(page, '/operation/products/disclosures')
  const sideCharts = page.locator('.disclosure-side .side-chart-grid .chart-card')
  await expect(sideCharts).toHaveCount(2)
  for (const box of await sideCharts.evaluateAll((nodes) => nodes.map((node) => node.getBoundingClientRect()))) {
    expect(box.width, 'disclosure side chart card should not be squeezed').toBeGreaterThan(420)
    expect(box.height, 'disclosure side chart card should reserve chart height').toBeGreaterThan(300)
  }

  const clientToken = await loginAsClient(page, request)
  await page.evaluate((token) => {
    window.localStorage.clear()
    window.sessionStorage.clear()
    window.localStorage.setItem('ra_token', token)
  }, clientToken)
  await visit(page, '/client/assets')
  const assetChart = page.locator('.chart-card').filter({ hasText: '资产分布' }).locator('.base-chart').first()
  await expect(assetChart).toBeVisible()
  const assetBox = await assetChart.boundingBox()
  expect(assetBox?.width || 0, 'asset donut should have enough width for center amount').toBeGreaterThan(300)
  expect(assetBox?.height || 0, 'asset donut should have enough height for center amount').toBeGreaterThanOrEqual(300)
})

test('操作列按钮保持水平排列', async ({ page, request }) => {
  await page.setViewportSize({ width: 1600, height: 900 })
  await loginAsAdmin(page, request)

  for (const route of ['/operation/account-rebalance', '/operation/trades', '/operation/wealth-accounts']) {
    await visit(page, route)
    const actions = page.locator('.table-actions').first()
    await expect(actions, `${route} should render table action container`).toBeVisible()
    const boxes = await actions.locator('.el-button').evaluateAll((nodes) => nodes.map((node) => node.getBoundingClientRect()))
    expect(boxes.length, `${route} should render action buttons`).toBeGreaterThanOrEqual(3)
    const topValues = boxes.map((box) => Math.round(box.top))
    expect(Math.max(...topValues) - Math.min(...topValues), `${route} action buttons should stay on one row`).toBeLessThanOrEqual(3)
    for (const box of boxes) {
      expect(box.width, `${route} action button text should not collapse vertically`).toBeGreaterThan(24)
    }
  }
})

test('核心页面在三档视口无异常横向滚动', async ({ page, request }) => {
  test.setTimeout(180_000)
  await loginAsAdmin(page, request)

  for (const size of [
    { width: 1920, height: 1080 },
    { width: 1600, height: 900 },
    { width: 1366, height: 768 },
  ]) {
    await page.setViewportSize(size)
    for (const route of adminRoutes) {
      await visit(page, route)
      await expectNoDocumentOverflow(page, `${route} @ ${size.width}`)
    }
  }
})

async function visit(page: Page, route: string) {
  await page.goto(route, { waitUntil: 'domcontentloaded' })
  await expect(page, `${route} should not redirect to login`).not.toHaveURL(/\/login/)
  await expectAppReady(page)
  await page.waitForLoadState('networkidle').catch(() => undefined)
  await page.waitForTimeout(300)
  await expect.poll(async () => page.locator('.el-loading-mask').count(), { message: `${route} loading masks should be gone` }).toBe(0)
}

async function expectCleanVisibleText(page: Page, route: string) {
  const text = await page.locator('body').innerText()
  for (const pattern of blockedVisiblePatterns) {
    expect(text, `${route} should not contain visible ${pattern}`).not.toMatch(pattern)
  }
}

async function expectNoDocumentOverflow(page: Page, route: string) {
  const overflow = await page.evaluate(() => {
    const root = document.documentElement
    return Math.max(document.body.scrollWidth, root.scrollWidth) - root.clientWidth
  })
  expect(overflow, `${route} should not create page-level horizontal overflow`).toBeLessThanOrEqual(4)
}

async function loginAsClient(page: Page, request: APIRequestContext) {
  const response = await request.post(`${API_BASE_URL}/api/auth/login`, {
    data: {
      username: 'client_demo',
      password: 'client123456',
    },
  })
  expect(response.ok(), `client login request should be HTTP 2xx: ${response.status()}`).toBeTruthy()
  const payload = await response.json()
  expect(payload.success, payload.message || 'client login should succeed').toBeTruthy()
  expect(payload.data?.token, 'client login should return token').toBeTruthy()
  return payload.data.token as string
}
