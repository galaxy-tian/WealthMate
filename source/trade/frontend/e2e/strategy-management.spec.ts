import { expect, test, type APIRequestContext, type Page } from '@playwright/test'
import {
  API_BASE_URL,
  apiHeaders,
  backendAvailable,
  collectBlockingConsoleErrors,
  expectAppReady,
  expectNoBlockingErrors,
  loginAsAdmin,
  loginByApi,
} from './helpers/auth'

let hasBackend = false

const cleanPatterns = [
  /\bDEMO\b/i,
  /\bE2E\b/i,
  /\bTEST\b/i,
  /Playwright/i,
  /portfolio product/i,
  /\brandom\b/i,
  /\bASSET_ALLOCATION\b/,
  /\bMEDIUM_HIGH\b/,
  /\bACTIVE\b/,
  /\bDRAFT\b/,
  /\bINDEX\b/,
]

async function apiGet(request: APIRequestContext, token: string, path: string) {
  const response = await request.get(`${API_BASE_URL}${path}`, { headers: apiHeaders(token) })
  expect(response.ok(), `${path} should return HTTP 2xx`).toBeTruthy()
  const payload = await response.json()
  expect(payload.success, payload.message || `${path} should succeed`).toBeTruthy()
  return payload.data
}

async function apiPost(request: APIRequestContext, token: string, path: string, data: unknown) {
  const response = await request.post(`${API_BASE_URL}${path}`, { headers: apiHeaders(token), data })
  expect(response.ok(), `${path} should return HTTP 2xx`).toBeTruthy()
  const payload = await response.json()
  expect(payload.success, payload.message || `${path} should succeed`).toBeTruthy()
  return payload.data
}

async function assertNoDirtyText(page: Page) {
  const text = await page.locator('body').innerText()
  for (const pattern of cleanPatterns) {
    expect(text, `页面不应出现脏数据或原始枚举：${pattern}`).not.toMatch(pattern)
  }
}

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

test('strategy seed data covers first-round management scope', async ({ request }) => {
  const session = await loginByApi(request)
  const list = await apiGet(request, session.token, '/api/strategies?pageNo=1&pageSize=100')
  const records = list.records || []
  const seedCodes = Array.from({ length: 10 }, (_, index) => `ST20260${String(index + 1).padStart(2, '0')}`)
  const seeds = records.filter((item: any) => seedCodes.includes(item.strategyCode))

  expect(seeds.length).toBeGreaterThanOrEqual(10)
  expect(seeds.filter((item: any) => item.strategyType === 'ASSET_ALLOCATION').length).toBeGreaterThanOrEqual(5)
  expect(seeds.filter((item: any) => item.strategyType === 'FOF').length).toBeGreaterThanOrEqual(5)

  for (const strategy of seeds.slice(0, 10)) {
    const [funds, allocation, performance, risk] = await Promise.all([
      apiGet(request, session.token, `/api/strategies/${strategy.strategyId}/funds`),
      apiGet(request, session.token, `/api/strategies/${strategy.strategyId}/asset-allocation`),
      apiGet(request, session.token, `/api/strategies/${strategy.strategyId}/performance`),
      apiGet(request, session.token, `/api/strategies/${strategy.strategyId}/risk`),
    ])
    expect(funds.length, `${strategy.strategyCode} funds`).toBeGreaterThanOrEqual(4)
    expect(funds.length, `${strategy.strategyCode} funds`).toBeLessThanOrEqual(8)
    expect(allocation.length, `${strategy.strategyCode} allocations`).toBeGreaterThanOrEqual(3)
    expect(performance.length, `${strategy.strategyCode} performance`).toBeGreaterThanOrEqual(180)
    expect(risk?.calculationDate, `${strategy.strategyCode} risk metric`).toBeTruthy()
    expect(strategy.version, `${strategy.strategyCode} version`).toBeTruthy()
  }
})

