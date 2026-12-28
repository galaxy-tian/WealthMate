import { expect, type APIRequestContext } from '@playwright/test'
import { API_BASE_URL, apiHeaders } from './auth'

interface ApiResponse<T> {
  success: boolean
  code: number
  message: string
  data: T
}

interface PageResult<T> {
  records: T[]
  total: number
  pageNo: number
  pageSize: number
}

interface Strategy {
  strategyId: number
}

interface Fund {
  fundId: number
  riskLevel?: number | null
}

export interface E2EProduct {
  runId: string
  productId: number
  productCode: string
  productName: string
}

export interface E2EDisclosure {
  disclosureId: number
  title: string
}

export function createRunId(prefix = 'E2E') {
  const cleanPrefix = prefix
    .replace(/E2E/gi, 'QA')
    .replace(/DEMO/gi, 'QA')
    .replace(/TEST/gi, 'QA')
    .replace(/[^A-Z0-9_]/gi, '_')
    .replace(/_+/g, '_')
    .replace(/^_|_$/g, '') || 'QA'
  const stamp = new Date().toISOString().replace(/[-:TZ.]/g, '').slice(0, 14)
  const suffix = Math.random().toString(36).slice(2, 8).toUpperCase()
  return `${cleanPrefix}_${stamp}_${suffix}`
}

function codeFromRunId(runId: string, offset = 0) {
  let hash = 0
  for (const char of runId) {
    hash = (hash * 31 + char.charCodeAt(0)) % 899
  }
  const serial = 101 + ((hash + offset) % 899)
  return `RA2026${String(serial).padStart(3, '0')}`
}

export async function parseApiResponse<T>(response: Awaited<ReturnType<APIRequestContext['get']>>): Promise<ApiResponse<T>> {
  const payload = await response.json()
  expect(response.ok(), `HTTP status should be 2xx: ${response.status()} ${payload?.message || ''}`).toBeTruthy()
  expect(payload.success, payload.message || 'API response should be successful').toBeTruthy()
  return payload
}

export async function getFirstStrategy(request: APIRequestContext, token: string) {
  const response = await request.get(`${API_BASE_URL}/api/strategies?pageNo=1&pageSize=20`, {
    headers: apiHeaders(token),
  })
  const payload = await parseApiResponse<PageResult<Strategy>>(response)
  return payload.data.records[0] || null
}

export async function getSafeFunds(request: APIRequestContext, token: string, count = 5) {
  const response = await request.get(`${API_BASE_URL}/api/funds?pageNo=1&pageSize=50`, {
    headers: apiHeaders(token),
  })
  const payload = await parseApiResponse<PageResult<Fund>>(response)
  return payload.data.records.filter((fund) => !fund.riskLevel || fund.riskLevel <= 3).slice(0, count)
}

export async function createE2EProduct(request: APIRequestContext, token: string, runId: string): Promise<E2EProduct> {
  const strategy = await getFirstStrategy(request, token)
  testDataExpect(strategy, 'backend should have at least one strategy')

  const productName = '稳健配置精选组合'
  let productCode = codeFromRunId(runId)
  let payload: ApiResponse<{ productId: number }> | null = null
  for (let attempt = 0; attempt < 20; attempt += 1) {
    productCode = codeFromRunId(runId, attempt)
    const response = await request.post(`${API_BASE_URL}/api/portfolio-products`, {
      headers: apiHeaders(token),
      data: {
        productCode,
        productName,
        strategyId: strategy.strategyId,
        riskLevel: 'HIGH',
        investPeriod: 'LONG',
        productType: 'FOF',
        description: '以多资产配置为核心，兼顾收益弹性与回撤控制。',
      },
    })
    const body = await response.json()
    if (response.ok() && body?.success) {
      payload = body
      break
    }
    if (!String(body?.message || '').includes('productCode already exists')) {
      expect(response.ok(), `HTTP status should be 2xx: ${response.status()} ${body?.message || ''}`).toBeTruthy()
      expect(body?.success, body?.message || 'API response should be successful').toBeTruthy()
    }
  }
  testDataExpect(payload, 'backend should create a clean portfolio product')
  return {
    runId,
    productId: payload.data.productId,
    productCode,
    productName,
  }
}

export async function configureE2EHoldings(request: APIRequestContext, token: string, productId: number) {
  const funds = await getSafeFunds(request, token, 5)
  testDataExpect(funds.length >= 5, 'backend should have at least five low/medium-risk funds for 20% weights')
  const response = await request.post(`${API_BASE_URL}/api/portfolio-holdings`, {
    headers: apiHeaders(token),
    data: {
      productId,
      holdings: funds.map((fund, index) => ({
        fundId: fund.fundId,
        targetWeight: 0.2,
        minWeight: null,
        maxWeight: null,
        sortNo: index + 1,
      })),
    },
  })
  await parseApiResponse<null>(response)

  const allocationResponse = await request.put(`${API_BASE_URL}/api/portfolio-products/${productId}/asset-allocation`, {
    headers: apiHeaders(token),
    data: [
      { assetType: 'EQUITY', targetRatio: 0.4, lowerLimit: 0.3, upperLimit: 0.5, sortNo: 1 },
      { assetType: 'FIXED_INCOME', targetRatio: 0.4, lowerLimit: 0.3, upperLimit: 0.5, sortNo: 2 },
      { assetType: 'MONEY_MARKET', targetRatio: 0.2, lowerLimit: 0.1, upperLimit: 0.3, sortNo: 3 },
    ],
  })
  await parseApiResponse<null>(allocationResponse)
}

