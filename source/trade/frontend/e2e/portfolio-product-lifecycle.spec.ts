import { expect, test, type APIRequestContext, type Page } from '@playwright/test'
import {
  API_BASE_URL,
  apiHeaders,
  backendAvailable,
  collectBlockingConsoleErrors,
  expectAppReady,
  expectNoBlockingErrors,
  loginAsAdmin,
} from './helpers/auth'
import {
  configureE2EHoldings,
  configureE2ERule,
  getFirstStrategy,
  parseApiResponse,
} from './helpers/testData'

let hasBackend = false

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

test('portfolio product lifecycle connects operation and client pages with clean data', async ({ page, request }) => {
  const session = await loginAsAdmin(page, request)
  const strategy = await getFirstStrategy(request, session.token)
  expect(strategy, 'backend should provide an active strategy').toBeTruthy()

  const strategyProduct = await createCleanProduct(request, session.token, {
    strategyId: strategy!.strategyId,
    productName: '策略转化稳健配置组合',
    productType: 'STRATEGY_PRODUCT',
  })
  await configureE2EHoldings(request, session.token, strategyProduct.productId)
  await configureE2ERule(request, session.token, strategyProduct.productId)
  await assertProductValidationPassed(request, session.token, strategyProduct.productId)

  const auditId = await submitAudit(request, session.token, strategyProduct.productId, '策略产品化材料完整，提交审核。')
  await approveAudit(request, session.token, auditId, '审核通过，准予上架。')
  await publishProduct(request, session.token, strategyProduct.productId)
  await suspendProduct(request, session.token, strategyProduct.productId)
  await resumeProduct(request, session.token, strategyProduct.productId)

  const disclosureId = await createDisclosure(request, session.token, strategyProduct.productId)
  await publishDisclosure(request, session.token, disclosureId)

  const customProduct = await createCleanProduct(request, session.token, {
    productName: '自主配置红利低波组合',
    productType: 'CUSTOM_PRODUCT',
  })
  await configureE2EHoldings(request, session.token, customProduct.productId)
  await configureE2ERule(request, session.token, customProduct.productId)
  await assertProductValidationPassed(request, session.token, customProduct.productId)
  const rejectedAuditId = await submitAudit(request, session.token, customProduct.productId, '自主配置产品提交审核。')
  await rejectAudit(request, session.token, rejectedAuditId, '风险揭示材料需要补充。')

  const clientToken = await loginClientByApi(request)
  await expectListedInClientApi(request, clientToken, strategyProduct.productId)
  await expectClientDetailApi(request, clientToken, strategyProduct.productId)

  const consoleErrors = collectBlockingConsoleErrors(page)
  await visitAndCheckClean(page, '/operation/products')
  await visitAndCheckClean(page, `/operation/products/${strategyProduct.productId}`, strategyProduct.productName)
  await visitAndCheckClean(page, '/operation/products/approvals', '审核')
  await visitAndCheckClean(page, `/operation/products/disclosures?productId=${strategyProduct.productId}`, strategyProduct.productName)
  await visitAndCheckClean(page, '/portfolios')
  await visitAndCheckClean(page, `/portfolios/${strategyProduct.productId}`, strategyProduct.productName)
  await visitAndCheckClean(page, '/product-compare', '组合')
  await visitAndCheckClean(page, '/client/home', '推荐')
  await expectNoBlockingErrors(consoleErrors)
  consoleErrors.dispose()
})

async function createCleanProduct(
  request: APIRequestContext,
  token: string,
  options: { strategyId?: number; productName: string; productType: string },
) {
  for (let attempt = 0; attempt < 20; attempt += 1) {
    const code = cleanProductCode(attempt)
    const response = options.strategyId
      ? await request.post(`${API_BASE_URL}/api/strategies/${options.strategyId}/create-product`, {
        headers: apiHeaders(token),
        data: baseProductPayload(code, options),
      })
      : await request.post(`${API_BASE_URL}/api/portfolio-products`, {
        headers: apiHeaders(token),
        data: baseProductPayload(code, options),
      })
    const body = await response.json()
    if (response.ok() && body?.success) {
      return { productId: body.data.productId as number, productCode: code, productName: options.productName }
    }
    if (!String(body?.message || '').includes('productCode already exists')) {
      expect(response.ok(), `create product should be HTTP 2xx: ${response.status()} ${body?.message || ''}`).toBeTruthy()
      expect(body?.success, body?.message || 'create product API should succeed').toBeTruthy()
    }
  }
  throw new Error('cannot allocate clean product code')
}

function baseProductPayload(code: string, options: { strategyId?: number; productName: string; productType: string }) {
  return {
    productCode: code,
    productName: options.productName,
    strategyId: options.strategyId ?? null,
    riskLevel: 'HIGH',
    investPeriod: 'LONG',
    investmentHorizon: '一年以上',
    minHoldingDays: 7,
    suitableCustomer: '成长型及以上客户',
    productTags: '组合配置,生命周期,审核联动',
    productSummary: '用于验证组合产品管理流程的中文业务产品。',
    targetReturn: 0.08,
    productType: options.productType,
    description: '基于真实接口创建，覆盖资产配置、成分基金、规则、审核和客户端联动。',
    currentScale: 0,
    scaleLimit: 200000000,
    creatorName: '产品经理',
  }
}

function cleanProductCode(offset: number) {
  const stamp = Number(new Date().toISOString().replace(/\D/g, '').slice(8, 14))
  const serial = 600 + ((stamp + offset) % 350)
  return `RA2026${serial}`
}

async function assertProductValidationPassed(request: APIRequestContext, token: string, productId: number) {
  const response = await request.post(`${API_BASE_URL}/api/portfolio-products/${productId}/validate`, {
    headers: apiHeaders(token),
  })
  const payload = await parseApiResponse<{ passed: boolean; messages: string[] }>(response)
  expect(payload.data.passed, payload.data.messages?.join('；') || 'product validation should pass').toBeTruthy()
}

