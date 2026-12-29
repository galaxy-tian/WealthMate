import type { EChartsOption, SeriesOption } from 'echarts'

export const chartEmptyTexts = {
  default: '暂无图表数据',
  return: '暂无收益数据',
  disclosure: '暂无披露统计数据',
  invalidSeries: '暂无有效图表序列',
}

export function hasChartListData(list?: unknown[] | null) {
  return Array.isArray(list) && list.length > 0
}

export function hasMetricData(list?: Array<{ value?: unknown }> | null) {
  return hasChartListData(list) && list!.some((item) => Number(item?.value) !== 0 && Number.isFinite(Number(item?.value)))
}

export function hasTrendData(list?: Array<{ value?: unknown; amount?: unknown }> | null) {
  return hasChartListData(list) && list!.some((item) => Number.isFinite(Number(item?.amount ?? item?.value)))
}

function numericDatum(value: unknown): boolean {
  if (Array.isArray(value)) return value.some(numericDatum)
  if (value && typeof value === 'object' && 'value' in value) return numericDatum(value.value)
  if (typeof value === 'string' && !value.trim()) return false
  return (typeof value === 'number' || typeof value === 'string') && Number.isFinite(Number(value))
}

export function hasSeriesData(data?: unknown): boolean {
  return Array.isArray(data) && data.some(numericDatum)
}

export function hasOptionData(option?: EChartsOption | null): boolean {
  if (!option) return false
  const series = option.series as SeriesOption | SeriesOption[] | undefined
  const rows = Array.isArray(series) ? series : series ? [series] : []
  return rows.some((item) => hasSeriesData((item as { data?: unknown }).data))
}
