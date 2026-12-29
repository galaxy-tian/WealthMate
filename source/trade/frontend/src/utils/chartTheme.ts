export type ChartSourceType = 'REAL_API' | 'FRONTEND_AGG' | 'SYNTHETIC' | 'TODO' | 'EMPTY'

export const chartColors = {
  operationPrimary: '#5931b5',
  clientPrimary: '#0ea5e9',
  success: '#16a34a',
  warning: '#f59e0b',
  danger: '#dc2626',
  neutral: '#64748b',
  axis: '#657187',
  splitLine: '#e2e8f0',
  tooltipBg: 'rgba(15, 23, 42, 0.92)',
  empty: '#94a3b8',
  palette: ['#5931b5', '#16a34a', '#f59e0b', '#8b5cf6', '#06b6d4', '#ef4444', '#64748b', '#14b8a6'],
}

export const chartTheme = {
  color: chartColors.palette,
  grid: {
    top: 42,
    right: 24,
    bottom: 36,
    left: 48,
    containLabel: true,
  },
  tooltip: {
    backgroundColor: chartColors.tooltipBg,
    borderWidth: 0,
    textStyle: {
      color: '#ffffff',
      fontSize: 12,
    },
    extraCssText: 'box-shadow: none; border-radius: 0;',
  },
  legend: {
    textStyle: {
      color: chartColors.neutral,
      fontSize: 12,
    },
    icon: 'rect',
    itemWidth: 12,
    itemHeight: 8,
  },
  axis: {
    axisLine: {
      lineStyle: {
        color: '#d8e1ee',
      },
    },
    axisTick: {
      show: false,
    },
    axisLabel: {
      color: chartColors.axis,
      fontSize: 12,
    },
    splitLine: {
      lineStyle: {
        type: 'dashed',
        color: chartColors.splitLine,
      },
    },
  },
  empty: {
    text: '暂无图表数据',
    color: chartColors.empty,
  },
} as const

export const chartSourceMeta: Record<ChartSourceType, { label: string; tagType: 'success' | 'info' | 'warning' | 'danger' }> = {
  REAL_API: { label: '业务口径', tagType: 'success' },
  FRONTEND_AGG: { label: '统计口径', tagType: 'info' },
  SYNTHETIC: { label: '业务口径', tagType: 'warning' },
  TODO: { label: '业务说明', tagType: 'warning' },
  EMPTY: { label: '暂无数据', tagType: 'info' },
}

export function inferChartSourceType(source?: string | null, mock?: boolean): ChartSourceType {
  if (mock) return 'SYNTHETIC'
  const text = String(source || '').toLowerCase()
  if (!text) return 'REAL_API'
  if (text.includes('暂无') || text.includes('empty')) return 'EMPTY'
  if (text.includes('后续') || text.includes('todo') || text.includes('暂未')) return 'TODO'
  if (text.includes('demo') || text.includes('mock')) return 'SYNTHETIC'
  if (text.includes('聚合') || text.includes('frontend') || text.includes('+')) return 'FRONTEND_AGG'
  return 'REAL_API'
}
