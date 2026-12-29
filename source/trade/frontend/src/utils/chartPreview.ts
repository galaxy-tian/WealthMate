import type { EChartsOption, SeriesOption } from 'echarts'
import { hasOptionData, hasSeriesData } from './chartData'

const asSeries = (option?: EChartsOption | null): SeriesOption[] =>
  Array.isArray(option?.series) ? option.series : option?.series ? [option.series] : []

// 只有一个点时，隐藏标记的折线没有任何可见部分。
function showSinglePoint(option: EChartsOption): EChartsOption {
  let changed = false
  const series = asSeries(option).map(item => {
    if (item.type !== 'line' || !Array.isArray(item.data) || item.data.filter(x => hasSeriesData([x])).length !== 1) return item
    changed = true
    return { ...item, symbol: 'circle', symbolSize: 8, showSymbol: true, showAllSymbol: true }
  })
  return changed ? { ...option, series } : option
}

// A present series can contain a genuine zero, but an absent series has no price path.
export function displayChart(option: EChartsOption | null | undefined, empty: boolean) {
  return !empty && option && hasOptionData(option) ? showSinglePoint(option) : null
}
