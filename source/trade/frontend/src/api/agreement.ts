import http from '@/api/http'
import type { ApiResponse, PageResult } from '@/types/common'
import type {
  AgreementSignRequest,
  AgreementTemplate,
  AgreementTemplateQuery,
  ClientAgreementResponse,
  ClientAgreementSignRequest,
  ClientIdentityVerificationRequest,
  ClientIdentityVerificationResponse,
  InvestmentAgreement,
  InvestmentAgreementQuery,
} from '@/types/agreement'

export function getAgreementTemplates(params?: AgreementTemplateQuery) {
  return http.get<unknown, ApiResponse<PageResult<AgreementTemplate>>>('/api/agreement-templates', { params })
}

export function getInvestmentAgreements(params?: InvestmentAgreementQuery) {
  return http.get<unknown, ApiResponse<PageResult<InvestmentAgreement>>>('/api/investment-agreements', { params })
}

export function signInvestmentAgreement(data: AgreementSignRequest) {
  return http.post<unknown, ApiResponse<InvestmentAgreement>>('/api/investment-agreements/sign', data)
}

export function getClientRequiredAgreements(productId: number) {
  return http.get<unknown, ApiResponse<ClientAgreementResponse[]>>('/api/client/agreements/required', { params: { productId } })
}

export function getClientAgreementDetail(agreementId: number, productId?: number) {
  return http.get<unknown, ApiResponse<ClientAgreementResponse>>(`/api/client/agreements/${agreementId}`, { params: { productId } })
}

export function signClientAgreement(agreementId: number, data: ClientAgreementSignRequest) {
  return http.post<unknown, ApiResponse<ClientAgreementResponse>>(`/api/client/agreements/${agreementId}/sign`, data)
}

export function getClientIdentityVerificationStatus(productId: number, tradeScene = 'PURCHASE') {
  return http.get<unknown, ApiResponse<ClientIdentityVerificationResponse>>('/api/client/identity-verification/status', { params: { productId, tradeScene } })
}

export function verifyClientIdentity(data: ClientIdentityVerificationRequest) {
  return http.post<unknown, ApiResponse<ClientIdentityVerificationResponse>>('/api/client/identity-verification/verify', data)
}

export function revokeInvestmentAgreement(agreementId: number) {
  return http.post<unknown, ApiResponse<void>>(`/api/investment-agreements/${agreementId}/revoke`)
}

export function terminateInvestmentAgreement(agreementId: number) {
  return http.post<unknown, ApiResponse<void>>(`/api/investment-agreements/${agreementId}/terminate`)
}
