import type { EChartsOption } from 'echarts'
import type { ChartMetricItem, ChartTrendItem } from '@/types/common'
import { toNumber } from '@/utils/format'
import { chartColors, chartTheme } from '@/utils/chartTheme'

type ValueKey = 'value' | 'amount'
type PieCenterText = string | { title?: string; value?: string }
interface PieOptionOverrides {
  radius?: [string, string]
  center?: [string, string]
  showLabel?: boolean
  showLegend?: boolean
  legendBottom?: number
  legendWidth?: string
}

function baseTooltip(trigger: 'axis' | 'item' = 'axis') {
  return {
    ...chartTheme.tooltip,
    trigger,
  }
}

function baseCategoryAxis(data: string[], boundaryGap = true) {
  return {
    type: 'category' as const,
    data,
    boundaryGap,
    ...chartTheme.axis,
  }
}

function baseValueAxis(name?: string) {
  return {
    type: 'value' as const,
    name,
    ...chartTheme.axis,
  }
}

export function createEmptyChartOption(text = chartTheme.empty.text): EChartsOption {
  return {
    color: chartColors.palette,
    title: {
      text,
      left: 'center',
      top: 'middle',
      textStyle: {
        color: chartTheme.empty.color,
        fontSize: 13,
        fontWeight: 500,
      },
    },
    xAxis: { show: false },
    yAxis: { show: false },
    series: [],
  }
}

export function createLineOption(
  name: string,
  rows: ChartTrendItem[] = [],
  valueKey: ValueKey = 'value',
  options: { area?: boolean; color?: string; smooth?: boolean } = {},
): EChartsOption {
  return {
    color: [options.color || chartColors.operationPrimary],
    tooltip: baseTooltip('axis'),
    grid: chartTheme.grid,
    xAxis: baseCategoryAxis(rows.map((item) => String(item.date || '')), false),
    yAxis: baseValueAxis(),
    series: [
      {
        name,
        type: 'line',
        smooth: options.smooth ?? true,
        showSymbol: rows.length < 12,
        symbolSize: 5,
        lineStyle: { width: 2.5 },
        areaStyle: options.area === false ? undefined : { opacity: 0.12 },
        data: rows.map((item) => toNumber(item[valueKey] ?? item.value)),
      },
    ],
  }
}

export function createAreaLineOption(name: string, rows: ChartTrendItem[] = [], valueKey: ValueKey = 'value') {
  return createLineOption(name, rows, valueKey, { area: true })
}

export function createMultiLineOption(series: Array<{ name: string; data: ChartTrendItem[]; valueKey?: ValueKey }>): EChartsOption {
  const dates = Array.from(new Set(series.flatMap((item) => item.data.map((point) => String(point.date || '')))))
  return {
    color: chartColors.palette,
    tooltip: baseTooltip('axis'),
    legend: { ...chartTheme.legend, top: 0 },
    grid: { ...chartTheme.grid, top: 48 },
    xAxis: baseCategoryAxis(dates, false),
    yAxis: baseValueAxis(),
    series: series.map((line) => ({
      name: line.name,
      type: 'line',
      smooth: true,
      symbolSize: 5,
      lineStyle: { width: 2.4 },
      data: dates.map((date) => {
        const point = line.data.find((item) => String(item.date || '') === date)
        return toNumber(point?.[line.valueKey || 'value'] ?? point?.value)
      }),
    })),
  }
}

export function createBarOption(name: string, rows: ChartMetricItem[] = [], horizontal = false): EChartsOption {
  const labels = rows.map((item) => item.name || item.code || '未分类')
  const values = rows.map((item) => toNumber(item.value))
  return {
    color: [chartColors.operationPrimary],
    tooltip: baseTooltip('axis'),
    grid: {
      ...chartTheme.grid,
      left: horizontal ? 72 : 44,
      bottom: horizontal ? 28 : 42,
      top: 30,
    },
    xAxis: horizontal ? baseValueAxis() : baseCategoryAxis(labels),
    yAxis: horizontal ? baseCategoryAxis(labels) : baseValueAxis(),
    series: [
      {
        name,
        type: 'bar',
        barWidth: 18,
        itemStyle: { borderRadius: 0 },
        data: values,
      },
    ],
  }
}

