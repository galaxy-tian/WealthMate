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

const blockedTextPatterns = [
  /\bDEMO_?/i,
  /\bE2E_?/i,
  /\bTEST_?/i,
  /Playwright/i,
  /\bmock\b/i,
  /random/i,
  /\bPOSITIVE\b/,
  /\bNEGATIVE\b/,
  /\bNEUTRAL\b/,
  /\bZSCORE\b/,
  /\bMIN_MAX\b/,
  /\bPERCENTILE\b/,
  /\bEXCLUDE\b/,
  /\bMEDIAN\b/,
  /\bWINSORIZE\b/,
  /\bBASE\b/,
  /\bDERIVED\b/,
  /\bRUNNING\b/,
  /\bFAILED\b/,
]

let hasBackend = false

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

test('derived factor and style profile management uses persisted backend data', async ({ page, request }) => {
  test.setTimeout(180_000)

  const session = await loginAsAdmin(page, request)
  const headers = apiHeaders(session.token)

  const derivedPayload = await apiJson(request, '/api/derived-factors?pageNo=1&pageSize=20', headers)
  expect(derivedPayload.data?.total, 'derived factor seed count').toBeGreaterThanOrEqual(12)

  const stylePayload = await apiJson(request, '/api/style-factors?pageNo=1&pageSize=20', headers)
  expect(stylePayload.data?.total, 'style factor seed count').toBeGreaterThanOrEqual(5)

  const profilePayload = await apiJson(request, '/api/style-profiles?pageNo=1&pageSize=20', headers)
  expect(profilePayload.data?.total, 'style profile seed count').toBeGreaterThanOrEqual(50)
  const firstProfile = profilePayload.data.records[0]

  await assertCleanRoute(page, '/derived-factors')
  await expect(page.locator('main .el-table__body tbody tr').first()).toBeVisible()

  const uniqueFactor = await pickDerivedFactorIdentity(request, headers)
  await page.goto('/derived-factors/create', { waitUntil: 'domcontentloaded' })
  await expectAppReady(page)
  await expect(page.locator('.derived-create .actions button').nth(1)).toBeEnabled({ timeout: 15_000 })

  const basicInputs = page.locator('.derived-create .panel').first().locator('input')
  await basicInputs.nth(0).fill(uniqueFactor.code)
  await basicInputs.nth(1).fill(uniqueFactor.name)

  await expect(page.locator('.derived-create .el-table .el-select').first()).toBeVisible()
  await expect(page.locator('.derived-create .el-table .el-select').nth(2)).toBeVisible()

  const previewButton = page.locator('.derived-create .actions button').nth(1)
  const saveButton = page.locator('.derived-create .actions button').nth(2)
  const numberInputs = page.locator('.derived-create .el-table .el-input-number input')
  await numberInputs.nth(0).fill('60')
  await numberInputs.nth(2).fill('30')
  await expect(previewButton).toBeDisabled()
  await expect(saveButton).toBeDisabled()

  await numberInputs.nth(2).fill('40')
  await expect(previewButton).toBeEnabled()
  await previewButton.click()
  await expect(page.locator('.derived-create canvas').first()).toBeVisible({ timeout: 20_000 })
  await expect(page.locator('.derived-create')).toBeVisible()

  await saveButton.click()
  await expect(page).toHaveURL(/\/derived-factors\/\d+\/results/, { timeout: 45_000 })
  await expect(page.locator('main .el-table__body tbody tr').first()).toBeVisible({ timeout: 20_000 })
  await expect(page.locator('.el-table__body tbody tr').first()).toBeVisible({ timeout: 20_000 })
  await assertPageClean(page, '/derived-factors/create')

  await assertCleanRoute(page, '/style-factors')
  await expect(page.locator('main .el-table__body tbody tr').first()).toBeVisible()
  await expect(page.locator('.el-table__body tbody tr').first()).toBeVisible()

  await assertCleanRoute(page, '/style-profiles')
  await expect(page.locator('main canvas').first()).toBeVisible()
  await expect(page.locator('canvas').first()).toBeVisible()
  await expect(page.locator('.el-table__body tbody tr').first()).toBeVisible()

  await assertCleanRoute(page, `/funds/${firstProfile.fundId}`)
  await expect(page.getByRole('tab').filter({ hasText: /./ }).first()).toBeVisible()
  await expect(page.locator('main canvas').first()).toBeVisible()
})

async function apiJson(request, path: string, headers: Record<string, string>) {
  const response = await request.get(`${API_BASE_URL}${path}`, { headers })
  expect(response.ok(), `${path} should be HTTP 2xx`).toBeTruthy()
  const payload = await response.json()
  expect(payload.success, payload.message || `${path} should succeed`).toBeTruthy()
  return payload
}

async function pickDerivedFactorIdentity(request, headers: Record<string, string>) {
  const candidates = [
    { code: 'DF901', name: '\u7efc\u5408\u7814\u7a76\u8bc4\u5206\u4e00\u53f7' },
    { code: 'DF902', name: '\u7efc\u5408\u7814\u7a76\u8bc4\u5206\u4e8c\u53f7' },
    { code: 'DF903', name: '\u7efc\u5408\u7814\u7a76\u8bc4\u5206\u4e09\u53f7' },
    { code: 'DF904', name: '\u7efc\u5408\u7814\u7a76\u8bc4\u5206\u56db\u53f7' },
    { code: 'DF905', name: '\u7efc\u5408\u7814\u7a76\u8bc4\u5206\u4e94\u53f7' },
  ]
  for (const candidate of candidates) {
    const payload = await apiJson(request, `/api/derived-factors?pageNo=1&pageSize=5&keyword=${candidate.code}`, headers)
    const exists = (payload.data?.records || []).some((item) => item.factorCode === candidate.code || item.factorName === candidate.name)
    if (!exists) {
      return candidate
    }
  }
  const payload = await apiJson(request, '/api/derived-factors?pageNo=1&pageSize=1', headers)
  const next = 901 + Number(payload.data?.total || 0)
  return { code: `DF${next}`, name: '\u7efc\u5408\u7814\u7a76\u8bc4\u5206' + next }
}

async function assertCleanRoute(page, route: string) {
  const consoleErrors = collectBlockingConsoleErrors(page)
  await page.goto(route, { waitUntil: 'domcontentloaded' })
  await expect(page).not.toHaveURL(/\/login/)
  await expectAppReady(page)
  await assertPageClean(page, route)
  await expectNoBlockingErrors(consoleErrors)
  consoleErrors.dispose()
}

async function assertPageClean(page, route: string) {
  const text = await page.locator('body').innerText()
  for (const pattern of blockedTextPatterns) {
    expect(text, `${route} should not contain ${pattern}`).not.toMatch(pattern)
  }
}
