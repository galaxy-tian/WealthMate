import { expect, type APIRequestContext } from '@playwright/test'
import { API_BASE_URL, apiHeaders } from './auth'
import {
  configureE2EHoldings,
  configureE2ERule,
  createE2EProduct,
  decideApproval,
  getSafeFunds,
  listProduct,
  parseApiResponse,
  submitApproval,
  type E2EProduct,
} from './testData'

interface PageResult<T> {
  records: T[]
  total: number
  pageNo: number
  pageSize: number
}

interface Customer {
  id: number
  customerNo: string
  customerName: string
}

interface AgreementTemplate {
  id: number
}

interface InvestmentAgreement {
  id: number
  agreementId?: number
}

interface WealthAccount {
  wealthAccountId: number
  availableCash?: number | string
  totalAsset?: number | string
}

interface KycQuestion {
  id: number
}

interface KycOption {
  id: number
  score?: number | string | null
}

export interface E2ETradeContext {
  runId: string
  product: E2EProduct
  customer: Customer
  agreementId: number
  wealthAccountId: number
}

export interface TradeOrder {
  orderId: number
  orderNo?: string
  productId: number
  wealthAccountId: number
  orderType: string
  status: string
}

export interface AccountPosition {
  positionId: number
  wealthAccountId: number
  fundId: number
  marketValue?: number | string
  shareAmount?: number | string
}

export interface TradeErrorTask {
  errorTaskId: number
  errorTaskNo?: string
  originalOrderId: number
  originalFundId: number
  replacementFundId?: number | null
  status: string
}

export async function prepareTradeContext(
  request: APIRequestContext,
  token: string,
  runId: string,
): Promise<E2ETradeContext> {
  const product = await prepareListedE2EProduct(request, token, runId)
  const customer = await createE2ECustomer(request, token, runId)
  await ensureHighRiskAssessment(request, token, customer.id, runId)
  await ensureSuitabilityPassed(request, token, customer.id, product.productId)
  const agreementId = await signE2EAgreement(request, token, customer.id, product.productId, runId)
  const wealthAccountId = await openE2EWealthAccount(request, token, customer.id, product.productId, agreementId)
  return { runId, product, customer, agreementId, wealthAccountId }
}

export async function prepareListedE2EProduct(request: APIRequestContext, token: string, runId: string) {
  const product = await createE2EProduct(request, token, runId)
  await configureE2EHoldings(request, token, product.productId)
  await configureE2ERule(request, token, product.productId)
  const approvalId = await submitApproval(request, token, product.productId)
  await decideApproval(request, token, approvalId, 'APPROVED')
  await listProduct(request, token, product.productId)
  return product
}

export async function createBuyOrder(
  request: APIRequestContext,
  token: string,
  context: E2ETradeContext,
  amount = 2000,
) {
  const response = await request.post(`${API_BASE_URL}/api/client/trades/buy`, {
    headers: apiHeaders(token),
    data: {
      customerId: context.customer.id,
      productId: context.product.productId,
      wealthAccountId: context.wealthAccountId,
      amount,
    },
  })
  const payload = await parseApiResponse<number>(response)
  expect(Number(payload.data), 'buy order id should be returned').toBeGreaterThan(0)
  return Number(payload.data)
}

export async function createRedeemOrder(
  request: APIRequestContext,
  token: string,
  context: E2ETradeContext,
  amount = 500,
) {
  const response = await request.post(`${API_BASE_URL}/api/client/trades/redeem`, {
    headers: apiHeaders(token),
    data: {
      customerId: context.customer.id,
      productId: context.product.productId,
      wealthAccountId: context.wealthAccountId,
      amount,
    },
  })
  const payload = await parseApiResponse<number>(response)
  expect(Number(payload.data), 'redeem order id should be returned').toBeGreaterThan(0)
  return Number(payload.data)
}

export async function confirmDelivery(
  request: APIRequestContext,
  token: string,
  orderId: number,
  result: 'SUCCESS' | 'FAILED',
  runId: string,
) {
  const response = await request.post(`${API_BASE_URL}/api/delivery-orders/mock-confirm`, {
    headers: apiHeaders(token),
    data: {
      orderId,
      result,
      errorCode: result === 'FAILED' ? 'ERR_SETTLEMENT_RETRY' : undefined,
      errorReason: result === 'FAILED' ? '交收异常待运营处理。' : undefined,
    },
  })
  await parseApiResponse<null>(response)
}

export async function getTradeOrder(request: APIRequestContext, token: string, orderId: number) {
  const response = await request.get(`${API_BASE_URL}/api/trade-orders/${orderId}`, {
    headers: apiHeaders(token),
  })
  const payload = await parseApiResponse<TradeOrder>(response)
  return payload.data
}

