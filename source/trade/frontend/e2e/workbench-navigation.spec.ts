import { expect, test } from '@playwright/test'
import {
  backendAvailable,
  collectBlockingConsoleErrors,
  expectAppReady,
  expectNoBlockingErrors,
  loginAsAdmin,
} from './helpers/auth'

let hasBackend = false

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

test('admin can switch between staff workspaces without unassigned client access', async ({ page, request }) => {
  const consoleErrors = collectBlockingConsoleErrors(page)
  await loginAsAdmin(page, request)
  await page.goto('/dashboard', { waitUntil: 'domcontentloaded' })
  await expectAppReady(page)
  await expect(page.getByText('研究分析工作台').first()).toBeVisible()
  await expect(page.getByText('智衡基金投顾', { exact: true }).first()).toBeVisible()
  const user = page.locator('.workspace-user .user-name')
  await expect(user).toBeVisible()
  const name = await user.innerText()

  await page.getByRole('button', { name: /工作台切换/ }).click()
  await expect(page.getByRole('menuitem', { name: /用户端/ })).toHaveCount(0)
  await page.getByRole('menuitem', { name: /运营管理工作台/ }).click()
  await expect(page).toHaveURL(/\/operation\/workbench/)
  await expect(page.getByText('运营管理工作台').first()).toBeVisible()
  await expect(page.getByText('智衡基金投顾', { exact: true }).first()).toBeVisible()

  await page.getByRole('button', { name: /工作台切换/ }).click()
  await page.getByRole('menuitem', { name: /研究分析工作台/ }).click()
  await expect(page).toHaveURL(/\/dashboard/)
  await expect(page.getByText('研究分析工作台').first()).toBeVisible()

  await expect(user).toHaveText(name)
  await page.locator('.workspace-user').click()
  await expect(page.getByRole('menuitem', { name: '系统管理' })).toBeVisible()
  await expect(page.getByRole('menuitem', { name: 'ADMIN' })).toHaveCount(0)
  await expectNoBlockingErrors(consoleErrors)
  consoleErrors.dispose()
})
