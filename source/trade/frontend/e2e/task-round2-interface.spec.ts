import { expect, test, type Page } from '@playwright/test'
import { mkdir } from 'node:fs/promises'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import {
  backendAvailable,
  collectBlockingConsoleErrors,
  expectAppReady,
  expectNoBlockingErrors,
  loginAsAdmin,
} from './helpers/auth'

const __filename = fileURLToPath(import.meta.url)
const __dirname = path.dirname(__filename)
const fixedScreenshotDir = path.resolve(__dirname, '../../wrong-interface/fixed')

let hasBackend = false

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
  await mkdir(fixedScreenshotDir, { recursive: true })
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

test('第二轮界面结构、中文化与导航验收', async ({ page, request }) => {
  test.setTimeout(180_000)
  await page.setViewportSize({ width: 1600, height: 900 })
  const consoleErrors = collectBlockingConsoleErrors(page)

  try {
    await loginAsAdmin(page, request)

    await visit(page, '/style-factors')
    await expect(page.locator('body')).not.toContainText(/STYLE_[A-Z_]+/)
    await screenshot(page, '10-风格因子删除英文编码.png')

    await visit(page, '/operation/strategy-rebalance')
    await expect(page.locator('body')).not.toContainText('策略选择与规则检查')
    await expect(page.locator('body')).not.toContainText(/当前策略：/)
    await expectHorizontalRow(page, [
      page.locator('.strategy-selector'),
      page.getByRole('button', { name: '组合产品实时持仓' }),
      page.getByRole('button', { name: '规则检查' }),
      page.getByRole('button', { name: '创建任务' }),
    ], 'strategy rebalance action bar')
    await screenshot(page, '11-策略再平衡水平布局.png')

    await visit(page, '/operation/strategies/1/monitor')
    await expectActiveMenu(page, '策略监控')
    await expectHeaderActionsInline(page, 'strategy-monitor-detail-page')
    await screenshot(page, '12-策略监控水平布局.png')

    await visit(page, '/operation/strategies')
    await expectOperationMenu(page, ['策略再平衡', '再平衡任务', '策略监控', '策略列表', '策略回测', '回测对比'])
    await expectOperationMenuNot(page, ['创建策略', '策略详情', '成分基金管理', '新建组合产品'])
    await screenshot(page, '13-策略导航结构调整.png')
    await expect(page.locator('.operation-page-title')).toHaveCount(0)
    await expect(page.locator('.strategy-toolbar h2')).toHaveText('策略列表')
    await screenshot(page, '14-策略列表重复标题修复.png')

    await expectStrategyChildNavigation(page)

    await visit(page, '/operation/strategy-backtests')
    await expect(page.locator('.operation-page-title')).toHaveCount(0)
    await expect(page.getByText('策略回测任务').first()).toBeVisible()
    await screenshot(page, '15-策略回测重复标题修复.png')

    await visit(page, '/operation/backtests/compare')
    await expect(page.locator('.operation-page-title')).toHaveCount(0)
    await expect(page.getByText('回测对比').first()).toBeVisible()
    await screenshot(page, '16-回测对比重复标题修复.png')

    await visit(page, '/operation/settlements/1223')
    await expectNoLeakedEnglish(page)
    await expect(page.locator('body')).toContainText('模拟交割失败')
    await screenshot(page, '17-交割失败原因中文化.png')

    await visit(page, '/operation/trade-errors/167')
    await expectNoLeakedEnglish(page)
    await expect(page.locator('body')).toContainText('模拟交割失败')
    await screenshot(page, '18-差错详情中文化.png')

    await visit(page, '/operation/products/38')
    await expect(page.getByText('资产配置分布')).toBeVisible()
    await expect(page.locator('.product-detail-side .base-chart').first()).toBeVisible()
    await screenshot(page, '19-产品资产配置图例移除.png')

    await visit(page, '/operation/products')
    await expectOperationMenu(page, ['组合产品列表', '审核上架', '信息披露'])
    await expectOperationMenuNot(page, ['新建组合产品'])
    await expect(page.getByRole('button', { name: '新建产品' })).toBeVisible()
    await screenshot(page, '20-组合产品导航结构调整.png')
    await expectProductCreateNavigation(page)

    await visit(page, '/operation/products/approvals')
    await expect(page.locator('.operation-page-title')).toHaveCount(0)
    await expect(page.getByText('审核 / 上架筛选')).toBeVisible()
    await screenshot(page, '21-审核上架重复标题修复.png')

    await visit(page, '/operation/products/disclosures')
    await expect(page.locator('.operation-page-title')).toHaveCount(0)
    await expect(page.getByText('信息披露筛选')).toBeVisible()
    await screenshot(page, '22-信息披露重复标题修复.png')

    await visit(page, '/operation/wealth-accounts/139')
    await expectNoLeakedEnglish(page)
    await expect(page.getByText('返回').first()).toBeVisible()
    await screenshot(page, '23-财富账户返回中文化.png')

    await visit(page, '/operation/strategy-warnings/47')
    await expectActiveMenu(page, '风险预警')
    await expectHeaderActionsInline(page, 'strategy-warning-detail-page')
    await screenshot(page, '24-风险预警详情水平布局.png')

    await expectNoDocumentOverflow(page, '1600px desktop')
    await expectNoBlockingErrors(consoleErrors)
  } finally {
    consoleErrors.dispose()
  }
})

