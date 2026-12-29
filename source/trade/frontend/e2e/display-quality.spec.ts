import { expect, test } from '@playwright/test'
import {
  API_BASE_URL,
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
  /portfolio product/i,
  /\bINDEX\b/,
  /\bDIVIDEND\b/,
  /\bSIGNED\b/,
]

let hasBackend = false

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

test('research and client visible pages hide dirty markers', async ({ page, request }) => {
  const loginResponse = await request.post(`${API_BASE_URL}/api/auth/login`, {
    data: {
      username: 'client_demo',
      password: 'client123456',
    },
  })
  expect(loginResponse.ok(), `client login request should be HTTP 2xx: ${loginResponse.status()}`).toBeTruthy()
  const payload = await loginResponse.json()
  const token = payload.data?.token
  expect(token, payload.message || 'client login should return token').toBeTruthy()

  await page.addInitScript((storedToken) => {
    window.localStorage.clear()
    window.sessionStorage.clear()
    window.localStorage.setItem('ra_token', storedToken)
  }, token)

  const routes = [
    '/client/home',
    '/funds',
    '/portfolios',
    '/client/messages',
    '/fund-companies',
    '/fund-managers',
    '/research-baskets',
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
