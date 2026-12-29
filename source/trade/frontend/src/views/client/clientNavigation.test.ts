import { afterEach, expect, it, vi } from 'vitest'
import { createApp, nextTick, type App } from 'vue'
import { createMemoryHistory, createRouter, RouterView } from 'vue-router'
import ElementPlus from 'element-plus'
import RiskAssessmentView from './RiskAssessmentView.vue'
import RiskResultView from './RiskResultView.vue'
import ClientOrderListView from './ClientOrderListView.vue'
import DisclosureListView from './DisclosureListView.vue'
import { submitKycAssessment } from '@/api/kyc'
import { getClientDisclosures } from '@/api/clientDisclosureReport'

vi.mock('@/components/chart/BaseChart.vue', () => ({ default: () => null }))
vi.mock('@/components/form/SearchPanel.vue', () => ({ default: () => null }))
vi.mock('@/components/table/DataTable.vue', () => ({
  default: ({ rows }: { rows: { orderNo: string }[] }) => rows.map(row => row.orderNo).join(','),
}))
vi.mock('@/api/http', () => ({ default: { get: vi.fn(async () => ({data: {}})), put: vi.fn(async () => ({data:null})) } }))
vi.mock('@/api/currentClient', () => ({ currentCustomerList: async () => ({ data: { records: [{ id: 1, riskLevel: 'MEDIUM', assessmentStatus: 'VALID' }] } }) }))
vi.mock('@/api/kyc', () => ({
  getKycQuestions: async () => ({ data: Array.from({ length: 6 }, (_, index) => ({ id: index + 1, questionText: '测评问题' })) }),
  getKycOptions: async (questionId: number) => ({ data: [{ id: questionId * 10, optionText: '选项', score: 5 }] }),
  submitKycAssessment: vi.fn(async () => ({ data: { id: 2 } })),
}))
vi.mock('@/api/portfolio', () => ({ getClientProducts: async () => ({ data: { records: [] } }) }))
vi.mock('@/api/clientC2', () => ({
  getClientPositions: async () => ({ data: { records: [] } }),
  getClientHomeSummary: async () => ({ data: { assetSummary: { portfolioAsset: 100, availableCash: 35 } } }),
  getClientOrderSummary: async () => ({ data: { total: 2, processing: 1, confirmed: 1, abnormal: 0 } }),
  getClientOrders: async () => ({ data: { total: 2, pageNo: 1, records: [
    { orderNo: '委托甲', status: 'SUBMITTED' }, { orderNo: '委托乙', status: 'COMPLETED' },
  ] } }),
}))
vi.mock('@/api/clientDisclosureReport', () => ({
  getClientDisclosures: vi.fn(async () => ({ data: { total: 0, pageNo: 1, records: [] } })),
  getClientDisclosureStats: async () => ({ data: { total: 3, unread: 1, riskNotice: 1, investmentReport: 1, rebalanceNotice: 1 } }),
}))

let app: App
async function open(path: string) {
  const router = createRouter({ history: createMemoryHistory(), routes: [
    { path: '/client/risk-assessment', component: RiskAssessmentView },
    { path: '/client/risk-result', component: RiskResultView },
    { path: '/client/orders', component: ClientOrderListView },
    { path: '/client/disclosures', component: DisclosureListView },
  ] })
  await router.push(path)
  const root = document.createElement('div')
  document.body.append(root)
  app = createApp(RouterView).use(router).use(ElementPlus)
  app.mount(root)
  await nextTick()
  return { root, router }
}

afterEach(() => {
  app.unmount()
  document.body.replaceChildren()
  vi.clearAllMocks()
})

it('六题仅需三页，最后一页可提交，结果页四步全部为成功', async () => {
  const { root, router } = await open('/client/risk-assessment')
  await vi.waitFor(() => expect(root.querySelectorAll('.option-card')).toHaveLength(2))
  for (let page = 0; page < 3; page++) {
    const button = root.querySelector<HTMLButtonElement>('.question-actions button:last-child')!
    expect(button.textContent?.trim()).toBe(page === 2 ? '提交测评' : '下一步')
    expect(button.disabled).toBe(true)
    root.querySelectorAll<HTMLButtonElement>('.option-card').forEach(option => option.click())
    await nextTick()
    expect(button.disabled).toBe(false)
    button.click()
    await nextTick()
  }
  await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/client/risk-result'))
  expect(submitKycAssessment).toHaveBeenCalledTimes(1)
  expect(root.querySelectorAll('.el-step__title.is-success')).toHaveLength(4)
  expect(root.querySelectorAll('.el-step__head.is-success')).toHaveLength(4)
  expect(root.querySelector('.allocation-summary')?.textContent).toContain('100.00')
})

it('委托卡可按汇总状态跳转，浏览器后退恢复之前的筛选', async () => {
  const { root, router } = await open('/client/orders')
  const select = (title: string) => root.querySelector<HTMLButtonElement>(`button[aria-label="${title}"]`)!.click()
  select('处理中')
  await vi.waitFor(() => expect(router.currentRoute.value.query.orderStatus).toBe('GROUP_PROCESSING'))
  expect(root.textContent).toContain('委托甲')
  expect(root.textContent).not.toContain('委托乙')
  select('已确认')
  await vi.waitFor(() => expect(root.textContent).toContain('委托乙'))
  expect(root.textContent).not.toContain('委托甲')
  router.back()
  await vi.waitFor(() => expect(root.textContent).toContain('委托甲'))
  expect(root.textContent).not.toContain('委托乙')
})

it('披露卡切换时清除上一个分类的条件', async () => {
  const { root } = await open('/client/disclosures')
  for (const [title, readStatus, disclosureType] of [
    ['未读披露', 'UNREAD', undefined], ['风险提示', undefined, 'RISK_NOTICE'],
    ['调仓通知', undefined, 'REBALANCE_NOTICE'], ['全部披露', undefined, undefined],
  ]) {
    root.querySelector<HTMLButtonElement>(`button[aria-label="${title}"]`)!.click()
    await vi.waitFor(() => expect(getClientDisclosures).toHaveBeenLastCalledWith(expect.objectContaining({ readStatus, disclosureType, pageNo: 1 })))
  }
})
