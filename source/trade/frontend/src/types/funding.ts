export interface FundingSummary {
  accountNo: string; net: number; paid: number; remaining: number; availableCash: number; lines: FundingLine[]
}
export interface FundingLine {
  deliveryId: number; deliveryNo: string; fundCode: string; confirmedOn: string; dueOn: string | null
  gross: number; fee: number; net: number; paid: number; remaining: number
  receipts: { voucher: string; amount: number; paidOn: string; flowNo: string }[]
}
export interface BusinessClock { date: string; next?: string; replay: boolean }
export interface DeskRow {
  accountNo: string; accountId: number; productName: string; availableCash: number; totalAsset: number; state: string
}
export interface OrderRow extends DeskRow {
  orderId: number; orderNo: string; orderStatus: string; orderType: string; stage: string; frozen: number; taskNo?: string; taskStatus?: string
  tradeDate?: string; net?: number; paid?: number; remaining?: number; dueOn?: string
}
export interface Drift extends DeskRow {
  fundCode: string; fundName: string; marketValue: number; actual: number; target: number; threshold: number; deviation: number
}
export interface FundingDetail extends OrderRow {
  clock: BusinessClock; funding?: FundingSummary; blocked?: string; drift: Drift[]
  group?: { sellId: number; sellNo: string; sellStatus: string; buyId: number; buyNo: string; buyStatus: string; earliest?: string; remaining: number }
  check?: {
    tradeDate: string; buy: number; buyFee: number; required: number; sale: number; gap: number; cash: number; transit: number
    splittable: boolean; blocks: string[]
    legs: { fundCode: string; fundName: string; direction: string; amount: number; units?: number; fee: number; minimum: number; dailyLimit?: number; used: number; sellable?: number; suspended: boolean }[]
  }
  legs: { fundCode: string; direction: string; amount: number; units?: number; deliveryNo: string; result: string; gross?: number; confirmed?: number; fee?: number; reason?: string }[]
  history: { voucher: string; operatorName: string; createdAt: string }[]
}