test('strategy management page flow creates allocation strategy and validates charts', async ({ page, request }) => {
  const consoleErrors = collectBlockingConsoleErrors(page)
  const session = await loginAsAdmin(page, request)

  await page.goto('/operation/strategies', { waitUntil: 'domcontentloaded' })
  await expect(page.locator('h1').filter({ hasText: '策略列表' })).toBeVisible()
  await expect(page.locator('.el-table__body-wrapper tbody tr').first()).toBeVisible()
  await assertNoDirtyText(page)

  const funds = await apiGet(request, session.token, '/api/funds?pageNo=1&pageSize=8')
  expect(funds.records.length).toBeGreaterThanOrEqual(5)
  await apiPost(request, session.token, '/api/research-baskets', {
    basketName: '策略备选研究组合',
    description: '用于策略创建导入的基金池。',
    fundIds: funds.records.slice(0, 5).map((item: any) => item.fundId),
  }).catch(() => null)

  const strategyCode = `ST${Date.now().toString().slice(-10)}`
  await page.goto('/operation/strategies/create', { waitUntil: 'domcontentloaded' })
  await expect(page.locator('h1').filter({ hasText: '创建策略' })).toBeVisible()
  await page.getByPlaceholder('例如：稳健多资产配置策略').fill('稳健配置验收策略')
  await page.getByPlaceholder('例如：ST2026901').fill(strategyCode)
  await page.locator('.el-segmented').getByText('高风险', { exact: true }).click()
  await page.getByRole('button', { name: '校验大类比例' }).click()
  await expect(page.getByText('大类资产配置校验通过').first()).toBeVisible()
  await page.getByRole('button', { name: '从研究组合导入' }).click()
  await expect(page.getByText('已从研究组合导入成分基金').first()).toBeVisible()
  await page.getByRole('button', { name: '校验基金权重' }).click()
  await expect(page.getByText(/权重校验(通过|未通过)/).first()).toBeVisible()
  await page.getByRole('button', { name: '校验风险适配' }).click()
  await expect(page.getByText(/风险校验：(通过|提示关注|阻断)/).first()).toBeVisible()
  await assertNoDirtyText(page)

  await page.getByRole('button', { name: '保存并启用' }).click()
  await expect(page).toHaveURL(/\/operation\/strategies\/\d+$/)
  await expect(page.locator('h2').filter({ hasText: '稳健配置验收策略' })).toBeVisible()
  await expect(page.getByText('净值与基准走势', { exact: true }).first()).toBeVisible()
  await expect(page.locator('canvas').first()).toBeVisible()
  await assertNoDirtyText(page)

  const createdId = Number(page.url().match(/\/strategies\/(\d+)$/)?.[1])
  expect(createdId).toBeGreaterThan(0)
  await page.goto(`/operation/strategies/${createdId}/funds`, { waitUntil: 'domcontentloaded' })
  await expect(page.getByText('成分基金').first()).toBeVisible()
  await page.getByRole('button', { name: '校验权重' }).click()
  await expect(page.getByText(/权重校验(通过|未通过)/).first()).toBeVisible()
  await page.getByRole('button', { name: '保存基金配置' }).click()
  await expect(page.getByText('成分基金配置已保存').first()).toBeVisible()

  await expectNoBlockingErrors(consoleErrors)
  consoleErrors.dispose()
})

test('FOF strategy can be created through strategy APIs and rendered in detail page', async ({ page, request }) => {
  const session = await loginAsAdmin(page, request)
  const funds = await apiGet(request, session.token, '/api/funds?pageNo=1&pageSize=8')
  const selectedFunds = funds.records.slice(0, 5)
  expect(selectedFunds.length).toBeGreaterThanOrEqual(5)

  const strategyCode = `SF${Date.now().toString().slice(-10)}`
  const payload = {
    strategyCode,
    strategyName: 'FOF 组合验收策略',
    strategyType: 'FOF',
    riskLevel: 'HIGH',
    investmentObjective: '通过多基金组合分散单基金风险，追求中长期稳健收益。',
    investmentHorizon: '3年以上',
    targetReturn: 8.2,
    maxDrawdownLimit: 11.5,
    applicableCustomer: '均衡增值客户',
    description: '覆盖权益、固收、货币和海外资产的 FOF 组合策略。',
    status: 'ACTIVE',
    creatorName: '运营管理员',
    assetAllocations: [
      { assetType: 'EQUITY', targetRatio: 35, lowerLimit: 20, upperLimit: 55, sortNo: 1 },
      { assetType: 'FIXED_INCOME', targetRatio: 35, lowerLimit: 20, upperLimit: 55, sortNo: 2 },
      { assetType: 'MONEY_MARKET', targetRatio: 10, lowerLimit: 5, upperLimit: 20, sortNo: 3 },
      { assetType: 'COMMODITY', targetRatio: 8, lowerLimit: 0, upperLimit: 15, sortNo: 4 },
      { assetType: 'OVERSEAS', targetRatio: 12, lowerLimit: 0, upperLimit: 25, sortNo: 5 },
    ],
    holdings: selectedFunds.map((fund: any, index: number) => ({
      fundId: fund.fundId,
      targetWeight: [24, 22, 20, 18, 16][index],
      lowerLimit: 5,
      upperLimit: 30,
      roleType: index < 2 ? 'CORE' : 'SATELLITE',
      selectionReason: `${fund.fundName}纳入 FOF 策略基金池。`,
      factorScore: 86 - index,
      sortNo: index + 1,
    })),
  }

  const weight = await apiPost(request, session.token, '/api/strategies/validate-weights', {
    assetAllocations: payload.assetAllocations,
    holdings: payload.holdings,
  })
  expect(weight.valid).toBeTruthy()

  const created = await apiPost(request, session.token, '/api/strategies', payload)
  expect(created.strategyId).toBeTruthy()

  await page.goto(`/operation/strategies/${created.strategyId}`, { waitUntil: 'domcontentloaded' })
  await expect(page.getByText('FOF 组合验收策略')).toBeVisible()
  await expect(page.getByText('基金中基金策略', { exact: true })).toBeVisible()
  await expect(page.getByText('基金权重', { exact: true })).toBeVisible()
  await expectAppReady(page)
  await assertNoDirtyText(page)
})
