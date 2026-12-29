import { describe, expect, it } from 'vitest'
import { drawdowns, monthlyChanges, periodMetrics } from './navMetrics'

describe('valuation periods',()=>{
  it('uses the actual previous month close, not the inception return',()=>{
    const rows=[{date:'2026-09-30',value:1.211792},{date:'2026-10-08',value:1.1},{date:'2026-10-30',value:0.998899}]
    expect(monthlyChanges(rows)).toHaveLength(1)
    expect(monthlyChanges(rows)[0].value).toBeCloseTo(-17.5684,4)
    expect(periodMetrics(rows,6)).toBeNull()
    expect(drawdowns(rows)[2].value).toBeCloseTo(-0.1756844,6)
  })
  it('shows no invented monthly figure when an intermediate month is missing',()=>{
    expect(monthlyChanges([{date:'2026-08-31',value:2},{date:'2026-10-30',value:1}])).toEqual([])
  })
  it('measures drawdown from the running peak and excludes deposits',()=>{
    const rows=[{date:'2026-01-31',value:1.25},{date:'2026-02-28',value:2},{date:'2026-03-31',value:1.5}]
    expect(periodMetrics(rows,1)?.ret).toBeCloseTo(-0.25)
    expect(periodMetrics(rows)?.peakLoss).toEqual(-0.25)
    expect(periodMetrics(rows)?.annual).toBeNull()
  })
})

