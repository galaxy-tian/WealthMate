import http from '@/api/http'
import type { ApiResponse } from '@/types/common'
import { getFundAnalytics } from '@/api/fund'
import { getPortfolioCharts, getPortfolioPerformanceSummary, getClientProductDetail } from '@/api/portfolio'
import { cleanText, fundTypeText, productTypeText, toNumber } from '@/utils/format'
import type { StoredWatchItem, WatchlistItem, WatchlistItemType, WatchlistStats } from '@/types/watchlist'

const url = '/api/me/watchlist'
function itemKey(type: WatchlistItemType, id: number) { return `${type}-${id}` }

export async function getStoredWatchlist() {
  return (await http.get<unknown, ApiResponse<StoredWatchItem[]>>(url)).data
}
export async function isWatched(type: WatchlistItemType, id: number) {
  return (await getStoredWatchlist()).some(item => item.type === type && item.id === id)
}
export async function addWatchItem(type: WatchlistItemType, id: number) {
  await http.put(`${url}/${type}/${id}`)
}
export async function removeWatchItem(type: WatchlistItemType, id: number) {
  await http.delete(`${url}/${type}/${id}`)
}
export async function toggleWatchItem(type: WatchlistItemType, id: number) {
  const watched = await isWatched(type, id)
  if (watched) await removeWatchItem(type, id)
  else await addWatchItem(type, id)
  return !watched
}

async function hydrateFund(item: StoredWatchItem): Promise<WatchlistItem | null> {
  const res = await getFundAnalytics(item.id, { days: 45 })
  const analytics = res.data
  const fund = analytics.fund
  if (!fund) return null
  const navSeries = analytics.navSeries || []
  return {
    ...item,
    key: itemKey(item.type, item.id),
    name: cleanText(fund.fundName),
    code: fund.fundCode,
    category: fundTypeText(fund.fundType) || '基金',
    riskLevel: fund.riskLevel,
    latestNav: toNumber(analytics.latestNav?.nav, null as unknown as number),
    return1m: toNumber(analytics.returnMetrics?.return1m),
    return1y: toNumber(analytics.returnMetrics?.return1y),
    todayReturn: toNumber(navSeries[navSeries.length - 1]?.dailyGrowthRate),
    trend: navSeries.slice(-20).map((point) => ({ date: point.navDate, value: toNumber(point.nav) })),
    source: `/api/funds/${item.id}/analytics`,
    detailPath: `/client/funds/${item.id}`,
  }
}

async function hydratePortfolio(item: StoredWatchItem): Promise<WatchlistItem | null> {
  const [detailRes, summaryRes, chartsRes] = await Promise.all([
    getClientProductDetail(item.id),
    getPortfolioPerformanceSummary(item.id).catch(() => null),
    getPortfolioCharts(item.id).catch(() => null),
  ])
  const product = detailRes.data
  if (!product) return null
  const navLine = chartsRes?.data?.navLine || []
  return {
    ...item,
    key: itemKey(item.type, item.id),
    name: cleanText(product.productName),
    code: product.productCode,
    category: productTypeText(product.productType) || '投顾组合',
    riskLevel: product.riskLevel,
    latestNav: toNumber(summaryRes?.data?.latestNav ?? navLine[navLine.length - 1]?.value),
    return1m: 100 * toNumber(summaryRes?.data?.return1m),
    return1y: 100 * toNumber(summaryRes?.data?.return1y ?? summaryRes?.data?.returnSinceInception),
    todayReturn: navLine.length > 1 ? (toNumber(navLine[navLine.length - 1]?.value) / toNumber(navLine[navLine.length - 2]?.value) - 1) * 100 : 0,
    trend: navLine.slice(-20).map((point) => ({ date: point.date, value: toNumber(point.value) })),
    source: `/api/portfolio-products/${item.id}`,
    detailPath: `/portfolios/${item.id}`,
  }
}

export async function getHydratedWatchlist() {
  const stored = await getStoredWatchlist()
  const items = await Promise.all(
    stored.map((item) =>
      (item.type === 'FUND' ? hydrateFund(item) : hydratePortfolio(item)).catch(() => null),
    ),
  )
  return items.filter((item): item is WatchlistItem => Boolean(item))
}

export function getWatchlistStats(items: WatchlistItem[]): WatchlistStats {
  return {
    total: items.length,
    fundCount: items.filter((item) => item.type === 'FUND').length,
    portfolioCount: items.filter((item) => item.type === 'PORTFOLIO').length,
    todayUp: items.filter((item) => toNumber(item.todayReturn) > 0).length,
    todayDown: items.filter((item) => toNumber(item.todayReturn) < 0).length,
    totalMarketValue: items.reduce((sum, item) => sum + toNumber(item.marketValue), 0),
    todayIncome: items.reduce((sum, item) => sum + toNumber(item.todayReturn), 0),
  }
}
