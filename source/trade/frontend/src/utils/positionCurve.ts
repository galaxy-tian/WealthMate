import type { ClientPositionListItem, PositionCurvePoint } from '@/types/clientC2'

/** The last recorded snapshot per valuation date. Never infer account values from product NAV. */
export function positionCurve(snapshots: PositionCurvePoint[]): PositionCurvePoint[] {
  const byDate = new Map<string, PositionCurvePoint>()
  for (const row of snapshots) {
    if (row.date && Number.isFinite(Date.parse(row.date))) byDate.set(row.date, row)
  }
  return [...byDate.values()].sort((a, b) => a.date.localeCompare(b.date))
}

type Holding = Pick<ClientPositionListItem, 'productId' | 'productName' | 'productCode' | 'marketValue'>

/** Multiple wealth accounts may hold the same product. An empty account has no slice. */
export function heldProducts(accounts: Holding[]): Holding[] {
  const products = new Map<number, Holding>()
  for (const { productId, productName, productCode, marketValue } of accounts) {
    const amount = Number(marketValue)
    if (!Number.isFinite(amount) || amount <= 0) continue
    const prior = products.get(productId)?.marketValue ?? 0
    products.set(productId, { productId, productName, productCode, marketValue: prior + amount })
  }
  return [...products.values()].sort((a, b) => b.marketValue - a.marketValue)
}
