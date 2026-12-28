import type { PageQuery } from '@/types/common'
import type { AccountPosition, WealthAccount, WealthAccountAsset } from '@/types/client'

export interface WealthAccountOpenRequest {
  customerId: number
  productId: number
  agreementId: number
  initialAmount?: number
}

export interface WealthAccountQuery extends PageQuery {
  keyword?: string
  customerId?: number
  productId?: number
  status?: string
  includeTestData?: boolean
}

export type ClientWealthAccount = WealthAccount
export type ClientAccountPosition = AccountPosition
export type ClientWealthAccountAsset = WealthAccountAsset
