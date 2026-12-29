import { expect, test } from '@playwright/test'
import {
  API_BASE_URL,
  backendAvailable,
  collectBlockingConsoleErrors,
  expectAppReady,
  expectNoBlockingErrors,
} from './helpers/auth'

const baseRoutes = [
  '/client/home',
  '/funds',
  '/fund-companies',
  '/fund-managers',
  '/research-baskets',
  '/portfolios',
  '/client/trades',
  '/client/messages',
  '/product-compare',
  '/client/ai-advisor',
  '/client/assets',
  '/client/positions',
  '/client/income',
  '/client/cash-flows',
  '/client/profile',
]

const blockedTextPatterns = [
  /\bDEMO_?/i,
  /\bE2E_?/i,
  /\bTEST_?/i,
  /Playwright/i,
  /smoke test/i,
  /portfolio product/i,
  /example\.test/i,
  /random/i,
  /\bINDEX\b/,
  /\bDIVIDEND\b/,
  /\bSIGNED\b/,
  /\bCREATED\b/,
  /\bSUBMITTED\b/,
  /\bCONFIRMED\b/,
  /\bFAILED\b/,
  /\bERROR_RETRY\b/,
  /56DANGOA/,
  /13XCQRMT/,
  /DMK1R5/,
  /S5GLY8/,
  /7NUBMG/,
  /20260611134956DANGOA/,
  /20260611134713XCQRMT/,
  /RA20260611[0-9A-Z]*/i,
  /组合\s*(?:56DANGOA|13XCQRMT|DMK1R5|S5GLY8|7NUBMG)\b/,
  /\b[A-Z0-9]{6,}\s+portfolio\b/i,
]

let hasBackend = false

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

test('client visible pages do not expose dirty markers or raw enums', async ({ page, request }) => {
  test.setTimeout(120_000)

  const loginResponse = await request.post(`${API_BASE_URL}/api/auth/login`, {
    data: {
      username: 'client_demo',
      password: 'client123456',
    },
  })
  expect(loginResponse.ok(), `client login request should be HTTP 2xx: ${loginResponse.status()}`).toBeTruthy()
  const payload = await loginResponse.json()
  expect(payload.data?.token, payload.message || 'client login should return token').toBeTruthy()

  await page.addInitScript((token) => {
    window.localStorage.clear()
    window.sessionStorage.clear()
    window.localStorage.setItem('ra_token', token)
  }, payload.data.token)

  const portfolioResponse = await request.get(`${API_BASE_URL}/api/portfolio-products?pageNo=1&pageSize=1&status=LISTED`, {
    headers: { Authorization: `Bearer ${payload.data.token}` },
  })
  expect(portfolioResponse.ok(), `portfolio list request should be HTTP 2xx: ${portfolioResponse.status()}`).toBeTruthy()
  const portfolioPayload = await portfolioResponse.json()
  const productId = portfolioPayload.data?.records?.[0]?.productId
  expect(productId, 'display quality check should have at least one listed portfolio').toBeTruthy()

  const fundResponse = await request.get(`${API_BASE_URL}/api/funds?pageNo=1&pageSize=1`, {
    headers: { Authorization: `Bearer ${payload.data.token}` },
  })
  expect(fundResponse.ok(), `fund list request should be HTTP 2xx: ${fundResponse.status()}`).toBeTruthy()
  const fundPayload = await fundResponse.json()
  const fundId = fundPayload.data?.records?.[0]?.fundId
  expect(fundId, 'display quality check should have at least one fund').toBeTruthy()

  const companyResponse = await request.get(`${API_BASE_URL}/api/fund-companies?pageNo=1&pageSize=1`, {
    headers: { Authorization: `Bearer ${payload.data.token}` },
  })
  expect(companyResponse.ok(), `fund company request should be HTTP 2xx: ${companyResponse.status()}`).toBeTruthy()
  const companyPayload = await companyResponse.json()
  const companyId = companyPayload.data?.records?.[0]?.companyId
  expect(companyId, 'display quality check should have at least one fund company').toBeTruthy()

  const managerResponse = await request.get(`${API_BASE_URL}/api/fund-managers?pageNo=1&pageSize=1`, {
    headers: { Authorization: `Bearer ${payload.data.token}` },
  })
  expect(managerResponse.ok(), `fund manager request should be HTTP 2xx: ${managerResponse.status()}`).toBeTruthy()
  const managerPayload = await managerResponse.json()
  const managerId = managerPayload.data?.records?.[0]?.managerId
  expect(managerId, 'display quality check should have at least one fund manager').toBeTruthy()

  const basketResponse = await request.get(`${API_BASE_URL}/api/research-baskets?pageNo=1&pageSize=1`, {
    headers: { Authorization: `Bearer ${payload.data.token}` },
  })
  expect(basketResponse.ok(), `research basket request should be HTTP 2xx: ${basketResponse.status()}`).toBeTruthy()
  const basketPayload = await basketResponse.json()
  const basketId = basketPayload.data?.records?.[0]?.basketId
  expect(basketId, 'display quality check should have at least one research basket').toBeTruthy()

  const routes = [
    ...baseRoutes,
    `/funds/${fundId}`,
    `/fund-companies/${companyId}`,
    `/fund-managers/${managerId}`,
    `/research-baskets/${basketId}`,
    `/portfolios/${productId}`,
  ]

  for (const route of routes) {
    const consoleErrors = collectBlockingConsoleErrors(page)
    await page.goto(route, { waitUntil: 'domcontentloaded' })
    await expect(page).not.toHaveURL(/\/login/)
    await expectAppReady(page)
    const text = await page.locator('body').innerText()
    for (const pattern of blockedTextPatterns) {
      expect(text, `${route} should not contain ${pattern}`).not.toMatch(pattern)
    }
    await expectNoBlockingErrors(consoleErrors)
    consoleErrors.dispose()
  }
})
