import { expect, test, type APIRequestContext, type Page } from '@playwright/test'
import {
  API_BASE_URL,
  apiHeaders,
  backendAvailable,
  collectBlockingConsoleErrors,
  expectAppReady,
  expectNoBlockingErrors,
} from './helpers/auth'

const blockedTextPatterns = [
  /\bDEMO_?/i,
  /\bE2E_?/i,
  /\bTEST_?/i,
  /Playwright/i,
  /\bmock\b/i,
  /portfolio product/i,
  /\bMONTHLY_REPORT\b/,
  /\bPUBLISHED\b/,
  /\bPRODUCT_HOLDERS\b/,
  /undefined/i,
  /NaN/,
  /Infinity/,
  /null%/i,
]

let hasBackend = false

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

async function loginClient(page: Page, request: APIRequestContext) {
  const response = await request.post(`${API_BASE_URL}/api/auth/login`, {
    data: { username: 'client_demo', password: 'client123456' },
  })
  expect(response.ok(), `client login should be HTTP 2xx: ${response.status()}`).toBeTruthy()
  const payload = await response.json()
  const token = payload.data?.token
  expect(token, payload.message || 'client login should return token').toBeTruthy()
  await page.addInitScript((storedToken) => {
    window.localStorage.clear()
    window.sessionStorage.clear()
    window.localStorage.setItem('ra_token', storedToken)
  }, token)
  return token as string
}

async function cleanPage(page: Page, route: string) {
  const text = await page.locator('body').innerText()
  for (const pattern of blockedTextPatterns) {
    expect(text, `${route} should not contain ${pattern}`).not.toMatch(pattern)
  }
}

test('client disclosure center and investment reports work end to end', async ({ page, request }) => {
  test.setTimeout(180_000)
  const consoleErrors = collectBlockingConsoleErrors(page)
  const token = await loginClient(page, request)
  const headers = apiHeaders(token)

  const disclosureList = await request.get(`${API_BASE_URL}/api/client/disclosures?pageNo=1&pageSize=60`, { headers })
  expect(disclosureList.ok()).toBeTruthy()
  const disclosurePayload = await disclosureList.json()
  expect(disclosurePayload.data?.total).toBeGreaterThanOrEqual(40)
  const disclosure = disclosurePayload.data.records[0]
  expect(disclosure.disclosureId).toBeTruthy()

  const riskFilter = await request.get(`${API_BASE_URL}/api/client/disclosures?pageNo=1&pageSize=10&disclosureType=RISK_NOTICE`, { headers })
  const riskPayload = await riskFilter.json()
  expect(riskPayload.data.records.length).toBeGreaterThan(0)
  expect(riskPayload.data.records[0].disclosureTypeLabel).toBe('风险提示')

  await page.goto('/client/disclosures', { waitUntil: 'domcontentloaded' })
  await expect(page.getByRole('heading', { name: '信息披露' })).toBeVisible()
  await expect(page.getByText('全部披露')).toBeVisible()
  await cleanPage(page, '/client/disclosures')

  await page.goto(`/client/disclosures/${disclosure.disclosureId}`, { waitUntil: 'domcontentloaded' })
  await expect(page.getByText('披露正文')).toBeVisible()
  await expect(page.getByText('风险提示').or(page.getByText('产品公告')).or(page.getByText('月度报告')).first()).toBeVisible()
  await cleanPage(page, `/client/disclosures/${disclosure.disclosureId}`)

  const readFilter = await request.get(`${API_BASE_URL}/api/client/disclosures?pageNo=1&pageSize=20&readStatus=READ`, { headers })
  const readPayload = await readFilter.json()
  expect(readPayload.data.records.some((item: { disclosureId: number }) => item.disclosureId === disclosure.disclosureId)).toBeTruthy()

  await request.post(`${API_BASE_URL}/api/client/disclosures/mark-all-read`, { headers })
  const unreadResponse = await request.get(`${API_BASE_URL}/api/client/disclosures/unread-count`, { headers })
  const unreadPayload = await unreadResponse.json()
  expect(unreadPayload.data.count).toBe(0)

  await page.goto(`/portfolios/${disclosure.productId}`, { waitUntil: 'domcontentloaded' })
  await expect(page.getByText('最新披露')).toBeVisible()
  await cleanPage(page, `/portfolios/${disclosure.productId}`)

  const reports = await request.get(`${API_BASE_URL}/api/client/reports?pageNo=1&pageSize=30`, { headers })
  expect(reports.ok()).toBeTruthy()
  const reportPayload = await reports.json()
  expect(reportPayload.data.records.filter((item: { reportTypeLabel: string }) => item.reportTypeLabel === '月度报告').length).toBeGreaterThanOrEqual(12)
  expect(reportPayload.data.records.filter((item: { reportTypeLabel: string }) => item.reportTypeLabel === '季度报告').length).toBeGreaterThanOrEqual(4)
  const monthly = reportPayload.data.records.find((item: { reportTypeLabel: string }) => item.reportTypeLabel === '月度报告')
  const quarterly = reportPayload.data.records.find((item: { reportTypeLabel: string }) => item.reportTypeLabel === '季度报告')
  expect(monthly?.reportId).toBeTruthy()
  expect(quarterly?.reportId).toBeTruthy()

  await page.goto('/client/reports', { waitUntil: 'domcontentloaded' })
  await expect(page.getByRole('heading', { name: '投资报告' })).toBeVisible()
  await expect(page.getByText('报告总数')).toBeVisible()
  await cleanPage(page, '/client/reports')

  for (const report of [monthly, quarterly]) {
    await page.goto(`/client/reports/${report.reportId}`, { waitUntil: 'domcontentloaded' })
    await expect(page.getByText('资产变化曲线')).toBeVisible()
    await expect(page.getByText('持仓分析')).toBeVisible()
    await expect(page.getByText('资产配置变化')).toBeVisible()
    await expect(page.getByText('费用汇总')).toBeVisible()
    await expect(page.getByText('风险分析')).toBeVisible()
    await expect(page.getByText('投顾总结')).toBeVisible()
    await expect(page.locator('canvas').first()).toBeVisible()
    await cleanPage(page, `/client/reports/${report.reportId}`)
  }

  await page.goto('/client/positions', { waitUntil: 'domcontentloaded' })
  await expect(page.getByText('持仓相关披露')).toBeVisible()
  await cleanPage(page, '/client/positions')

  await page.goto('/client/messages', { waitUntil: 'domcontentloaded' })
  await expect(page.getByRole('tab', { name: '投顾报告' })).toBeVisible()
  await page.getByRole('tab', { name: '投顾报告' }).click()
  await page.locator('.message-item').first().click()
  await page.getByRole('button', { name: /查看报告|查看详情/ }).click()
  await expect(page).toHaveURL(/\/client\/reports\/\d+/)
  await expectAppReady(page)
  await cleanPage(page, '/client/messages')

  await expectNoBlockingErrors(consoleErrors)
  consoleErrors.dispose()
})