export async function getTradeOrdersByAccount(
  request: APIRequestContext,
  token: string,
  wealthAccountId: number,
  orderType?: string,
) {
  const params = new URLSearchParams({
    wealthAccountId: String(wealthAccountId),
    pageNo: '1',
    pageSize: '50',
  })
  if (orderType) params.set('orderType', orderType)
  const response = await request.get(`${API_BASE_URL}/api/trade-orders?${params.toString()}`, {
    headers: apiHeaders(token),
  })
  const payload = await parseApiResponse<PageResult<TradeOrder>>(response)
  return payload.data.records
}

export async function getPositions(request: APIRequestContext, token: string, wealthAccountId: number) {
  const response = await request.get(`${API_BASE_URL}/api/wealth-accounts/${wealthAccountId}/positions`, {
    headers: apiHeaders(token),
  })
  const payload = await parseApiResponse<AccountPosition[]>(response)
  return payload.data
}

export async function getTransactionFlows(
  request: APIRequestContext,
  token: string,
  wealthAccountId: number,
) {
  const response = await request.get(`${API_BASE_URL}/api/transaction-flows?accountId=${wealthAccountId}&pageNo=1&pageSize=50`, {
    headers: apiHeaders(token),
  })
  const payload = await parseApiResponse<PageResult<Record<string, unknown>>>(response)
  return payload.data.records
}

export async function getErrorTasksByOrder(request: APIRequestContext, token: string, orderId: number) {
  const response = await request.get(`${API_BASE_URL}/api/error-tasks?originalOrderId=${orderId}&pageNo=1&pageSize=20`, {
    headers: apiHeaders(token),
  })
  const payload = await parseApiResponse<PageResult<TradeErrorTask>>(response)
  return payload.data.records
}

export async function replaceErrorTaskFund(
  request: APIRequestContext,
  token: string,
  errorTask: TradeErrorTask,
) {
  const funds = await getSafeFunds(request, token, 5)
  const replacement = funds.find((fund) => fund.fundId !== errorTask.originalFundId) || funds[0]
  expect(replacement?.fundId, 'replacement fund should be available').toBeTruthy()
  const response = await request.post(`${API_BASE_URL}/api/error-tasks/replace-fund`, {
    headers: apiHeaders(token),
    data: {
      errorTaskId: errorTask.errorTaskId,
      replacementFundId: replacement.fundId,
    },
  })
  await parseApiResponse<null>(response)
  return replacement.fundId
}

export async function resubmitErrorTask(request: APIRequestContext, token: string, errorTaskId: number) {
  const response = await request.post(`${API_BASE_URL}/api/error-tasks/${errorTaskId}/resubmit`, {
    headers: apiHeaders(token),
  })
  const payload = await parseApiResponse<{ orderId: number }>(response)
  expect(Number(payload.data.orderId), 'resubmitted order id should be returned').toBeGreaterThan(0)
  return Number(payload.data.orderId)
}

export async function createReplacedErrorTask(
  request: APIRequestContext,
  token: string,
  context: E2ETradeContext,
  runId: string,
) {
  const failedOrderId = await createBuyOrder(request, token, context, 2000)
  await confirmDelivery(request, token, failedOrderId, 'FAILED', runId)
  const tasks = await getErrorTasksByOrder(request, token, failedOrderId)
  const task = tasks[0]
  expect(task, 'failed settlement should create an error task').toBeTruthy()
  await replaceErrorTaskFund(request, token, task)
  const replaced = (await getErrorTasksByOrder(request, token, failedOrderId))[0]
  expect(replaced.status, 'error task should become REPLACED before resubmit').toBe('REPLACED')
  return replaced
}

async function createE2ECustomer(request: APIRequestContext, token: string, runId: string): Promise<Customer> {
  const customerNo = `CUST${runId.replace(/\D/g, '').slice(-12).padStart(12, '0')}`.slice(0, 64)
  const customerName = '客户张明'
  const response = await request.post(`${API_BASE_URL}/api/customers`, {
    headers: apiHeaders(token),
    data: {
      customerNo,
      customerName,
      mobile: uniqueMobile(runId),
      email: `${runId.toLowerCase()}@qa.local`,
      age: 36,
      region: '华东地区',
      riskLevel: 'HIGH',
      status: 'ACTIVE',
    },
  })
  const payload = await parseApiResponse<number>(response)
  return {
    id: Number(payload.data),
    customerNo,
    customerName,
  }
}

