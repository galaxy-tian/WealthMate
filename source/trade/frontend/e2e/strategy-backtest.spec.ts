import { expect, test, type APIRequestContext, type Page } from '@playwright/test'
import {
  API_BASE_URL,
  apiHeaders,
  backendAvailable,
  collectBlockingConsoleErrors,
  expectAppReady,
  expectNoBlockingErrors,
  loginAsAdmin,
  loginByApi,
} from './helpers/auth'

let hasBackend = false
let createdBacktestId = 0

const dirtyPatterns = [
  /\bDEMO\b/i,
  /\bE2E\b/i,
  /\bTEST\b/i,
  /Playwright/i,
  /portfolio product/i,
  /\bmock\b/i,
  /\brandom\b/i,
  /\bSUCCESS\b/,
  /\bRUNNING\b/,
  /\bMONTHLY\b/,
  /\bINDEX\b/,
  /\bNaN\b/,
  /\bInfinity\b/,
  /undefined/i,
  /null%/i,
]

async function apiGet(request: APIRequestContext, token: string, path: string) {
  const response = await request.get(`${API_BASE_URL}${path}`, { headers: apiHeaders(token) })
  expect(response.ok(), `${path} should return HTTP 2xx`).toBeTruthy()
  const payload = await response.json()
  expect(payload.success, payload.message || `${path} should succeed`).toBeTruthy()
  return payload.data
}

async function apiPost(request: APIRequestContext, token: string, path: string, data?: unknown) {
  const response = await request.post(`${API_BASE_URL}${path}`, { headers: apiHeaders(token), data })
  expect(response.ok(), `${path} should return HTTP 2xx`).toBeTruthy()
  const payload = await response.json()
  expect(payload.success, payload.message || `${path} should succeed`).toBeTruthy()
  return payload.data
}

async function assertNoDirtyText(page: Page) {
  const text = await page.locator('body').innerText()
  for (const pattern of dirtyPatterns) {
    expect(text, `页面不应出现脏数据或原始枚举：${pattern}`).not.toMatch(pattern)
  }
}

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