export async function configureE2ERule(request: APIRequestContext, token: string, productId: number) {
  const data = {
    minBuyAmount: 1000,
    minAppendAmount: 500,
    minRedeemAmount: 500,
    lockPeriodDays: 0,
    feeRule: '申购费率按当前产品规则执行',
    redeemRule: '赎回到账以交易确认结果为准',
    status: 'ACTIVE',
  }
  const response = await request.post(`${API_BASE_URL}/api/portfolio-products/${productId}/rule`, {
    headers: apiHeaders(token),
    data,
  })
  if (response.ok()) {
    await parseApiResponse<{ ruleId: number }>(response)
    return
  }
  const updateResponse = await request.put(`${API_BASE_URL}/api/portfolio-products/${productId}/rule`, {
    headers: apiHeaders(token),
    data,
  })
  await parseApiResponse<null>(updateResponse)
}

export async function submitApproval(request: APIRequestContext, token: string, productId: number) {
  const response = await request.post(`${API_BASE_URL}/api/product-approvals/submit`, {
    headers: apiHeaders(token),
    data: {
      productId,
      opinion: '提交产品上线审核',
    },
  })
  const payload = await parseApiResponse<{ approvalId: number }>(response)
  return payload.data.approvalId
}

export async function decideApproval(request: APIRequestContext, token: string, approvalId: number, decision: 'APPROVED' | 'REJECTED') {
  const response = await request.post(`${API_BASE_URL}/api/product-approvals/decision`, {
    headers: apiHeaders(token),
    data: {
      approvalId,
      decision,
      opinion: decision === 'APPROVED' ? '审核通过，准予进入后续流程' : '审核驳回，请补充披露材料',
    },
  })
  await parseApiResponse<null>(response)
}

export async function listProduct(request: APIRequestContext, token: string, productId: number) {
  const response = await request.post(`${API_BASE_URL}/api/portfolio-products/${productId}/list`, {
    headers: apiHeaders(token),
  })
  await parseApiResponse<null>(response)
}

export async function suspendProduct(request: APIRequestContext, token: string, productId: number) {
  const response = await request.post(`${API_BASE_URL}/api/portfolio-products/${productId}/suspend`, {
    headers: apiHeaders(token),
  })
  await parseApiResponse<null>(response)
}

export async function updateProductStatus(request: APIRequestContext, token: string, productId: number, status: string) {
  const response = await request.post(`${API_BASE_URL}/api/portfolio-products/${productId}/status`, {
    headers: apiHeaders(token),
    data: {
      status,
      remark: `运营状态调整：${status}`,
    },
  })
  await parseApiResponse<null>(response)
}

export async function getProductDetail(request: APIRequestContext, token: string, productId: number) {
  const response = await request.get(`${API_BASE_URL}/api/portfolio-products/${productId}`, {
    headers: apiHeaders(token),
  })
  const payload = await parseApiResponse<Record<string, unknown>>(response)
  return payload.data
}

export async function createE2EDisclosure(request: APIRequestContext, token: string, productId: number, runId: string): Promise<E2EDisclosure> {
  const title = '组合运作公告'
  const response = await request.post(`${API_BASE_URL}/api/portfolio-products/${productId}/disclosures`, {
    headers: apiHeaders(token),
    data: {
      title,
      disclosureType: 'ANNOUNCEMENT',
      content: '本公告用于验证组合产品信息披露流程。',
      fileUrl: `https://qa.local/disclosures/${runId}.pdf`,
      publishTime: new Date().toISOString().slice(0, 19),
      status: 'DRAFT',
    },
  })
  const payload = await parseApiResponse<{ disclosureId: number }>(response)
  return {
    disclosureId: payload.data.disclosureId,
    title,
  }
}

export async function updateE2EDisclosure(request: APIRequestContext, token: string, disclosureId: number, runId: string) {
  const response = await request.put(`${API_BASE_URL}/api/product-disclosures/${disclosureId}`, {
    headers: apiHeaders(token),
    data: {
      title: '组合运作公告更新',
      disclosureType: 'ANNOUNCEMENT',
      content: '本公告内容已更新，用于验证披露编辑和状态流转。',
      fileUrl: `https://qa.local/disclosures/${runId}-edited.pdf`,
      publishTime: new Date().toISOString().slice(0, 19),
      status: 'DRAFT',
    },
  })
  await parseApiResponse<null>(response)
}

export async function updateDisclosureStatus(request: APIRequestContext, token: string, disclosureId: number, status: 'PUBLISHED' | 'ARCHIVED') {
  const response = await request.post(`${API_BASE_URL}/api/product-disclosures/${disclosureId}/status`, {
    headers: apiHeaders(token),
    data: { status },
  })
  await parseApiResponse<null>(response)
}

export async function getDisclosure(request: APIRequestContext, token: string, disclosureId: number) {
  const response = await request.get(`${API_BASE_URL}/api/product-disclosures/${disclosureId}`, {
    headers: apiHeaders(token),
  })
  const payload = await parseApiResponse<Record<string, unknown>>(response)
  return payload.data
}

function testDataExpect<T>(value: T, message: string): asserts value is NonNullable<T> {
  expect(Boolean(value), message).toBeTruthy()
}
