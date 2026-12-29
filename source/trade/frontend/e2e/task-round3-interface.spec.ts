import { expect, test, type Locator, type Page } from '@playwright/test'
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

const blockedFactorCodes = [
  'DRAWDOWN_RECOVERY_DAYS',
  'RETURN_STABILITY',
  'NAV_HIGH_RATIO',
  'POSITIVE_RETURN_MONTHS',
  'MANAGER_CHANGE_COUNT',
  'MANAGER_TENURE',
  'TURNOVER_RATE',
  'INDUSTRY_CONCENTRATION',
  'TOP10_HOLD_CONCENTRATION',
  'CASH_RATIO',
  'BOND_POSITION',
  'STOCK_POSITION',
]

let hasBackend = false

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
  await mkdir(fixedScreenshotDir, { recursive: true })
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

test('第三轮界面精简、中文化与横向布局验收', async ({ page, request }) => {
  test.setTimeout(180_000)
  await page.setViewportSize({ width: 1600, height: 900 })
  const consoleErrors = collectBlockingConsoleErrors(page)

  try {
    await loginAsAdmin(page, request)

    await visit(page, '/product-compare')
    await expect(page.locator('.page-heading')).toHaveCount(0)
    await expect(page.locator('.client-page__title-row h1')).toHaveText('基金 / 组合对比')
    await expect(page.getByRole('button', { name: '清空对比' })).toBeVisible()
    await expect(page.getByRole('button', { name: '添加产品' }).first()).toBeVisible()
    await expect(page.getByRole('button', { name: '生成对比报告' })).toBeVisible()
    await screenshot(page, '25-产品对比重复标题删除.png')

    await visit(page, '/factor-trees')
    await expect(page.locator('body')).not.toContainText('内部编码')
    await expectNoBlockedFactorCodes(page)
    await expect(page.getByText('因子名称').first()).toBeVisible()
    const factorNode = page.locator('.factor-tree .tree-node-label').filter({ hasText: '因子' }).first()
    await expect(factorNode, 'factor tree should contain mounted factor nodes for display verification').toBeVisible()
    await factorNode.click()
    await expectNoBlockedFactorCodes(page)
    await page.getByRole('button', { name: '修改节点' }).click()
    await expect(page.locator('.el-dialog')).toBeVisible()
    await expectNoBlockedFactorCodes(page)
    await expectNoInternalCodeInputValues(page)
    await page.locator('.el-dialog').getByRole('button', { name: '取消' }).click()
    await screenshot(page, '26-因子树英文编码删除.png')

    await visit(page, '/operation/rebalance-tasks/91')
    await page.reload({ waitUntil: 'domcontentloaded' })
    await waitReady(page, '/operation/rebalance-tasks/91')
    await expect(page.locator('.operation-page-title')).toHaveCount(0)
    await expectSummaryHeaderInline(page, 'rebalance-task-detail-page')
    await screenshot(page, '27-再平衡任务详情水平布局.png')

    await visit(page, '/operation/strategies')
    await expectStrategyActionsInline(page)
    await screenshot(page, '28-策略列表操作栏水平排列.png')

    await visit(page, '/operation/strategies/77/edit')
    await page.reload({ waitUntil: 'domcontentloaded' })
    await waitReady(page, '/operation/strategies/77/edit')
    await expect(page.locator('.operation-page-title')).toHaveCount(0)
    await expect(page.locator('.form-topbar h2')).toHaveText('编辑策略')
    await expect(page.locator('.form-topbar .page-back-heading').getByRole('button', { name: '返回' })).toBeVisible()
    await expect(page.getByRole('button', { name: '保存草稿' })).toBeVisible()
    await expect(page.getByRole('button', { name: '保存并启用' })).toBeVisible()
    await screenshot(page, '29-编辑策略重复标题删除.png')

    await visit(page, '/operation/rebalance/91')
    await page.reload({ waitUntil: 'domcontentloaded' })
    await waitReady(page, '/operation/rebalance/91')
    await expect(page.locator('.operation-page-title')).toHaveCount(0)
    await expectSummaryHeaderInline(page, 'rebalance-task-detail-page')
    await screenshot(page, '30-组合调仓详情水平布局.png')

    for (const route of [
      '/operation/strategies/new',
      '/operation/products/new',
      '/operation/products/38/edit',
      '/operation/products/38',
    ]) {
      await visit(page, route)
      await expect(page.locator('.operation-page-title'), `${route} should not show duplicate operation page title`).toHaveCount(0)
    }

    await expectNoDocumentOverflow(page, '1600px desktop')
    await expectNoBlockingErrors(consoleErrors)
  } finally {
    consoleErrors.dispose()
  }
})