async function ensureHighRiskAssessment(
  request: APIRequestContext,
  token: string,
  customerId: number,
  runId: string,
) {
  const questionsResponse = await request.get(`${API_BASE_URL}/api/customer-kyc/questions`, {
    headers: apiHeaders(token),
  })
  const questionsPayload = await parseApiResponse<KycQuestion[]>(questionsResponse)
  let questions = questionsPayload.data
  if (!questions.length) {
    const questionResponse = await request.post(`${API_BASE_URL}/api/customer-kyc/questions`, {
      headers: apiHeaders(token),
      data: {
        questionCode: `${runId}_KYC_Q`.slice(0, 64),
        questionText: '投资经验与风险承受能力确认',
        questionType: 'SINGLE',
        sortNo: 1,
        status: 'TEST',
      },
    })
    const questionPayload = await parseApiResponse<number>(questionResponse)
    questions = [{ id: Number(questionPayload.data) }]
  }

  const answers = []
  for (const question of questions) {
    const optionsResponse = await request.get(`${API_BASE_URL}/api/customer-kyc/options?questionId=${question.id}`, {
      headers: apiHeaders(token),
    })
    const optionsPayload = await parseApiResponse<KycOption[]>(optionsResponse)
    let options = optionsPayload.data
    if (!options.length) {
      const optionResponse = await request.post(`${API_BASE_URL}/api/customer-kyc/options`, {
        headers: apiHeaders(token),
        data: {
          questionId: question.id,
          optionCode: `${runId}_KYC_A`.slice(0, 64),
          optionText: '能够承受较高净值波动',
          score: 100,
          sortNo: 1,
          status: 'ACTIVE',
        },
      })
      const optionPayload = await parseApiResponse<number>(optionResponse)
      options = [{ id: Number(optionPayload.data), score: 100 }]
    }
    const option = options
      .slice()
      .sort((left, right) => Number(right.score || 0) - Number(left.score || 0))[0]
    answers.push({
      questionId: question.id,
      optionId: option.id,
      answerText: '风险测评答案',
    })
  }

  const response = await request.post(`${API_BASE_URL}/api/customer-kyc/assessments`, {
    headers: apiHeaders(token),
    data: { customerId, answers },
  })
  await parseApiResponse<Record<string, unknown>>(response)
}

async function ensureSuitabilityPassed(request: APIRequestContext, token: string, customerId: number, productId: number) {
  const response = await request.post(`${API_BASE_URL}/api/suitability-checks/check`, {
    headers: apiHeaders(token),
    data: {
      customerId,
      productId,
      customerConfirmed: true,
    },
  })
  const payload = await parseApiResponse<{ checkResult?: string }>(response)
  expect(payload.data.checkResult, 'suitability should pass with customer confirmation').toBe('PASS')
}

async function signE2EAgreement(
  request: APIRequestContext,
  token: string,
  customerId: number,
  productId: number,
  runId: string,
) {
  const template = await ensureAgreementTemplate(request, token, runId)
  const response = await request.post(`${API_BASE_URL}/api/investment-agreements/sign`, {
    headers: apiHeaders(token),
    data: {
      customerId,
      productId,
      templateId: template.id,
      remark: '客户已完成线上协议签署。',
    },
  })
  const payload = await parseApiResponse<InvestmentAgreement>(response)
  const agreementId = Number(payload.data.id || payload.data.agreementId)
  expect(agreementId, 'signed agreement id should be returned').toBeGreaterThan(0)
  return agreementId
}

async function ensureAgreementTemplate(
  request: APIRequestContext,
  token: string,
  runId: string,
): Promise<AgreementTemplate> {
  const listResponse = await request.get(`${API_BASE_URL}/api/agreement-templates?status=ACTIVE&pageNo=1&pageSize=1`, {
    headers: apiHeaders(token),
  })
  const listPayload = await parseApiResponse<PageResult<AgreementTemplate>>(listResponse)
  const existing = listPayload.data.records[0]
  if (existing) return existing

  const response = await request.post(`${API_BASE_URL}/api/agreement-templates`, {
    headers: apiHeaders(token),
    data: {
      templateCode: 'AGR_TPL_QA',
      templateName: '智能投顾服务协议',
      templateContent: '客户确认已阅读并理解智能投顾服务协议、风险揭示书及相关业务规则。',
      version: '1.0.0',
      status: 'ACTIVE',
    },
  })
  const payload = await parseApiResponse<number>(response)
  return { id: Number(payload.data) }
}

async function openE2EWealthAccount(
  request: APIRequestContext,
  token: string,
  customerId: number,
  productId: number,
  agreementId: number,
) {
  const response = await request.post(`${API_BASE_URL}/api/wealth-accounts/open`, {
    headers: apiHeaders(token),
    data: {
      customerId,
      productId,
      agreementId,
      initialAmount: 50000,
    },
  })
  const payload = await parseApiResponse<number>(response)
  expect(Number(payload.data), 'wealth account id should be returned').toBeGreaterThan(0)
  return Number(payload.data)
}

function uniqueMobile(runId: string) {
  const digits = runId.replace(/\D/g, '').slice(-10).padStart(10, '0')
  return `1${digits}`
}