function normalizePieName(item: ChartMetricItem) {
  return item.name || item.code || '未分类'
}

function truncateLegendName(name: string) {
  return name.length > 12 ? `${name.slice(0, 11)}...` : name
}

function centerGraphic(centerText?: PieCenterText): EChartsOption['graphic'] {
  if (!centerText) return []
  const title = typeof centerText === 'string' ? '' : String(centerText.title || '')
  const value = typeof centerText === 'string' ? centerText : String(centerText.value || '')
  if (!value) return []
  const compactSize = value.length > 14 ? 15 : value.length > 11 ? 17 : 20
  const items = []
  if (title) {
    items.push({
      type: 'text',
      left: 'center',
      top: '34%',
      silent: true,
      style: {
        text: title,
        textAlign: 'center',
        fill: '#64748b',
        fontSize: 12,
        fontWeight: 600,
      },
    })
  }
  items.push({
    type: 'text',
    left: 'center',
    top: title ? '42%' : '38%',
    silent: true,
    style: {
      text: value,
      textAlign: 'center',
      fill: '#211d32',
      fontSize: compactSize,
      fontWeight: 800,
    },
  })
  return items as EChartsOption['graphic']
}

export function createPieOption(name: string, rows: ChartMetricItem[] = [], centerText?: PieCenterText, options: PieOptionOverrides = {}): EChartsOption {
  const data = rows.map((item) => ({
    name: normalizePieName(item),
    value: toNumber(item.value),
  }))
  const scrollLegend = data.length > 6
  const showLabel = options.showLabel ?? data.length <= 4
  return {
    color: chartColors.palette,
    tooltip: {
      ...baseTooltip('item'),
      formatter: (params: any) => {
        const marker = params.marker || ''
        const percent = Number.isFinite(params.percent) ? `${params.percent}%` : '-'
        return `${marker}${params.name}<br/>${name}：${params.value}<br/>占比：${percent}`
      },
    },
    legend: {
      ...chartTheme.legend,
      show: options.showLegend ?? true,
      type: scrollLegend ? 'scroll' : 'plain',
      orient: 'horizontal',
      left: 'center',
      bottom: options.legendBottom ?? 4,
      width: options.legendWidth || '88%',
      itemGap: 12,
      formatter: (legendName: string) => truncateLegendName(legendName),
    },
    graphic: centerGraphic(centerText),
    series: [
      {
        name,
        type: 'pie',
        radius: options.radius || ['42%', '67%'],
        center: options.center || ['50%', '43%'],
        avoidLabelOverlap: true,
        label: {
          show: showLabel,
          formatter: (params: any) => `${params.name}\n${params.percent}%`,
          color: chartColors.neutral,
          fontSize: 11,
          lineHeight: 15,
        },
        labelLine: {
          show: showLabel,
          length: 8,
          length2: 6,
        },
        data,
      },
    ],
  }
}

export function createScatterOption(
  name: string,
  data: Array<[number, number]> = [],
  options: { xName?: string; yName?: string; color?: string } = {},
): EChartsOption {
  return {
    color: [options.color || chartColors.operationPrimary],
    tooltip: baseTooltip('item'),
    grid: chartTheme.grid,
    xAxis: {
      ...baseValueAxis(options.xName),
      axisLabel: { ...chartTheme.axis.axisLabel, formatter: '{value}%' },
    },
    yAxis: {
      ...baseValueAxis(options.yName),
      axisLabel: { ...chartTheme.axis.axisLabel, formatter: '{value}%' },
    },
    series: [
      {
        name,
        type: 'scatter',
        symbolSize: 16,
        data,
      },
    ],
  }
}
