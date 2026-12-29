import type { ChartMetricItem, ChartTrendItem } from '@/types/common'
import { chartColors } from '@/utils/chartTheme'
import { hasChartListData } from '@/utils/chartData'
import { createBarOption, createMultiLineOption, createPieOption, createLineOption } from '@/utils/chartOptions'
import { businessEnumText } from '@/utils/format'
import type { EChartsOption } from 'echarts'

export const operationColors = chartColors.palette

export function hasListData(list?: unknown[] | null) {
  return hasChartListData(list)
}

type PieCenterText = string | { title?: string; value?: string }
interface PieOptionOverrides {
  radius?: [string, string]
  center?: [string, string]
  showLabel?: boolean
  showLegend?: boolean
  legendBottom?: number
  legendWidth?: string
}

function localizeMetricRows(data?: ChartMetricItem[] | null): ChartMetricItem[] {
  return (data || []).map((item) => {
    const source = item.name || item.code || ''
    return {
      ...item,
      name: source ? businessEnumText(source, '未分类') : '未分类',
    }
  })
}

export function metricPieOption(name: string, data?: ChartMetricItem[] | null, centerText?: PieCenterText, options?: PieOptionOverrides): EChartsOption {
  return createPieOption(name, localizeMetricRows(data), centerText, options)
}

export function trendLineOption(name: string, data?: ChartTrendItem[] | null, valueKey: 'value' | 'amount' = 'value'): EChartsOption {
  return createLineOption(name, data || [], valueKey)
}

export function metricBarOption(name: string, data?: ChartMetricItem[] | null, horizontal = true): EChartsOption {
  return createBarOption(name, localizeMetricRows(data), horizontal)
}

export function multiLineOption(series: Array<{ name: string; data: ChartTrendItem[]; valueKey?: 'value' | 'amount' }>): EChartsOption {
  return createMultiLineOption(series)
}
