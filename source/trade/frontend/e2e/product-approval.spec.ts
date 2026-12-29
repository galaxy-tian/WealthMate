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
  getProductDetail,
  listProduct,
  submitApproval,
  suspendProduct,
  updateProductStatus,
} from './helpers/testData'

let hasBackend = false

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

test('portfolio product approval, listing, suspend, offline and terminate chain uses real backend', async ({ page, request }) => {
  const session = await loginAsAdmin(page, request)
  const runId = createRunId('E2E_APPROVAL')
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
  await expect(page.locator('.approval-page .el-loading-mask')).toHaveCount(0)
  await productRow.locator('td').nth(1).click()
  await expect(page.locator('.approval-side textarea')).toBeVisible()
  await page.locator('.approval-side textarea').fill('审核通过并上架。')
  await expect(page.locator('.approval-page .el-loading-mask')).toHaveCount(0)

  const actionButtons = page.locator('.approval-actions button')
  await expect(actionButtons.nth(1)).toBeEnabled()
  await clickUntilStatusChanges(page, actionButtons.nth(1), async () => {
    const detail = await getProductDetail(request, session.token, product.productId)
    return detail.status
  }, 'LISTED')
  await expect.poll(async () => {
    const detail = await getProductDetail(request, session.token, product.productId)
    return detail.status
  }, { message: 'product should become LISTED after UI approve-and-list action' }).toBe('LISTED')

  await suspendProduct(request, session.token, product.productId)
  await expect.poll(async () => {
    const detail = await getProductDetail(request, session.token, product.productId)
    return detail.status
  }, { message: 'product should become SUSPENDED after real suspend API' }).toBe('SUSPENDED')

  await listProduct(request, session.token, product.productId)
  await updateProductStatus(request, session.token, product.productId, 'OFFLINE')
  await expect.poll(async () => {
    const detail = await getProductDetail(request, session.token, product.productId)
    return detail.status
  }, { message: 'product should become OFFLINE after real status API' }).toBe('OFFLINE')

  await updateProductStatus(request, session.token, product.productId, 'TERMINATED')
  await expect.poll(async () => {
    const detail = await getProductDetail(request, session.token, product.productId)
    return detail.status
  }, { message: 'product should become TERMINATED after real status API' }).toBe('TERMINATED')

  await page.goto(`/operation/products/${product.productId}`, { waitUntil: 'domcontentloaded' })
  await expectAppReady(page)
  await expect(page.getByText(product.productCode).first()).toBeVisible()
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

async function clickUntilStatusChanges(
  page: import('@playwright/test').Page,
  button: import('@playwright/test').Locator,
  readStatus: () => Promise<unknown>,
  expectedStatus: string,
) {
  const deadline = Date.now() + 12_000
  let lastError: unknown
  while (Date.now() < deadline) {
    try {
      await button.click({ timeout: 2_000 })
      return
    } catch (error) {
      lastError = error
      const status = await readStatus().catch(() => null)
      if (status === expectedStatus) return
      await page.waitForTimeout(300)
    }
  }
  throw lastError
}
