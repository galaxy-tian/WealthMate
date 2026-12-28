import { formatPercent, investmentPeriodText } from '@/utils/format'
import type { PortfolioProductDetail } from '@/types/portfolio'

// 组合业绩接口返回小数比率，基金分析接口直接返回百分点。不可按数值大小猜单位。
export function portfolioPoints(value?: number | null) {
  return value == null || !Number.isFinite(value) ? null : value * 100
}

export function portfolioPercent(value?: number | null) {
  const points = portfolioPoints(value)
  return points == null ? '—' : formatPercent(points)
}

export function horizon(detail?: PortfolioProductDetail | null) {
  const value = detail?.investmentHorizon?.trim() || detail?.investPeriod?.trim()
  return value ? investmentPeriodText(value) : '—'
}
