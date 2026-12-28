import { expect, test } from '@playwright/test'
import { backendAvailable, collectBlockingConsoleErrors, expectAppReady, expectNoBlockingErrors } from './helpers/auth'

let hasBackend = false

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

test('admin can login from the login page', async ({ page }) => {
  const consoleErrors = collectBlockingConsoleErrors(page)
  await page.addInitScript(() => window.localStorage.clear())
  await page.goto('/login')
  const loginInputs = page.locator('.login-card .el-form input')
  await loginInputs.nth(0).fill('admin')
  await loginInputs.nth(1).fill('admin123')
  await page.getByRole('checkbox', { name: '我已阅读并同意' }).check()
  await page.locator('.login-button').click()

  await expect(page).toHaveURL(/\/dashboard/)
  await expect.poll(() => page.evaluate(() => window.localStorage.getItem('ra_token'))).toBeTruthy()
  await expectAppReady(page)
  await expectNoBlockingErrors(consoleErrors)
  consoleErrors.dispose()
})

test('client demo can login from the login page and enters client home', async ({ page }) => {
  const consoleErrors = collectBlockingConsoleErrors(page)
  await page.addInitScript(() => window.localStorage.clear())
  await page.goto('/login')
  const loginInputs = page.locator('.login-card .el-form input')
  await loginInputs.nth(0).fill('client_demo')
  await loginInputs.nth(1).fill('client123456')
  await page.getByRole('checkbox', { name: '我已阅读并同意' }).check()
  await page.locator('.login-button').click()

  await expect(page).toHaveURL(/\/client\/home/)
  await expect.poll(() => page.evaluate(() => window.localStorage.getItem('ra_token'))).toBeTruthy()
  await expectAppReady(page)
  await expectNoBlockingErrors(consoleErrors)
  consoleErrors.dispose()
})

test('login failure stays on login page and does not store token', async ({ page }) => {
  await page.addInitScript(() => window.localStorage.clear())
  await page.goto('/login')
  const loginInputs = page.locator('.login-card .el-form input')
  await loginInputs.nth(0).fill('admin')
  await loginInputs.nth(1).fill('wrong-password')

  const loginResponse = page.waitForResponse((response) => response.url().includes('/api/auth/login'))
  await page.getByRole('checkbox', { name: '我已阅读并同意' }).check()
  await page.locator('.login-button').click()
  await loginResponse

  await expect(page).toHaveURL(/\/login/)
  await expect.poll(() => page.evaluate(() => window.localStorage.getItem('ra_token'))).toBeNull()
})
