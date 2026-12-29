import { describe, expect, it } from 'vitest'
import type { RebalanceTaskDetail } from '@/types/rebalanceMonitor'
import { hasOptionData } from '@/utils/chartData'
import { suggestedAmount, tradeAmountChart, tradeAmountRows, weightComparisonRows } from './tradeAmountChart'

function task(data: Partial<RebalanceTaskDetail> = {}): RebalanceTaskDetail {
  return { taskId: 2107, details: [], comparisons: [], ...data }
}

describe('再平衡建议交易金额', () => {
  it('全部保持时分开展示零建议和目标市值差额，不把差额计入建议金额', () => {
    const original = task({
      totalAsset: 10000, estimatedBuyAmount: 0, estimatedSellAmount: 0,
      details: [
        { fundId: 1, adjustmentDirection: 'HOLD', currentMarketValue: '4979.32', targetMarketValue: 5000, estimateAmount: 20.68 },
        { fundId: 2, tradeDirection: 'HOLD', currentWeight: '0.502068', targetWeight: '0.5' },
      ],
    })
    const option = tradeAmountChart(original)
    expect(hasOptionData(option)).toBe(true)
    expect(option.series).toMatchObject([
      { name: '建议交易 0.00 元', type: 'line', data: [0, 0] },
      { name: '目标配置差额（元）', type: 'bar', data: [20.68, -20.68] },
    ])
    expect(original.details[0].estimateAmount).toBe(20.68)
  })

  it('买卖方向对应正负金额，旧估算值不能覆盖明确的零值', () => {
    const data = task({ details: [
      { fundId: 1, adjustmentDirection: 'BUY', adjustmentAmount: '500' },
      { fundId: 2, tradeDirection: 'SELL', estimateAmount: 300 },
      { fundId: 3, adjustmentAmount: '0.00', estimateAmount: 12 },
    ] })
    expect(suggestedAmount(data.details[2])).toBe(0)
    expect(tradeAmountChart(data).series).toMatchObject([
      { type: 'bar', data: [{ value: 500 }, { value: -300 }, { value: 0 }] },
    ])
  })

  it('按基金匹配调仓快照，目标清仓权重为零时仍能正确计算差额', () => {
    const data = task({ totalAsset: 200, details: [{ fundId: 3, adjustmentDirection: 'HOLD', targetWeight: 0 }],
      comparisons: [{ fundId: 1, beforeMarketValue: 777 }, { fundId: 3, fundName: '成长精选', beforeWeight: 0.1, targetWeight: 0.2 }],
    })
    expect(tradeAmountRows(data)).toEqual([{ name: '成长精选', amount: 0, gap: -20 }])
  })

  it('同一基金有不同账户买卖时展示双向总额', () => {
    const data = task({details:[{fundId:1,tradeDirection:'MIXED',estimateAmount:421.2}]})
    expect(tradeAmountChart(data).series).toMatchObject([
      { type:'bar',data:[{value:421.2,label:{formatter:'双向'}}] },
    ])
  })

  it('没有配置差额时仍绘制零点和金额标签', () => {
    const option = tradeAmountChart(task({ details: [{ fundId: 1, adjustmentDirection: 'HOLD' }] }))
    expect(option.series).toMatchObject([{ type: 'line', data: [0], label: { show: true, formatter: '0.00' } }])
  })

  it('明细缺失时只使用已有买卖汇总；无任何金额时不虚构交易', () => {
    const data = task({ estimatedBuyAmount: 120, estimatedSellAmount: '98.5' })
    expect(tradeAmountChart(data).series).toMatchObject([{ type: 'bar', data: [{ value: 120 }, { value: -98.5 }] }])
    expect(hasOptionData(tradeAmountChart(task({ details: [{ fundId: 1 }] })))).toBe(false)
    expect(hasOptionData(tradeAmountChart())).toBe(false)
  })
})

describe('单户方案持仓对照', () => {
  it('未交割时用方案明细绘制当前与目标，保留真实市值，不生成调仓后数据', () => {
    const source = task({ totalAsset: 1140, details: [
      { fundId: 1, currentWeight: '0.912281', currentMarketValue: 1040, targetWeight: 1 },
      { fundId: 2, oldWeight: 0, newWeight: 0.25 },
    ] })
    const rows = weightComparisonRows(source)
    expect(rows[0]).toMatchObject({ beforeWeight: '0.912281', targetWeight: 1, beforeMarketValue: 1040, targetMarketValue: 1140 })
    expect(rows[1]).toMatchObject({ beforeWeight: 0, beforeMarketValue: 0, targetMarketValue: 285 })
    expect(rows[0]).not.toHaveProperty('afterWeight')
    expect(source.comparisons).toEqual([])
  })

  it('保留快照，不用建议权重覆盖实际成交', () => {
    const source = task({ details: [{ fundId: 1, currentWeight: 0.9, targetWeight: 1 }],
      comparisons: [{ fundId: 1, beforeWeight: 0.91, afterWeight: 0.99, targetWeight: 1 }] })
    expect(weightComparisonRows(source)).toEqual(source.comparisons)
  })
})
