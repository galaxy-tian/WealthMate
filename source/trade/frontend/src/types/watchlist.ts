export type WatchlistItemType = 'FUND' | 'PORTFOLIO'

export interface StoredWatchItem {
  type: WatchlistItemType
  id: number
  addedAt: string
}

export interface WatchlistItem extends StoredWatchItem {
  key: string
  name: string
  code?: string
  category?: string
  riskLevel?: string | number | null
  latestNav?: number | null
  return1m?: number | null
  return1y?: number | null
  marketValue?: number | null
  todayReturn?: number | null
  trend: Array<{
    date: string
    value: number
  }>
  source: string
  detailPath: string
}

export interface WatchlistStats {
  total: number
  fundCount: number
  portfolioCount: number
  todayUp: number
  todayDown: number
  totalMarketValue: number
  todayIncome: number
}