test.describe.serial('strategy backtest second round', () => {
  test('seed data and backtest APIs satisfy persistence requirements', async ({ request }) => {
    const session = await loginByApi(request)
    const list = await apiGet(request, session.token, '/api/backtests?pageNo=1&pageSize=100')
    const records = list.records || []
    const success = records.filter((item: any) => item.status === 'SUCCESS')
    const waitingOrRunning = records.filter((item: any) => ['PENDING', 'RUNNING'].includes(item.status))
    const failed = records.filter((item: any) => item.status === 'FAILED')

    expect(success.length).toBeGreaterThanOrEqual(15)
    expect(waitingOrRunning.length).toBeGreaterThanOrEqual(2)
    expect(failed.length).toBeGreaterThanOrEqual(2)

    const sample = success[0]
    expect(sample.backtestId).toBeTruthy()
    const [nav, holdings, trades, assets, result] = await Promise.all([
      apiGet(request, session.token, `/api/backtests/${sample.backtestId}/nav`),
      apiGet(request, session.token, `/api/backtests/${sample.backtestId}/holdings`),
      apiGet(request, session.token, `/api/backtests/${sample.backtestId}/trades`),
      apiGet(request, session.token, `/api/backtests/${sample.backtestId}/asset-allocation`),
      apiGet(request, session.token, `/api/backtests/${sample.backtestId}/result`),
    ])
    expect(nav.length).toBeGreaterThanOrEqual(180)
    expect(holdings.length).toBeGreaterThanOrEqual(12)
    expect(trades.length).toBeGreaterThanOrEqual(10)
    expect(assets.length).toBeGreaterThanOrEqual(12)
    expect(result.maxDrawdownStart).toBeTruthy()
    expect(result.maxDrawdownEnd).toBeTruthy()
    expect(result.sharpeRatio).not.toBeNull()
  })

  test('list, parameter validation, coverage check and creation flow work', async ({ page, request }) => {
    const consoleErrors = collectBlockingConsoleErrors(page)
    const session = await loginAsAdmin(page, request)
    const strategies = await apiGet(request, session.token, '/api/strategies?pageNo=1&pageSize=20')
    const strategy = (strategies.records || []).find((item: any) => item.strategyCode === 'ST2026001') || strategies.records?.[0]
    expect(strategy?.strategyId).toBeTruthy()

    await page.goto('/operation/strategy-backtests', { waitUntil: 'domcontentloaded' })
    await expect(page.getByText('策略回测任务').first()).toBeVisible()
    await expect(page.locator('.el-table__body-wrapper tbody tr').first()).toBeVisible()
    await assertNoDirtyText(page)

    const badDate = await request.post(`${API_BASE_URL}/api/strategies/${strategy.strategyId}/backtests`, {
      headers: apiHeaders(session.token),
      data: {
        backtestName: '日期校验回测',
        startDate: '2026-06-12',
        endDate: '2026-05-01',
        initialAmount: 1000000,
      },
    })
    if (badDate.ok()) {
      const payload = await badDate.json()
      expect(payload.success).toBeFalsy()
    } else {
      expect(badDate.status()).toBeGreaterThanOrEqual(400)
    }

    await page.goto(`/operation/strategies/${strategy.strategyId}/backtest`, { waitUntil: 'domcontentloaded' })
    await expect(page.getByText('回测参数').first()).toBeVisible()
    await page.getByRole('button', { name: '检查覆盖' }).click()
    await expect(page.getByTestId('coverage-check')).toContainText('通过')
    await assertNoDirtyText(page)

    await page.getByRole('button', { name: '创建回测' }).click()
    await expect(page).toHaveURL(/\/operation\/backtests\/\d+$/, { timeout: 60000 })
    createdBacktestId = Number(page.url().match(/\/backtests\/(\d+)$/)?.[1])
    expect(createdBacktestId).toBeGreaterThan(0)
    const status = await apiGet(request, session.token, `/api/backtests/${createdBacktestId}/status`)
    expect(status.status).toBe('SUCCESS')
    expect(status.progress).toBe(100)

    await expectNoBlockingErrors(consoleErrors)
    consoleErrors.dispose()
  })

  test('detail page renders nav chart, drawdown, metrics, holdings and trades', async ({ page, request }) => {
    const consoleErrors = collectBlockingConsoleErrors(page)
    const session = await loginAsAdmin(page, request)
    const backtestId = createdBacktestId || (await apiGet(request, session.token, '/api/backtests?pageNo=1&pageSize=1&status=SUCCESS')).records[0].backtestId

    await page.goto(`/operation/backtests/${backtestId}`, { waitUntil: 'domcontentloaded' })
    await expect(page.getByTestId('backtest-detail-page')).toBeVisible()
    await expect(page.getByTestId('metric-cards')).toContainText('累计收益')
    await expect(page.getByTestId('nav-chart').locator('canvas')).toBeVisible()
    await expect(page.getByTestId('drawdown-chart').locator('canvas')).toBeVisible()
    await expect(page.getByRole('tab', { name: '持仓快照' })).toBeVisible()
    await expect(page.getByTestId('holding-table')).toContainText('目标权重')
    await page.getByRole('tab', { name: '调仓交易' }).click()
    await expect(page.getByTestId('trade-table')).toContainText(/初始买入|调仓买入|调仓卖出/)
    await page.getByRole('tab', { name: '资产配置' }).click()
    await expect(page.getByTestId('asset-table')).toContainText('资产类别')
    await assertNoDirtyText(page)

    await expectNoBlockingErrors(consoleErrors)
    consoleErrors.dispose()
  })

  test('report and compare pages render persisted results without dirty text', async ({ page, request }) => {
    const consoleErrors = collectBlockingConsoleErrors(page)
    const session = await loginAsAdmin(page, request)
    const list = await apiGet(request, session.token, '/api/backtests?pageNo=1&pageSize=3&status=SUCCESS')
    const ids = list.records.map((item: any) => item.backtestId)
    expect(ids.length).toBeGreaterThanOrEqual(2)
    const backtestId = createdBacktestId || ids[0]

    await page.goto(`/operation/backtests/${backtestId}/report`, { waitUntil: 'domcontentloaded' })
    await expect(page.getByTestId('backtest-report-page')).toBeVisible()
    await expect(page.getByTestId('report-disclaimer')).toContainText('本回测结果基于历史数据和本地模拟规则，不代表未来收益。')
    await expect(page.locator('canvas')).toBeVisible()
    await assertNoDirtyText(page)

    const compare = await apiPost(request, session.token, '/api/backtests/compare', { backtestIds: ids.slice(0, 3) })
    expect(compare.navSeries.length).toBeGreaterThanOrEqual(2)

    await page.goto('/operation/backtests/compare', { waitUntil: 'domcontentloaded' })
    await expect(page.getByTestId('backtest-compare-page')).toBeVisible()
    await expect(page.getByTestId('compare-chart').locator('canvas')).toBeVisible()
    await expect(page.getByTestId('compare-table')).toContainText('指标对比')
    await assertNoDirtyText(page)

    await expectNoBlockingErrors(consoleErrors)
    consoleErrors.dispose()
  })
})