async function submitAudit(request: APIRequestContext, token: string, productId: number, opinion: string) {
  const response = await request.post(`${API_BASE_URL}/api/portfolio-products/${productId}/submit-audit`, {
    headers: apiHeaders(token),
    data: { opinion },
  })
  const payload = await parseApiResponse<{ approvalId: number }>(response)
  expect(payload.data.approvalId).toBeGreaterThan(0)
  return payload.data.approvalId
}

async function approveAudit(request: APIRequestContext, token: string, approvalId: number, opinion: string) {
  const response = await request.post(`${API_BASE_URL}/api/portfolio-product-audits/${approvalId}/approve`, {
    headers: apiHeaders(token),
    data: { opinion },
  })
  await parseApiResponse<null>(response)
}

async function rejectAudit(request: APIRequestContext, token: string, approvalId: number, opinion: string) {
  const response = await request.post(`${API_BASE_URL}/api/portfolio-product-audits/${approvalId}/reject`, {
    headers: apiHeaders(token),
    data: { opinion },
  })
  await parseApiResponse<null>(response)
}

async function publishProduct(request: APIRequestContext, token: string, productId: number) {
  const response = await request.post(`${API_BASE_URL}/api/portfolio-products/${productId}/publish`, {
    headers: apiHeaders(token),
  })
  await parseApiResponse<null>(response)
}

async function suspendProduct(request: APIRequestContext, token: string, productId: number) {
  const response = await request.post(`${API_BASE_URL}/api/portfolio-products/${productId}/suspend`, {
    headers: apiHeaders(token),
  })
  await parseApiResponse<null>(response)
}

async function resumeProduct(request: APIRequestContext, token: string, productId: number) {
  const response = await request.post(`${API_BASE_URL}/api/portfolio-products/${productId}/resume`, {
    headers: apiHeaders(token),
  })
  await parseApiResponse<null>(response)
}

async function createDisclosure(request: APIRequestContext, token: string, productId: number) {
  const response = await request.post(`${API_BASE_URL}/api/portfolio-products/${productId}/disclosures`, {
    headers: apiHeaders(token),
    data: {
      title: '策略转化稳健配置组合风险提示',
      disclosureType: 'RISK_NOTICE',
      content: '本产品不保证收益，组合净值可能随市场波动，请结合自身风险承受能力审慎决策。',
      publishTime: new Date().toISOString().slice(0, 19),
      status: 'DRAFT',
    },
  })
  const payload = await parseApiResponse<{ disclosureId: number }>(response)
  return payload.data.disclosureId
}

async function publishDisclosure(request: APIRequestContext, token: string, disclosureId: number) {
  const response = await request.post(`${API_BASE_URL}/api/portfolio-product-disclosures/${disclosureId}/publish`, {
    headers: apiHeaders(token),
  })
  await parseApiResponse<null>(response)
}

async function loginClientByApi(request: APIRequestContext) {
  const response = await request.post(`${API_BASE_URL}/api/auth/login`, {
    data: { username: 'client_demo', password: 'client123456' },
  })
  const payload = await response.json()
  expect(response.ok(), `client login should be HTTP 2xx: ${response.status()} ${payload?.message || ''}`).toBeTruthy()
  expect(payload.success, payload.message || 'client login should succeed').toBeTruthy()
  expect(payload.data?.token, 'client login should return token').toBeTruthy()
  return String(payload.data.token)
}

async function expectListedInClientApi(request: APIRequestContext, token: string, productId: number) {
  const response = await request.get(`${API_BASE_URL}/api/client/products?pageNo=1&pageSize=100`, {
    headers: apiHeaders(token),
  })
  const payload = await parseApiResponse<{ records: Array<{ productId: number; status?: string }> }>(response)
  expect(payload.data.records.some((item) => item.productId === productId)).toBeTruthy()
  expect(payload.data.records.every((item) => item.status === 'LISTED')).toBeTruthy()
}

async function expectClientDetailApi(request: APIRequestContext, token: string, productId: number) {
  const detailResponse = await request.get(`${API_BASE_URL}/api/client/products/${productId}`, {
    headers: apiHeaders(token),
  })
  await parseApiResponse<Record<string, unknown>>(detailResponse)
  const ruleResponse = await request.get(`${API_BASE_URL}/api/client/products/${productId}/rule`, {
    headers: apiHeaders(token),
  })
  await parseApiResponse<Record<string, unknown>>(ruleResponse)
  const disclosureResponse = await request.get(`${API_BASE_URL}/api/client/products/${productId}/disclosures?pageNo=1&pageSize=10`, {
    headers: apiHeaders(token),
  })
  await parseApiResponse<Record<string, unknown>>(disclosureResponse)
}

async function visitAndCheckClean(page: Page, path: string, expectedText?: string) {
  await page.goto(path, { waitUntil: 'domcontentloaded' })
  await expectAppReady(page)
  if (expectedText) {
    await expect(page.locator('body')).toContainText(expectedText)
  }
  await expectNoDirtyProductText(page)
}

async function expectNoDirtyProductText(page: Page) {
  const bodyText = await page.locator('body').innerText()
  const banned = [
    'DEMO',
    'E2E',
    'TEST',
    'Playwright',
    'portfolio product',
    'smoke test',
    'INDEX',
    'MEDIUM_HIGH',
    'LISTED',
    'APPROVED',
    'undefined',
    'NaN',
    'Infinity',
    'null%',
  ]
  for (const marker of banned) {
    expect(bodyText, `page should not display dirty marker: ${marker}`).not.toContain(marker)
  }
}
