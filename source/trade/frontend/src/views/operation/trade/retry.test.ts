import { describe, expect, it, vi } from 'vitest'
import { createApp } from 'vue'
import { createMemoryHistory, createRouter } from 'vue-router'
import RetryHistory from './RetryHistory.vue'
import { retryInput, quantity, groupRetryHistory, type RetrySummary } from './retry'
import { progress } from './orderReview'

describe('差错补单', () => {
  it('只接受可补上限内、最多六位小数的正数', () => {
    for (const bad of ['', '0', '0.0000001', '-1', '1e2', '1,000', '250.01']) expect(retryInput(bad, 250)).not.toBe('')
    expect(retryInput(' 250.00 ', 250)).toBe('')
    expect(retryInput('40.000001', 40)).toContain('上限')
    expect(retryInput('0.000001', 40)).toBe('')
  })
  it('份额保留六位有效小数，缺证不同于成交零元', () => {
    expect(quantity(350.631136)).toBe('350.631136')
    expect(quantity(null)).toBe('—')
    expect(quantity(0)).toBe('0.00')
  })
  it('有部分成交和失败历史时，仅待交割的补单仍占用在途', () => {
    const attempts = ['FAILED','PARTIAL_CONFIRMED','REJECTED','SUBMITTED'].map((status,i) => ({
      orderId:i+2, wealthAccountId:17, status, orderType:'ERROR_RETRY', pendingCount: i===3 ? 1 : 0,
    }))
    expect(progress([{orderId:1,wealthAccountId:17,openErrorCount:1},...attempts])).toEqual({accounts:1,open:1,pending:1,retry:1})
  })
})

describe('差错来源与补单记录合并', () => {
  const source: RetrySummary = {
    errorId: 22, errorNo: 'ET22', orderId: 1, orderNo: 'TO1', deliveryId: 1, deliveryNo: 'ST1',
    originalResult: 'FAILED', direction: 'SELL', shareBased: true, active: true, complete: false,
    originalAmount: 104, firstAmount: 0, failedAmount: 104, failedShare: 100, filledAmount: 0, filledShare: 0,
    reservedAmount: 104, reservedShare: 100, remainingAmount: 0, remainingShare: 0, totalConfirmed: 0,
    attempts: [{ orderId: 2, orderNo: 'ER2', status: 'SUBMITTED', fundName: '华夏成长混合', fundCode: '000001',
      applyAmount: 104, applyShare: 100, deliveryId: 2, deliveryNo: 'ST2', result: 'PENDING' }],
  }
  it('用差错主键匹配，保留处理状态与完整补单链', () => {
    const record = { id: 22, errorNo: 'ET22', handleStatus: 'RESUBMITTED' }
    expect(groupRetryHistory([record], [source])).toEqual([{ key: 'record-22', record, summary: source }])
  })
  it('旧记录缺少主键时按单号匹配，不吞掉没有摘要的差错或单独返回的摘要', () => {
    const other = { ...source, errorId: 23, errorNo: 'ET23' }
    const entries = groupRetryHistory([{ errorNo: 'ET22' }, { id: 24 }], [other, source])
    expect(entries.map(e => [e.record?.id, e.summary?.errorId])).toEqual([[undefined, 22], [24, undefined], [undefined, 23]])
  })
  it('对账抽屉只出现一次差错单号，补单和交割状态独立显示，跳转带回原查询', async () => {
    const router = createRouter({ history: createMemoryHistory(), routes: [{ path: '/:path(.*)', component: { template: '<div />' } }] })
    const back = '/operation/reconciliation?deliveryId=1323'
    await router.push(back)
    const root = document.createElement('div')
    const app = createApp(RetryHistory, { summary: source, record: { id: 22, errorNo: 'ET22' }, showOrigin: true }).use(router)
    app.mount(root)
    try {
      expect(root.textContent?.match(/ET22/g)).toHaveLength(1)
      const values = Object.fromEntries(Array.from(root.querySelectorAll('dt'), term =>
        [term.textContent, term.nextElementSibling?.textContent?.trim()]))
      expect(values).toMatchObject({ 补单交易单号: 'ER2', 补单状态: '已提交', 二次交割单号: 'ST2', 交割状态: '待确认' })
      const trade = Array.from(root.querySelectorAll('button')).find(button => button.textContent === 'ER2')
      expect(trade).toBeDefined()
      trade!.click()
      await vi.waitFor(() => expect(router.currentRoute.value.path).toBe('/operation/trades/2'))
      expect(router.currentRoute.value.query.back).toBe(back)
    } finally { app.unmount() }
  })
  it('不同主键即使同号也不会串单', () => {
    expect(groupRetryHistory([{ id: 48, errorNo: 'ET22' }], [source])).toHaveLength(2)
  })
})
