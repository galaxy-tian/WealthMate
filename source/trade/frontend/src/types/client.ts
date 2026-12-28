import type { PageQuery } from '@/types/common'

export interface WealthAccountQuery extends PageQuery {
  keyword?: string
  customerId?: number
  productId?: number
  status?: string
}

export interface WealthAccount {
  wealthAccountId: number
  customerId?: number
  accountNo?: string
  customerNo?: string
  customerName?: string
  productId?: number
  productCode?: string
  productName?: string
  accountName?: string
  accountDisplayName?: string
  status?: string
  availableCash?: number | null
  frozenAmount?: number | null
  totalAsset?: number | null
  createdAt?: string
}

export interface AccountPosition {
  positionId?: number
  wealthAccountId?: number
  fundId?: number
  fundCode?: string
  fundName?: string
  shareAmount?: number | null
  marketValue?: number | null
  costAmount?: number | null
}

export interface WealthAccountAsset {
  id?: number
  accountId?: number
  assetDate?: string
  totalAsset?: number | null
  availableAmount?: number | null
  frozenAmount?: number | null
  marketValue?: number | null
  accumulatedIncome?: number | null
  dailyIncome?: number | null
}

export interface IncomeDetail {
  id?: number
  accountId?: number
  productId?: number
  fundId?: number
  incomeDate?: string
  incomeType?: string
  incomeAmount?: number | null
  accumulatedIncome?: number | null
}

export interface TradeOrder {
  orderId: number
  orderNo?: string
  taskId?: number
  productId?: number
  productName?: string
  wealthAccountId?: number
  accountNo?: string
  customerNo?: string
  customerName?: string
  orderType?: string
  status?: string
  rejectReason?: string
  submittedAt?: string
  createdAt?: string
}
