import type { EChartsOption } from 'echarts'
import type { BacktestCompareResult, StrategyBacktest, StrategyBacktestNavPoint } from '@/types/operation'
import { cleanText, formatDecimal } from '@/utils/format'

type Point = { date: string; value: number; benchmark?: number; drawdown: number }
const precise = (x: number) => Number(x.toFixed(6))
const valid = (x?: number | null): x is number => x != null && Number.isFinite(Number(x))

export function backtestCurve(rows: StrategyBacktestNavPoint[], detail?: StrategyBacktest | null): Point[] {
  const points = new Map<string, Omit<Point, 'drawdown'> & { drawdown?: number }>()
  for (const row of rows) {
    const date = (row.navDate || row.date || '').slice(0, 10)
    const nav = row.navValue ?? row.value ?? (valid(row.cumulativeReturn) ? 1 + Number(row.cumulativeReturn)
      : valid(row.totalAsset) && detail?.initialAmount ? row.totalAsset / detail.initialAmount : undefined)
    if (!date || !valid(nav)) continue
    const benchmark = row.benchmarkNav ?? (valid(row.benchmarkReturn) ? 1 + Number(row.benchmarkReturn) : undefined)
    points.set(date, { date, value: Number(nav), benchmark: valid(benchmark) ? Number(benchmark) : undefined,
      drawdown: valid(row.drawdown) ? Number(row.drawdown) : undefined })
  }
  let peak = 0
  return [...points.values()].sort((a, b) => a.date.localeCompare(b.date)).map(point => {
    peak = Math.max(peak, point.value)
    return { ...point, drawdown: point.drawdown ?? (peak ? precise(point.value / peak - 1) : 0) }
  })
}

function axes(dates: string[]): EChartsOption {
  return {
    color: ['#2865da', '#13a38f', '#e59a2d', '#8b5cf6'],
    tooltip: { trigger: 'axis', confine: true },
    legend: { top: 0, type: 'scroll' },
    grid: { left: 8, right: 40, top: 44, bottom: 8, containLabel: true },
    xAxis: { type: 'category', data: dates, boundaryGap: false, axisLabel: { hideOverlap: true } },
    yAxis: { type: 'value', scale: true, splitLine: { lineStyle: { color: '#edf2fa' } } },
  }
}

export function navChart(points: Point[]): EChartsOption {
  const series = [{ name: '组合净值', type: 'line' as const, symbol: 'none', data: points.map(p => p.value) }]
  return { ...axes(points.map(p => p.date)), series: points.some(p => p.benchmark != null) ? [...series,
    { name: '比较基准', type: 'line', symbol: 'none', data: points.map(p => p.benchmark ?? '-') }] : series }
}

export function drawdownChart(points: Point[]): EChartsOption {
  return {
    ...axes(points.map(p => p.date)), color: ['#158675'],
    tooltip: { trigger: 'axis', confine: true, valueFormatter: n => `${formatDecimal(Number(n))}%` },
    yAxis: { type: 'value', max: 0, axisLabel: { formatter: '{value}%' } },
    series: [{ name: '回撤', type: 'line', symbol: 'none', areaStyle: { opacity: 0.14 }, data: points.map(p => precise(100 * p.drawdown)) }],
  }
}

export function compareChart(result: BacktestCompareResult | null): EChartsOption {
  const tasks = result?.backtests?.length ? result.backtests : result?.navSeries || []
  const curves = tasks.map(task => {
    const id = task.backtestId
    const row = result?.navSeries?.find(s => s.backtestId === id)
    const points = backtestCurve(row?.points || [], result?.backtests?.find(t => t.backtestId === id))
    return { name: cleanText(task.backtestName || row?.backtestName) || `回测${id}`, data: new Map(points.map(p => [p.date, p.value])) }
  })
  const dates = [...new Set(curves.flatMap(c => [...c.data.keys()]))].sort()
  return { ...axes(dates), series: curves.map(c => ({ name: c.name, type: 'line', symbol: 'none', connectNulls: true,
    data: dates.map(date => c.data.get(date) ?? '-') })) }
}
