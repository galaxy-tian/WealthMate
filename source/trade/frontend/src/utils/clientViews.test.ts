import { describe, expect, it } from 'vitest'
import type { ClientOrderListItem, ClientOrderQuery } from '@/types/clientC2'
import { assessmentPages } from './assessmentPages'
import { orderGroupPage } from './clientOrderGroups'
import { heldProducts, positionCurve } from './positionCurve'

describe('测评问卷', () => {
  it.each([0, 1, 2, 3, 4, 6, 8, 10, 12, 13])('%i 道题逐题出现一次且没有空白步骤', count => {
    const questions = Array.from({ length: count }, (_, index) => index + 1)
    const pages = assessmentPages(questions)
    expect(pages).toHaveLength(Math.min(count, 3))
    expect(pages.flatMap(page => page.questions)).toEqual(questions)
    for (const page of pages) {
      expect(page.questions[0]).toBe(page.start + 1)
    }
  })
})

describe('委托概览', () => {
  const statuses = ['PENDING_APPROVAL', 'FAILED', 'CONFIRMED', 'CREATED', 'SUCCESS', 'CANCELED', 'PROCESSING', 'CANCELLED', 'COMPLETED', 'EXECUTING', 'REJECTED', 'SUBMITTED', 'PARTIAL_CONFIRMED']
  const read = async ({ orderStatus, productId, pageNo = 1 }: ClientOrderQuery) => {
    expect(orderStatus).toBeUndefined()
    expect(productId).toBe(5)
    const records = statuses.slice((pageNo - 1) * 5, pageNo * 5).map(status => ({ status } as ClientOrderListItem))
    return { data: { records, pageNo, total: statuses.length, pageSize: 5 } }
  }
  it.each([
    ['GROUP_ABNORMAL', ['FAILED', 'CANCELED', 'CANCELLED', 'REJECTED']],
    ['GROUP_CONFIRMED', ['CONFIRMED', 'SUCCESS', 'COMPLETED']],
    ['GROUP_PROCESSING', ['PENDING_APPROVAL', 'CREATED', 'PROCESSING', 'EXECUTING', 'SUBMITTED']],
  ] as const)('%s 包含所有后台页并保留时间顺序', async (orderStatus, expected) => {
    const result = await orderGroupPage({ productId: 5, orderStatus }, read)
    expect(result.records.map(row => row.status)).toEqual(expected)
    expect(result.total).toBe(expected.length)
  })
  it('先分组后分页，明细状态仍由接口筛选', async () => {
    const result = await orderGroupPage({ productId: 5, orderStatus: 'GROUP_CONFIRMED', pageNo: 2, pageSize: 2 }, read)
    expect(result.records.map(row => row.status)).toEqual(['COMPLETED'])
    expect(result.total).toBe(3)
    const exact = { orderStatus: 'SUBMITTED', pageNo: 2, pageSize: 10 }
    await orderGroupPage(exact, async query => {
      expect(query).toEqual(exact)
      return { data: { records: [], total: 0, pageNo: 2, pageSize: 10 } }
    })
  })
})

describe('持仓图表', () => {
  const last = { date: '2026-12-21', marketValue: 110, accumulatedIncome: 10, dailyIncome: -2, productNav: 1.1, returnRate: 10 }
  it('多日真实记录原样返回', () => {
    const snapshots = [{ ...last, date: '2026-12-18' }, last]
    expect(positionCurve(snapshots)).toEqual(snapshots)
  })
  it('只有一个估值日或没有快照时不补点', () => {
    expect(positionCurve([last])).toEqual([last])
    expect(positionCurve([])).toEqual([])
  })
  it('按估值日排序，同一天保留最新记录，原始快照不变', () => {
    const first = { ...last, date: '2026-12-18' }
    const rows = [{ ...last, marketValue: 9 }, first, last]
    expect(positionCurve(rows)).toEqual([first, last])
    expect(rows[0].marketValue).toBe(9)
  })
  it('同一产品合并持仓市值，零市值账户不计入产品数', () => {
    const first = { productId: 1, productName: 'A', productCode: 'P1', marketValue: 20 }
    expect(heldProducts([first, { ...first, marketValue: 50 }, { ...first, productId: 2, marketValue: 0 }]))
      .toEqual([{ ...first, marketValue: 70 }])
    expect(first.marketValue).toBe(20)
  })
})
