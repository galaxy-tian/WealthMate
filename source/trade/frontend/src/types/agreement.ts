import type { PageQuery } from '@/types/common'

export interface AgreementTemplateQuery extends PageQuery {
  keyword?: string
  status?: string
}

export interface AgreementTemplate {
  id: number
  templateCode?: string
  templateName?: string
  templateContent?: string
  version?: string
  status?: string
  createdAt?: string
  updatedAt?: string
}

export interface AgreementSignRequest {
  customerId: number
  productId: number
  templateId: number
  remark?: string
}

export interface ClientAgreementResponse {
  agreementId: number
  templateId: number
  productId?: number
  templateCode?: string
  templateName?: string
  version?: string
  content?: string
  status?: string
  signed?: boolean
  signedAt?: string
  updatedAt?: string
}

export interface ClientAgreementSignRequest {
  version?: string
  productId: number
  tradeScene?: string
  confirmed: boolean
  clientRequestId?: string
}

export interface ClientIdentityVerificationRequest {
  productId: number
  tradeScene?: string
}

export interface ClientIdentityVerificationResponse {
  verificationId?: number
  productId?: number
  tradeScene?: string
  verified?: boolean
  verificationMethod?: string
  verifiedAt?: string
}

export interface InvestmentAgreement {
  id: number
  agreementNo?: string
  customerId?: number
  productId?: number
  templateId?: number
  templateName?: string
  version?: string
  content?: string
  status?: string
  signedAt?: string
  revokedAt?: string
  terminatedAt?: string
  remark?: string
  createdAt?: string
}

export interface InvestmentAgreementQuery extends PageQuery {
  customerId?: number
  productId?: number
  status?: string
}
