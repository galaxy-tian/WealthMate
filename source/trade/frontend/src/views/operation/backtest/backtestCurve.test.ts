import { describe, expect, it } from 'vitest'
import { backtestCurve, compareChart, drawdownChart, navChart } from './backtestCurve'
import { hasOptionData } from '@/utils/chartData'

const detail = { backtestId: 26, startDate: '2026-01-01', endDate: '2026-12-15', initialAmount: 100, cumulativeReturn: 0.07, benchmarkReturn: 0.04 }
describe('回测净值与回撤', () => {
  it('只有汇总收益而无日记录时，净值和回撤均为空', () => {
    const points=backtestCurve([],detail)
    expect(points).toEqual([])
    expect(hasOptionData(navChart(points))).toBe(false)
    expect(hasOptionData(drawdownChart(points))).toBe(false)
  })
  it('按日期排列，真实数值优先，收益率及总资产可还原净值，回撤只换算一次', () => {
    const rows = [{ date: '2026-01-04', totalAsset: 99.5 }, { date: '2026-01-03', navValue: 1, benchmarkNav: 1.2, cumulativeReturn: 0.6 },
      { date: '2026-01-02', cumulativeReturn: 0, benchmarkReturn: 0, drawdown: 0 }]
    const points = backtestCurve(rows, detail)
    expect(points.map(p => p.value)).toEqual([1, 1, 0.995])
    expect(points.map(p => p.benchmark)).toEqual([1, 1.2, undefined])
    expect(points[2].drawdown).toBe(-0.005)
    expect(drawdownChart(points).series).toMatchObject([{ data: [0, 0, -0.5] }])
    expect(rows[0].date).toBe('2026-01-04')
  })
  it('两个回测区间错开时按日期取并集，不挪动其他任务的点', () => {
    const chart = compareChart({ navSeries: [
      { backtestId: 1, points: [{ date: '2026-03-01', navValue: 1 }] },
      { backtestId: 2, points: [{ date: '2026-03-02', navValue: 1.15 }] },
    ] })
    expect(chart.xAxis).toMatchObject({ data: ['2026-03-01', '2026-03-02'] })
    expect(chart.series).toMatchObject([{ data: [1, '-'] }, { data: ['-', 1.15] }])
  })
})