async function visit(page: Page, route: string) {
  await page.goto(route, { waitUntil: 'domcontentloaded' })
  await waitReady(page, route)
}

async function waitReady(page: Page, route: string) {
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

async function expectNoBlockedFactorCodes(page: Page) {
  const text = await page.locator('body').innerText()
  for (const code of blockedFactorCodes) {
    expect(text, `/factor-trees should not show ${code}`).not.toContain(code)
  }
  expect(text, '/factor-trees should not show uppercase underscore factor code').not.toMatch(/\b[A-Z][A-Z0-9]+(?:_[A-Z0-9]+){1,}\b/)
}

async function expectNoInternalCodeInputValues(page: Page) {
  const values = await page.locator('input, textarea').evaluateAll((nodes) =>
    nodes.map((node) => (node as HTMLInputElement | HTMLTextAreaElement).value).filter(Boolean),
  )
  for (const value of values) {
    expect(value, 'input values should not expose uppercase underscore factor codes').not.toMatch(/\b[A-Z][A-Z0-9]+(?:_[A-Z0-9]+){1,}\b/)
  }
}

async function expectSummaryHeaderInline(page: Page, testId: string) {
  const card = page.getByTestId(testId).locator('.operation-summary-card')
  await expect(card).toBeVisible()
  const back = card.locator('.page-back-heading').getByRole('button', { name: '返回' })
  await expect(back).toBeVisible()
  await expect(card.locator('.header-actions').getByRole('button', { name: '返回' })).toHaveCount(0)
  // 可用操作随任务状态变化，检查实际展示的按钮与状态标签，而非要求所有动作同时可用。
  const centers = await card.locator('.header-actions :is(.el-tag, button):visible').evaluateAll(nodes => nodes.map(node => {
    const box = node.getBoundingClientRect()
    return box.top + box.height / 2
  }))
  expect(centers.length).toBeGreaterThan(0)
  expect(Math.max(...centers) - Math.min(...centers), '状态和操作按钮应在同一行').toBeLessThanOrEqual(4)
  const boxes = await card.evaluate((node) => {
    const cardBox = (node as HTMLElement).getBoundingClientRect()
    const mainBox = (node.querySelector('.operation-summary-card__main') as HTMLElement).getBoundingClientRect()
    const actionsBox = (node.querySelector('.operation-summary-card__actions') as HTMLElement).getBoundingClientRect()
    return {
      card: { width: cardBox.width },
      main: { left: mainBox.left, top: mainBox.top },
      actions: { left: actionsBox.left, top: actionsBox.top },
    }
  })
  expect(boxes.card.width, `${testId} summary should span card width`).toBeGreaterThan(900)
  expect(boxes.main.left, `${testId} main info should stay on left`).toBeLessThan(boxes.actions.left)
  expect(Math.abs(boxes.main.top - boxes.actions.top), `${testId} summary areas should be horizontally aligned`).toBeLessThanOrEqual(24)
}

async function expectButtonsInline(root: Locator, names: Array<string | RegExp>) {
  const boxes = []
  for (const name of names) {
    const button = root.getByRole('button', { name })
    await expect(button, `${name} button should be visible`).toBeVisible()
    boxes.push(await button.evaluate((node) => {
      const box = (node as HTMLElement).getBoundingClientRect()
      return { top: box.top, left: box.left, width: box.width, height: box.height }
    }))
  }
  const topValues = boxes.map((box) => Math.round(box.top))
  expect(Math.max(...topValues) - Math.min(...topValues), 'buttons should stay on one row').toBeLessThanOrEqual(8)
}

async function expectStrategyActionsInline(page: Page) {
  const actions = page.locator('.strategy-row-actions').first()
  await expect(actions).toBeVisible()
  await expectButtonsInline(actions, ['详情', '编辑', '成分基金', /停用|启用/])
}

async function expectNoDocumentOverflow(page: Page, label: string) {
  const overflow = await page.evaluate(() => {
    const root = document.documentElement
    return Math.max(document.body.scrollWidth, root.scrollWidth) - root.clientWidth
  })
  expect(overflow, `${label} should not create page-level horizontal overflow`).toBeLessThanOrEqual(4)
}
