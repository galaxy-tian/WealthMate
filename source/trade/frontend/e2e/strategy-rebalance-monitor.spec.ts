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
let sampleStrategyId = 0
let sampleTaskId = 0
let sampleWarningId = 0

const pageDirtyPatterns = [
  /\bDEMO\b/i,
  /\bE2E\b/i,
  /\bTEST\b/i,
  /Playwright/i,
  /\bmock\b/i,
  /portfolio product/i,
  /\bMANUAL\b/,
  /\bTHRESHOLD\b/,
  /\bTRIGGERED\b/,
  /\bPENDING\b/,
  /\bDRAWDOWN_LIMIT\b/,
  /\bCRITICAL\b/,
  /\bACKNOWLEDGED\b/,
  /\bOPEN\b/,
  /\bPROCESSING\b/,
  /\bRESOLVED\b/,
  /\bNaN\b/,
  /\bInfinity\b/,
  /undefined/i,
  /null%/i,
]

const manualReason = '\u9a8c\u6536\u89e6\u53d1\u7684\u624b\u5de5\u518d\u5e73\u8861\u68c0\u67e5'
const operatorName = '\u7b56\u7565\u8fd0\u8425\u7ecf\u7406'
const warningMessage = '\u7b56\u7565\u8d44\u4ea7\u504f\u79bb\u9700\u8981\u8fdb\u884c\u518d\u5e73\u8861\u590d\u6838'
const warningOpinion = '\u5df2\u590d\u6838\u9884\u8b66\u6307\u6807\u5e76\u5b8c\u6210\u5904\u7406\u8bb0\u5f55'

async function apiGet(request: APIRequestContext, token: string, path: string) {
  const response = await request.get(`${API_BASE_URL}${path}`, { headers: apiHeaders(token) })
  expect(response.ok(), `${path} should return HTTP 2xx: ${response.status()}`).toBeTruthy()
  const payload = await response.json()
  expect(payload.success, payload.message || `${path} should succeed`).toBeTruthy()
  return payload.data
}

async function apiPost(request: APIRequestContext, token: string, path: string, data?: unknown) {
  const response = await request.post(`${API_BASE_URL}${path}`, { headers: apiHeaders(token), data })
  expect(response.ok(), `${path} should return HTTP 2xx: ${response.status()}`).toBeTruthy()
  const payload = await response.json()
  expect(payload.success, payload.message || `${path} should succeed`).toBeTruthy()
  return payload.data
}

async function apiPut(request: APIRequestContext, token: string, path: string, data: unknown) {
  const response = await request.put(`${API_BASE_URL}${path}`, { headers: apiHeaders(token), data })
  expect(response.ok(), `${path} should return HTTP 2xx: ${response.status()}`).toBeTruthy()
  const payload = await response.json()
  expect(payload.success, payload.message || `${path} should succeed`).toBeTruthy()
  return payload.data
}

async function apiDelete(request: APIRequestContext, token: string, path: string) {
  const response = await request.delete(`${API_BASE_URL}${path}`, { headers: apiHeaders(token) })
  expect(response.ok(), `${path} should return HTTP 2xx: ${response.status()}`).toBeTruthy()
  const payload = await response.json()
  expect(payload.success, payload.message || `${path} should succeed`).toBeTruthy()
  return payload.data
}

function numberOr(value: unknown, fallback: number) {
  const numberValue = Number(value)
  return Number.isFinite(numberValue) ? numberValue : fallback
}

async function chooseStrategy(request: APIRequestContext, token: string) {
  if (sampleStrategyId) return sampleStrategyId
  const strategies = await apiGet(request, token, '/api/strategies?pageNo=1&pageSize=50')
  const records = strategies.records || []
  const strategy = records.find((item: any) => item.strategyCode === 'ST2026001') || records[0]
  expect(strategy?.strategyId, 'strategy seed data should exist').toBeTruthy()
  sampleStrategyId = strategy.strategyId
  return sampleStrategyId
}

async function createRebalanceTask(request: APIRequestContext, token: string, strategyId: number) {
  const task = await apiPost(request, token, `/api/strategies/${strategyId}/rebalance-tasks`, {
    sourceType: 'MANUAL',
    triggerReason: manualReason,
    operatorName,
  })
  expect(task.taskId).toBeGreaterThan(0)
  expect(task.details?.length || 0).toBeGreaterThan(0)
  expect(task.comparisons?.length || 0).toBeGreaterThan(0)
  sampleTaskId = sampleTaskId || task.taskId
  return task
}

