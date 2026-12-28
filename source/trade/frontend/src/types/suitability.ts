import type { PageQuery } from '@/types/common'

export interface SuitabilityCheckRequest {
  customerId: number
  productId: number
  customerConfirmed?: boolean
}

export interface ClientSuitabilityCheckRequest {
  productId: number
  tradeScene?: string
  customerConfirmed?: boolean
}

export interface ClientSuitabilityCheckResponse {
  checkId?: number
  productId?: number
  productName?: string
  tradeScene?: string
  passed?: boolean
  allowTrade?: boolean
  customerRiskLevel?: string
  customerRiskLevelLabel?: string
  productRiskLevel?: string
  productRiskLevelLabel?: string
  riskMatched?: boolean
  assessmentValid?: boolean
  assessmentExpireTime?: string
  missingAgreements?: unknown[]
  blockingReasons?: string[]
  warnings?: string[]
}

export interface SuitabilityCheck {
  id: number
  customerId?: number
  productId?: number
  customerRiskLevel?: string
  productRiskLevel?: string
  checkResult?: string
  mismatchReason?: string
  confirmRequired?: number
  customerConfirmed?: number
  checkedAt?: string
  createdAt?: string
}

export interface SuitabilityCheckQuery extends PageQuery {
  customerId?: number
  productId?: number
  checkResult?: string
}
