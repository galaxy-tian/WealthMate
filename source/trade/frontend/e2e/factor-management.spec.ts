import { expect, test } from '@playwright/test'
import path from 'node:path'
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
  /\bRETURN\b/,
  /\bRISK\b/,
  /\bSTYLE\b/,
  /\bHOLDING\b/,
  /\bENABLED\b/,
  /\bDISABLED\b/,
  /\bFAILED\b/,
  /\bPROCESSING\b/,
]

let hasBackend = false

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

test('factor management first round pages use backend data and stay display-clean', async ({ page, request }) => {
  test.setTimeout(120_000)

  const session = await loginAsAdmin(page, request)
  const factorResponse = await request.get(`${API_BASE_URL}/api/factors?pageNo=1&pageSize=1`, {
    headers: apiHeaders(session.token),
  })
  expect(factorResponse.ok()).toBeTruthy()
  const factorPayload = await factorResponse.json()
  expect(factorPayload.data?.total, 'factor list should contain at least 40 factors').toBeGreaterThanOrEqual(40)
  const detailFactorResponse = await request.get(`${API_BASE_URL}/api/factors?pageNo=1&pageSize=1&factorType=BASIC&category=RETURN`, {
    headers: apiHeaders(session.token),
  })
  expect(detailFactorResponse.ok()).toBeTruthy()
  const detailFactorPayload = await detailFactorResponse.json()
  const factorId = detailFactorPayload.data.records[0].factorId

  await assertCleanRoute(page, '/factors')
  await expect(page.getByText('因子列表').first()).toBeVisible()
  await page.getByPlaceholder('输入因子名称或编码').fill('收益')
  await page.getByRole('button', { name: '查询' }).first().click()
  await expect(page.locator('.el-table__body-wrapper .el-table__row').first()).toBeVisible()

  await assertCleanRoute(page, `/factors/${factorId}`)
  await expect(page.getByText('因子历史趋势')).toBeVisible()
  await expect(page.getByText('基金横向对比')).toBeVisible()
  await expect(page.getByText('因子值分布')).toBeVisible()
  await expect(page.locator('canvas').first()).toBeVisible()

  await assertTreeApiMountCycle(request, session.token)
  await assertCleanRoute(page, '/factor-trees')
  await expect(page.getByText('因子树管理')).toBeVisible()
  await expect(page.getByText('已挂载因子')).toBeVisible()

  await assertCleanRoute(page, '/factors/import')
  await page.locator('.upload-box input[type="file"]').setInputFiles(path.join(process.cwd(), 'public/templates/factor-import-template.csv'))
  await page.getByRole('button', { name: '开始导入' }).click()
  await expect(page.getByText(/导入完成/)).toBeVisible()

  const logResponse = await request.get(`${API_BASE_URL}/api/factor-import-logs?pageNo=1&pageSize=1`, {
    headers: apiHeaders(session.token),
  })
  expect(logResponse.ok()).toBeTruthy()
  const logPayload = await logResponse.json()
  const logId = logPayload.data.records[0].importLogId

  await assertCleanRoute(page, '/factor-import-logs')
  await expect(page.getByText('因子导入日志')).toBeVisible()
  await assertCleanRoute(page, `/factor-import-logs/${logId}`)
  await expect(page.getByText('错误明细')).toBeVisible()
})

async function assertCleanRoute(page, route: string) {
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

async function assertTreeApiMountCycle(request, token: string) {
  const headers = apiHeaders(token)
  const treeResponse = await request.get(`${API_BASE_URL}/api/factor-trees?pageNo=1&pageSize=1&status=ACTIVE`, { headers })
  expect(treeResponse.ok()).toBeTruthy()
  const treePayload = await treeResponse.json()
  const treeId = treePayload.data.records[0].treeId

  const nodeResponse = await request.get(`${API_BASE_URL}/api/factor-trees/${treeId}/nodes`, { headers })
  expect(nodeResponse.ok()).toBeTruthy()
  const nodePayload = await nodeResponse.json()
  const categoryNode = flattenNodes(nodePayload.data).find((item) => item.nodeType !== 'FACTOR')
  expect(categoryNode?.nodeId, 'factor tree should have a category node').toBeTruthy()

  const factorResponse = await request.get(`${API_BASE_URL}/api/factors?pageNo=1&pageSize=1&factorType=BASIC`, { headers })
  expect(factorResponse.ok()).toBeTruthy()
  const factorPayload = await factorResponse.json()
  const factorId = factorPayload.data.records[0].factorId

  const mountResponse = await request.post(`${API_BASE_URL}/api/factor-tree-nodes/${categoryNode.nodeId}/factors`, {
    headers,
    data: { factorId },
  })
  expect(mountResponse.ok()).toBeTruthy()

  const removeResponse = await request.delete(`${API_BASE_URL}/api/factor-tree-nodes/${categoryNode.nodeId}/factors/${factorId}`, {
    headers,
  })
  expect(removeResponse.ok()).toBeTruthy()
}

function flattenNodes(nodes) {
  return nodes.flatMap((node) => [node, ...flattenNodes(node.children || [])])
}
