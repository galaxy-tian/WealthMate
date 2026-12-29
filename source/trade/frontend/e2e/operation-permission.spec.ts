import { expect, test } from '@playwright/test'
import {
  backendAvailable,
  collectBlockingConsoleErrors,
  expectAppReady,
  expectNoBlockingErrors,
  loginAsAdmin,
} from './helpers/auth'
import {
  configureE2EHoldings,
  configureE2ERule,
  createE2EProduct,
  createRunId,
  submitApproval,
} from './helpers/testData'

let hasBackend = false

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

test('admin can see enabled sensitive actions on operation approval and disclosure pages', async ({ page, request }) => {
  const session = await loginAsAdmin(page, request)
  const runId = createRunId('E2E_PERM')
  const product = await createE2EProduct(request, session.token, runId)
  await configureE2EHoldings(request, session.token, product.productId)
  await configureE2ERule(request, session.token, product.productId)
  await submitApproval(request, session.token, product.productId)

  const consoleErrors = collectBlockingConsoleErrors(page)
  await page.goto('/operation/products/approvals', { waitUntil: 'domcontentloaded' })
  await expectAppReady(page)
  await filterApprovalTasksByKeyword(page, product.productCode)
  const productRow = page.locator('.el-table__body tbody tr').filter({ hasText: product.productCode }).first()
  await expect(productRow).toBeVisible()
  await productRow.locator('td').nth(1).click()
  await expect.poll(async () => {
    return page.locator('.approval-actions button').evaluateAll((buttons) =>
      buttons.some((button) => !(button as HTMLButtonElement).disabled),
    )
  }, { message: 'admin should have at least one enabled approval sensitive action' }).toBeTruthy()

  await page.goto(`/operation/products/disclosures?productId=${product.productId}`, { waitUntil: 'domcontentloaded' })
  await expectAppReady(page)
  await expect.poll(async () => {
    return page.locator('.disclosure-actions button').evaluateAll((buttons) =>
      buttons.some((button) => !(button as HTMLButtonElement).disabled),
    )
  }, { message: 'admin should have at least one enabled disclosure sensitive action' }).toBeTruthy()

  await expectNoBlockingErrors(consoleErrors)
  consoleErrors.dispose()
})

async function filterApprovalTasksByKeyword(page: import('@playwright/test').Page, keyword: string) {
  const keywordInput = page.locator('.approval-filter-grid .el-form-item').nth(4).locator('input').first()
  await expect(keywordInput).toBeVisible()
  await keywordInput.fill(keyword)
  await page.locator('.operation-filter-actions button').nth(1).click()
  await expect(page.locator('.approval-page .el-loading-mask')).toHaveCount(0)
}
