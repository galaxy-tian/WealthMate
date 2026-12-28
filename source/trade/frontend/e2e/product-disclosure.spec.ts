import { expect, test, type APIRequestContext, type Page } from '@playwright/test'
import {
  API_BASE_URL,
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
  getDisclosure,
} from './helpers/testData'

let hasBackend = false

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

test('product disclosure can be saved, edited, published and archived from operation page', async ({ page, request }) => {
  const session = await loginAsAdmin(page, request)
  const runId = createRunId('E2E_DISC')
  const product = await createE2EProduct(request, session.token, runId)
  await configureE2EHoldings(request, session.token, product.productId)
  await configureE2ERule(request, session.token, product.productId)

  const consoleErrors = collectBlockingConsoleErrors(page)
  await page.goto(`/operation/products/disclosures?productId=${product.productId}`, { waitUntil: 'domcontentloaded' })
  await expectAppReady(page)
  await expect(page.locator('.disclosure-page .el-loading-mask')).toHaveCount(0)

  const side = page.locator('.disclosure-side')
  const titleInput = side.getByPlaceholder('请输入披露标题')
  const contentInput = side.getByPlaceholder('请输入披露内容摘要')
  await expect(titleInput).toBeVisible()
  const draftTitle = '组合运作临时公告'
  const editedTitle = '组合运作公告更新'
  await titleInput.fill(draftTitle)
  await contentInput.fill('本公告用于记录组合产品阶段性运作安排。')

  const actionButtons = side.locator('.disclosure-actions button')
  await expect(actionButtons.nth(0)).toBeEnabled()
  const draftSaveResponsePromise = page.waitForResponse((response) =>
    response.url().includes(`/api/portfolio-products/${product.productId}/disclosures`) && response.request().method() === 'POST',
  )
  await actionButtons.nth(0).click()
  const draftSaveResponse = await draftSaveResponsePromise
  expect(draftSaveResponse.ok(), 'save draft endpoint should return HTTP 2xx').toBeTruthy()
  const draftPayload = await draftSaveResponse.json()
  expect(draftPayload.success, draftPayload.message || 'save draft API should succeed').toBeTruthy()
  const apiDraftDisclosureId = await findDisclosureIdFromApi(page, request, session.token, product.productId, draftTitle)
  expect(apiDraftDisclosureId, 'draft disclosure should be created by UI save').toBeGreaterThan(0)
  await expect(page.getByText(draftTitle)).toBeVisible()

  await titleInput.fill(editedTitle)
  await contentInput.fill('本公告更新组合产品阶段性运作安排。')
  const editSaveResponsePromise = page.waitForResponse((response) =>
    response.url().includes(`/api/product-disclosures/${apiDraftDisclosureId}`) && response.request().method() === 'PUT',
  )
  await actionButtons.nth(0).click()
  const editSaveResponse = await editSaveResponsePromise
  expect(editSaveResponse.ok(), 'edit disclosure endpoint should return HTTP 2xx').toBeTruthy()
  await expect(page.getByText(editedTitle)).toBeVisible()

  const disclosureId = await page.locator('.link-cell').filter({ hasText: editedTitle }).first().evaluate((node) => {
    const row = node.closest('tr')
    return row?.getAttribute('data-row-key') || ''
  }).catch(() => '')

  await expect(actionButtons.nth(1)).toBeEnabled()
  const publishResponsePromise = page.waitForResponse((response) =>
    response.url().includes(`/api/product-disclosures/${apiDraftDisclosureId}`) && response.request().method() === 'PUT',
  )
  await actionButtons.nth(1).click()
  const publishResponse = await publishResponsePromise
  expect(publishResponse.ok(), 'publish endpoint should return HTTP 2xx').toBeTruthy()
  await expect(page.getByText(editedTitle)).toBeVisible()

  const apiDisclosureId = await findDisclosureIdFromApi(page, request, session.token, product.productId, editedTitle)
  await expect.poll(async () => {
    const published = await getDisclosure(request, session.token, apiDisclosureId)
    return published.status
  }, { message: 'disclosure should become PUBLISHED after UI publish action' }).toBe('PUBLISHED')

  await expect(actionButtons.nth(2)).toBeEnabled()
  const archiveResponsePromise = page.waitForResponse((response) =>
    response.url().includes(`/api/product-disclosures/${apiDisclosureId}/status`) && response.request().method() === 'POST',
  )
  await actionButtons.nth(2).click()
  const archiveResponse = await archiveResponsePromise
  expect(archiveResponse.ok(), 'archive endpoint should return HTTP 2xx').toBeTruthy()
  await expect.poll(async () => {
    const archived = await getDisclosure(request, session.token, apiDisclosureId)
    return archived.status
  }, { message: `disclosure should become ARCHIVED (${disclosureId})` }).toBe('ARCHIVED')

  await page.goto(`/operation/products/disclosures?productId=${product.productId}`, { waitUntil: 'domcontentloaded' })
  await expectAppReady(page)
  await expect(page.getByText(editedTitle)).toBeVisible()
  await expectNoBlockingErrors(consoleErrors)
  consoleErrors.dispose()
})

async function findDisclosureIdFromApi(
  page: Page,
  request: APIRequestContext,
  token: string,
  productId: number,
  title: string,
) {
  const response = await request.get(`${API_BASE_URL}/api/portfolio-products/${productId}/disclosures?pageNo=1&pageSize=20`, {
    headers: { Authorization: `Bearer ${token}` },
  })
  expect(response.ok()).toBeTruthy()
  const payload = await response.json()
  expect(payload.success, payload.message || 'disclosure list should load').toBeTruthy()
  const found = payload.data.records.find((item: { title?: string }) => item.title === title)
  expect(found, `created disclosure should be returned by API after UI save on ${page.url()}`).toBeTruthy()
  return found.disclosureId as number
}
