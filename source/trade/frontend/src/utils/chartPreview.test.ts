import { describe, expect, it } from 'vitest'
import { hasSeriesData } from './chartData'
import { displayChart } from './chartPreview'

describe('图表展示层', () => {
  it('缺少配置或主动标记无数据时不生成曲线', () => {
    expect(displayChart(null, false)).toBeNull()
    expect(displayChart({series:[{type:'line', data:[1,2]}]}, true)).toBeNull()
  })
  it.each(['pie', 'line', 'bar', 'scatter', 'radar'] as const)('空的 %s 显示空状态', type => {
    const option = { series: [{ type, data: [] }] }
    expect(displayChart(option, false)).toBeNull()
    expect(option.series[0].data).toEqual([])
  })
  it('分类存在也不能补造偏离数值', () => {
    const labels = ['基金甲', '基金乙', '基金丙']
    const option = { yAxis: { type: 'category' as const, data: labels }, series: [{ type: 'bar' as const, data: [] }] }
    expect(displayChart(option,false)).toBeNull()
    expect(option.series[0].data).toEqual([])
  })
  it('单点折线显示圆点，零值不替换，缺失占位不当做零', () => {
    const option = { series: [{ type: 'line' as const, symbol: 'none', data: ['-', 0, '-'] }] }
    const displayed = displayChart(option, false)
    expect(displayed?.series).toMatchObject([{ symbol: 'circle', data: ['-', 0, '-'] }])
    expect(option.series[0].symbol).toBe('none')
    expect(hasSeriesData([null, NaN, '', '-', { value: null }])).toBe(false)
    expect(hasSeriesData([{ value: [0, 0] }])).toBe(true)
  })
})