async function createWarning(request: APIRequestContext, token: string, strategyId: number) {
  const created = await apiPost(request, token, '/api/strategy-warnings', {
    strategyId,
    warningType: 'REBALANCE_REQUIRED',
    warningLevel: 'HIGH',
    warningMessage,
  })
  expect(created.warningId).toBeGreaterThan(0)
  sampleWarningId = sampleWarningId || created.warningId
  return created.warningId as number
}

async function assertNoDirtyText(page: Page) {
  const text = await page.locator('body').innerText()
  for (const pattern of pageDirtyPatterns) {
    expect(text, `page should not expose dirty text or raw enum ${pattern}`).not.toMatch(pattern)
  }
}

async function expectTableData(testId: string, page: Page) {
  await expect(page.getByTestId(testId).locator('.el-table__body-wrapper tbody tr').first()).toBeVisible({ timeout: 20_000 })
}

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

test.describe.serial('strategy rebalance and monitor third round', () => {
  test('rebalance, monitor and warning APIs persist usable data', async ({ request }) => {
    const session = await loginByApi(request)
    const strategyId = await chooseStrategy(request, session.token)

    const rule = await apiGet(request, session.token, `/api/strategies/${strategyId}/rebalance-rule`)
    expect(rule.rebalanceMode).toBeTruthy()
    await apiPut(request, session.token, `/api/strategies/${strategyId}/rebalance-rule`, {
      ruleName: rule.ruleName || '\u7b56\u7565\u518d\u5e73\u8861\u89c4\u5219',
      rebalanceMode: rule.rebalanceMode || 'HYBRID',
      threshold: numberOr(rule.threshold, 0.05),
      cycle: rule.cycle || 'MONTHLY',
      deviationThreshold: numberOr(rule.deviationThreshold, 0.05),
      singleFundThreshold: numberOr(rule.singleFundThreshold, 0.05),
      assetClassThreshold: numberOr(rule.assetClassThreshold, 0.08),
      minTradeAmount: numberOr(rule.minTradeAmount, 5000),
      minTradeRatio: numberOr(rule.minTradeRatio, 0.003),
      maxSingleFundWeight: numberOr(rule.maxSingleFundWeight, 0.35),
      maxCompanyConcentration: numberOr(rule.maxCompanyConcentration, 0.45),
      maxIndustryConcentration: numberOr(rule.maxIndustryConcentration, 0.6),
      cashReserveRatio: numberOr(rule.cashReserveRatio, 0.03),
      enabled: rule.enabled ?? true,
    })

    const current = await apiGet(request, session.token, `/api/strategies/${strategyId}/current-holdings`)
    expect(current.holdings?.length || 0).toBeGreaterThan(0)
    expect(current.assetAllocations?.length || 0).toBeGreaterThan(0)

    const deviation = await apiGet(request, session.token, `/api/strategies/${strategyId}/weight-deviation`)
    expect(deviation.fundDeviations?.length || 0).toBeGreaterThan(0)
    expect(deviation.assetDeviations?.length || 0).toBeGreaterThan(0)

    const check = await apiPost(request, session.token, `/api/strategies/${strategyId}/rebalance-check`, { manual: true })
    expect(check.triggerReasons?.length || 0).toBeGreaterThan(0)
    expect(check.suggestedAction).toBeTruthy()

    const suggestion = await apiPost(request, session.token, `/api/strategies/${strategyId}/rebalance-suggestion`, {
      totalAsset: current.totalAsset,
      availableCash: current.cashAmount,
      minTradeAmount: 1000,
    })
    expect(suggestion.trades?.length || 0).toBeGreaterThan(0)
    expect(suggestion.comparisons?.length || 0).toBeGreaterThan(0)

    const simulation = await apiPost(request, session.token, `/api/strategies/${strategyId}/rebalance-simulate`, {
      totalAsset: current.totalAsset,
      availableCash: current.cashAmount,
    })
    expect(simulation.afterHoldings?.length || 0).toBeGreaterThan(0)
    expect(simulation.validations?.length || 0).toBeGreaterThan(0)

    const confirmedTask = await createRebalanceTask(request, session.token, strategyId)
    await apiPost(request, session.token, `/api/rebalance-tasks/${confirmedTask.taskId}/confirm`, { operatorName })
    const rejectedTask = await createRebalanceTask(request, session.token, strategyId)
    await apiPost(request, session.token, `/api/rebalance-tasks/${rejectedTask.taskId}/reject`, { operatorName, reason: manualReason })
    const cancelledTask = await createRebalanceTask(request, session.token, strategyId)
    await apiPost(request, session.token, `/api/rebalance-tasks/${cancelledTask.taskId}/cancel`, { operatorName, reason: manualReason })

    const taskList = await apiGet(request, session.token, '/api/rebalance-tasks?pageNo=1&pageSize=50')
    expect(taskList.total).toBeGreaterThanOrEqual(15)
    expect((taskList.records || []).some((item: any) => item.taskId === confirmedTask.taskId)).toBeTruthy()
    const taskDetail = await apiGet(request, session.token, `/api/rebalance-tasks/${confirmedTask.taskId}`)
    expect(taskDetail.details?.length || 0).toBeGreaterThan(0)
    expect(taskDetail.comparisons?.length || 0).toBeGreaterThan(0)

    const summary = await apiGet(request, session.token, '/api/strategy-monitor/summary')
    expect(summary.monitoredStrategyCount).toBeGreaterThan(0)
    expect(summary.warningTrend?.length || 0).toBeGreaterThan(0)

    const monitor = await apiGet(request, session.token, `/api/strategies/${strategyId}/monitor`)
    expect(monitor.monitorRules?.length || 0).toBeGreaterThanOrEqual(4)
    expect(monitor.metricTrend?.length || 0).toBeGreaterThan(0)

    const rules = await apiGet(request, session.token, `/api/strategies/${strategyId}/monitor-rules`)
    const firstRule = rules[0]
    await apiPut(request, session.token, `/api/monitor-rules/${firstRule.ruleId}`, {
      ruleName: firstRule.ruleName,
      monitorType: firstRule.monitorType,
      warningLevel: firstRule.warningLevel,
      thresholdValue: numberOr(firstRule.thresholdValue, 0.05),
      comparisonOperator: firstRule.comparisonOperator,
      consecutiveDays: firstRule.consecutiveDays || 1,
      enabled: firstRule.enabled ?? true,
    })
    const createdRule = await apiPost(request, session.token, `/api/strategies/${strategyId}/monitor-rules`, {
      ruleName: '\u6536\u76ca\u56de\u843d\u590d\u6838\u89c4\u5219',
      monitorType: 'RETURN_DROP',
      warningLevel: 'MEDIUM',
      thresholdValue: 0.04,
      comparisonOperator: 'LT',
      consecutiveDays: 1,
      enabled: true,
    })
    await apiDelete(request, session.token, `/api/monitor-rules/${createdRule.ruleId}`)
    await apiPost(request, session.token, `/api/strategies/${strategyId}/monitor-check`)
    await apiPost(request, session.token, '/api/strategy-monitor/check-all')

    const warningId = await createWarning(request, session.token, strategyId)
    const warningList = await apiGet(request, session.token, '/api/strategy-warnings?pageNo=1&pageSize=50')
    expect(warningList.total).toBeGreaterThanOrEqual(30)
    await apiPost(request, session.token, `/api/strategy-warnings/${warningId}/acknowledge`, { operatorName })
    await apiPost(request, session.token, `/api/strategy-warnings/${warningId}/process`, { operatorName })
    await apiPost(request, session.token, `/api/strategy-warnings/${warningId}/resolve`, { operatorName, handleOpinion: warningOpinion })
    const warningDetail = await apiGet(request, session.token, `/api/strategy-warnings/${warningId}`)
    expect(warningDetail.handleLogs?.length || 0).toBeGreaterThanOrEqual(3)
    expect(warningDetail.warningStatus).toBe('RESOLVED')

    const trend = await apiGet(request, session.token, '/api/strategy-warnings/trend')
    const distribution = await apiGet(request, session.token, '/api/strategy-warnings/distribution')
    expect(trend.length).toBeGreaterThan(0)
    expect(distribution.length).toBeGreaterThan(0)
  })

  test('rebalance pages render rule, holdings, deviation, suggestion and comparison', async ({ page, request }) => {
    const consoleErrors = collectBlockingConsoleErrors(page)
    const session = await loginAsAdmin(page, request)
    const strategyId = await chooseStrategy(request, session.token)

    await page.goto(`/operation/strategies/${strategyId}/rebalance`, { waitUntil: 'domcontentloaded' })
    await expect(page.getByTestId('strategy-rebalance-page')).toBeVisible()
    await expect(page.getByTestId('rebalance-rule')).toBeVisible()
    await expectTableData('current-holdings', page)
    await expectTableData('weight-deviation', page)
    await expectTableData('rebalance-suggestion', page)
    await expectTableData('rebalance-comparison', page)
    await expect(page.locator('canvas').first()).toBeVisible()
    await assertNoDirtyText(page)

    await page.goto('/operation/strategy-rebalance', { waitUntil: 'domcontentloaded' })
    await expect(page.getByTestId('strategy-rebalance-page')).toBeVisible()
    await expectAppReady(page)
    await assertNoDirtyText(page)

    await expectNoBlockingErrors(consoleErrors)
    consoleErrors.dispose()
  })

  test('rebalance task list and detail pages render generated task data', async ({ page, request }) => {
    const consoleErrors = collectBlockingConsoleErrors(page)
    const session = await loginAsAdmin(page, request)
    const strategyId = await chooseStrategy(request, session.token)
    const task = sampleTaskId ? { taskId: sampleTaskId } : await createRebalanceTask(request, session.token, strategyId)

    await page.goto('/operation/rebalance-tasks', { waitUntil: 'domcontentloaded' })
    await expect(page.getByTestId('rebalance-task-list-page')).toBeVisible()
    await expect(page.locator('.el-table__body-wrapper tbody tr').first()).toBeVisible({ timeout: 20_000 })
    await assertNoDirtyText(page)

    await page.goto(`/operation/rebalance-tasks/${task.taskId}`, { waitUntil: 'domcontentloaded' })
    await expect(page.getByTestId('rebalance-task-detail-page')).toBeVisible()
    await expectTableData('rebalance-task-items', page)
    await expectTableData('rebalance-task-comparison', page)
    await expect(page.locator('canvas').first()).toBeVisible()
    await assertNoDirtyText(page)

    await expectNoBlockingErrors(consoleErrors)
    consoleErrors.dispose()
  })

  test('monitor dashboard and strategy monitor pages render metrics and rules', async ({ page, request }) => {
    const consoleErrors = collectBlockingConsoleErrors(page)
    const session = await loginAsAdmin(page, request)
    const strategyId = await chooseStrategy(request, session.token)

    await page.goto('/operation/strategy-monitor', { waitUntil: 'domcontentloaded' })
    await expect(page.getByTestId('strategy-monitor-page')).toBeVisible()
    await expect(page.locator('canvas').first()).toBeVisible()
    await expect(page.locator('.el-table__body-wrapper tbody tr').first()).toBeVisible({ timeout: 20_000 })
    await assertNoDirtyText(page)

    await page.goto(`/operation/strategies/${strategyId}/monitor`, { waitUntil: 'domcontentloaded' })
    await expect(page.getByTestId('strategy-monitor-detail-page')).toBeVisible()
    await expectTableData('monitor-rules', page)
    await expect(page.getByTestId('monitor-warnings')).toBeVisible()
    await expect(page.locator('canvas').first()).toBeVisible()
    await assertNoDirtyText(page)

    await expectNoBlockingErrors(consoleErrors)
    consoleErrors.dispose()
  })

  test('warning list and detail pages render trend, distribution and handle logs', async ({ page, request }) => {
    const consoleErrors = collectBlockingConsoleErrors(page)
    const session = await loginAsAdmin(page, request)
    const strategyId = await chooseStrategy(request, session.token)
    const warningId = sampleWarningId || await createWarning(request, session.token, strategyId)
    if (!sampleWarningId) {
      await apiPost(request, session.token, `/api/strategy-warnings/${warningId}/acknowledge`, { operatorName })
      await apiPost(request, session.token, `/api/strategy-warnings/${warningId}/process`, { operatorName })
      await apiPost(request, session.token, `/api/strategy-warnings/${warningId}/close`, { operatorName, handleOpinion: warningOpinion })
      sampleWarningId = warningId
    }

    await page.goto('/operation/strategy-warnings', { waitUntil: 'domcontentloaded' })
    await expect(page.getByTestId('strategy-warning-list-page')).toBeVisible()
    await expect(page.locator('canvas').first()).toBeVisible()
    await expect(page.locator('.el-table__body-wrapper tbody tr').first()).toBeVisible({ timeout: 20_000 })
    await assertNoDirtyText(page)

    await page.goto(`/operation/strategy-warnings/${warningId}`, { waitUntil: 'domcontentloaded' })
    await expect(page.getByTestId('strategy-warning-detail-page')).toBeVisible()
    await expect(page.getByTestId('warning-handle-logs')).toBeVisible()
    await expect(page.getByTestId('warning-handle-logs').locator('.el-timeline-item').first()).toBeVisible({ timeout: 20_000 })
    await assertNoDirtyText(page)

    await expectNoBlockingErrors(consoleErrors)
    consoleErrors.dispose()
  })
})