async function visit(page: Page, route: string) {
  await page.goto(route, { waitUntil: 'domcontentloaded' })
  await expect(page, `${route} should not redirect to login`).not.toHaveURL(/\/login/)
  await expectAppReady(page)
  await page.waitForLoadState('networkidle').catch(() => undefined)
  await page.waitForTimeout(500)
  await expect
    .poll(async () => page.locator('.el-loading-mask').count(), { message: `${route} loading masks should be gone` })
    .toBe(0)
}

async function screenshot(page: Page, fileName: string) {
  await page.screenshot({ path: path.join(fixedScreenshotDir, fileName), fullPage: true })
}

async function expectOperationMenu(page: Page, labels: string[]) {
  const menu = page.locator('.operation-menu')
  for (const label of labels) {
    await expect(menu.getByText(label, { exact: true }), `operation menu should contain ${label}`).toBeVisible()
  }
}

async function expectOperationMenuNot(page: Page, labels: string[]) {
  const menu = page.locator('.operation-menu')
  for (const label of labels) {
    await expect(menu.getByText(label, { exact: true }), `operation menu should not contain ${label}`).toHaveCount(0)
  }
}

async function expectActiveMenu(page: Page, label: string) {
  await expect(page.locator('.operation-menu .el-menu-item.is-active'), `active operation menu should be ${label}`).toContainText(label)
}

async function expectNoLeakedEnglish(page: Page) {
  const text = await page.locator('body').innerText()
  expect(text).not.toMatch(/\bBack\b/)
  expect(text).not.toMatch(/\bNo Data\b/)
  expect(text).not.toMatch(/simulated settlement failure/i)
}

async function expectHorizontalRow(page: Page, locators: ReturnType<Page['locator']>[], label: string) {
  const boxes = []
  for (const locator of locators) {
    await expect(locator.first(), `${label} item should be visible`).toBeVisible()
    boxes.push(await locator.first().evaluate((node) => {
      const box = (node as HTMLElement).getBoundingClientRect()
      return { top: box.top, left: box.left, width: box.width, height: box.height }
    }))
  }
  const topValues = boxes.map((box) => Math.round(box.top))
  expect(Math.max(...topValues) - Math.min(...topValues), `${label} should stay on one row`).toBeLessThanOrEqual(8)
}

async function expectHeaderActionsInline(page: Page, testId: string) {
  const root = page.getByTestId(testId).locator('.header-card')
  await expect(root).toBeVisible()
  const cardBox = await root.boundingBox()
  expect(cardBox?.width || 0, `${testId} header should use card width`).toBeGreaterThan(900)
  const actionButtons = root.locator('.header-actions .el-button')
  await expect(actionButtons.first()).toBeVisible()
  const boxes = await actionButtons.evaluateAll((nodes) => nodes.map((node) => node.getBoundingClientRect()))
  expect(boxes.length, `${testId} should render action buttons`).toBeGreaterThanOrEqual(1)
  const topValues = boxes.map((box) => Math.round(box.top))
  expect(Math.max(...topValues) - Math.min(...topValues), `${testId} action buttons should be inline`).toBeLessThanOrEqual(8)
}

async function expectStrategyChildNavigation(page: Page) {
  await visit(page, '/operation/strategies')

  await page.getByRole('button', { name: '创建策略' }).click()
  await expect(page).toHaveURL(/\/operation\/strategies\/create/)
  await expectActiveMenu(page, '策略列表')
  await page.reload({ waitUntil: 'domcontentloaded' })
  await expectAppReady(page)
  await expectActiveMenu(page, '策略列表')

  await visit(page, '/operation/strategies')
  await clickFirstTableButton(page, '详情')
  await expect(page).toHaveURL(/\/operation\/strategies\/\d+$/)
  await expectActiveMenu(page, '策略列表')
  await page.reload({ waitUntil: 'domcontentloaded' })
  await expectAppReady(page)
  await expectActiveMenu(page, '策略列表')

  await visit(page, '/operation/strategies')
  await clickFirstTableButton(page, '成分基金')
  await expect(page).toHaveURL(/\/operation\/strategies\/\d+\/funds/)
  await expectActiveMenu(page, '策略列表')
  await page.reload({ waitUntil: 'domcontentloaded' })
  await expectAppReady(page)
  await expectActiveMenu(page, '策略列表')
}

async function expectProductCreateNavigation(page: Page) {
  await page.getByRole('button', { name: '新建产品' }).click()
  await expect(page).toHaveURL(/\/operation\/products\/create/)
  await expectActiveMenu(page, '组合产品列表')
  await page.reload({ waitUntil: 'domcontentloaded' })
  await expectAppReady(page)
  await expectActiveMenu(page, '组合产品列表')
}

async function clickFirstTableButton(page: Page, name: string) {
  const buttons = page.locator('.el-table__body-wrapper').getByRole('button', { name })
  await expect(buttons.first(), `first table button ${name} should exist`).toBeVisible()
  await buttons.first().click()
}

async function expectNoDocumentOverflow(page: Page, label: string) {
  const overflow = await page.evaluate(() => {
    const root = document.documentElement
    return Math.max(document.body.scrollWidth, root.scrollWidth) - root.clientWidth
  })
  expect(overflow, `${label} should not create page-level horizontal overflow`).toBeLessThanOrEqual(4)
}
