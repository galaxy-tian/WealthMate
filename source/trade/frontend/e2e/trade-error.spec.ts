import { expect, test } from '@playwright/test'
import {
  API_BASE_URL,
  apiHeaders,
  backendAvailable,
  collectBlockingConsoleErrors,
  expectAppReady,
  expectNoBlockingErrors,
  loginAsAdmin,
} from './helpers/auth'
import { cleanupE2ETestData } from './helpers/cleanup'
import { createRunId } from './helpers/testData'
import {
  createReplacedErrorTask,
  getErrorTasksByOrder,
  prepareTradeContext,
} from './helpers/tradeData'

let hasBackend = false

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

test('trade error page resubmits a real replaced error task', async ({ page, request }) => {
  const session = await loginAsAdmin(page, request)
  const runId = createRunId('E2E_ERROR')
  const context = await prepareTradeContext(request, session.token, runId)
  const errorTask = await createReplacedErrorTask(request, session.token, context, runId)
  const errorTrade = await getErrorTradeForTask(request, session.token, errorTask)
  const consoleErrors = collectBlockingConsoleErrors(page)

  try {
    await page.goto(`/operation/trade-errors/${errorTrade.errorId}`, { waitUntil: 'domcontentloaded' })
    await expectAppReady(page)

    await expect(page.locator('body')).toContainText(errorTrade.errorNo || errorTask.errorTaskNo || String(errorTask.errorTaskId))

    const createRetryResponsePromise = page.waitForResponse((response) =>
      response.url().includes(`/api/error-trades/${errorTrade.errorId}/create-retry-order`) && response.request().method() === 'POST',
    )
    const createRetryButton = page.getByRole('button', { name: '生成补单' })
    await expect(createRetryButton).toBeEnabled()
    await createRetryButton.click()
    const createRetryResponse = await createRetryResponsePromise
    expect(createRetryResponse.ok(), 'create retry endpoint should return HTTP 2xx').toBeTruthy()
    const retryPayload = await createRetryResponse.json()
    expect(retryPayload.success, retryPayload.message || 'create retry API should succeed').toBeTruthy()
    expect(Number(retryPayload.data?.orderId), 'create retry should create a retry order').toBeGreaterThan(0)

    const resubmitResponsePromise = page.waitForResponse((response) =>
      response.url().includes(`/api/error-trades/${errorTrade.errorId}/resubmit`) && response.request().method() === 'POST',
    )
    const resubmitButton = page.getByRole('button', { name: '重新下发' })
    await expect(resubmitButton).toBeEnabled()
    await resubmitButton.click()
    const resubmitResponse = await resubmitResponsePromise
    expect(resubmitResponse.ok(), 'resubmit endpoint should return HTTP 2xx').toBeTruthy()
    const payload = await resubmitResponse.json()
    expect(payload.success, payload.message || 'resubmit API should succeed').toBeTruthy()
    expect(Number(payload.data?.orderId), 'resubmit should create a new retry order').toBeGreaterThan(0)

    await expect.poll(async () => {
      const tasks = await getErrorTasksByOrder(request, session.token, errorTask.originalOrderId)
      return tasks[0]?.status
    }, { message: 'error task should become RESUBMITTED after UI resubmit' }).toBe('RESUBMITTED')

    await expectNoBlockingErrors(consoleErrors)
    const cleanup = await cleanupE2ETestData(request, session.token, runId)
    test.info().annotations.push({ type: 'cleanup', description: `${cleanup.retained.length} E2E records retained safely` })
  } finally {
    consoleErrors.dispose()
  }
})

async function getErrorTradeForTask(request, token: string, errorTask: { originalOrderId: number }) {
  const response = await request.get(`${API_BASE_URL}/api/error-trades?handleStatus=REPLACEMENT_SELECTED&pageNo=1&pageSize=50`, {
    headers: apiHeaders(token),
  })
  expect(response.ok(), 'error trade search should return HTTP 2xx').toBeTruthy()
  const payload = await response.json()
  expect(payload.success, payload.message || 'error trade search should succeed').toBeTruthy()
  const record = payload.data?.records?.find((item) => Number(item.orderId) === Number(errorTask.originalOrderId))
  expect(record?.errorId, `error trade for order ${errorTask.originalOrderId} should be searchable`).toBeTruthy()
  return record
}
