import http from '@/api/http'
import type { ApiResponse } from '@/types/common'
import type { CustomerRiskAssessment, KycOption, KycQuestion, KycSubmitRequest } from '@/types/kyc'

export function getKycQuestions() {
  return http.get<unknown, ApiResponse<KycQuestion[]>>('/api/customer-kyc/questions')
}

export function getKycOptions(questionId: number) {
  return http.get<unknown, ApiResponse<KycOption[]>>('/api/customer-kyc/options', { params: { questionId } })
}

export function submitKycAssessment(data: KycSubmitRequest) {
  return http.post<unknown, ApiResponse<CustomerRiskAssessment>>('/api/customer-kyc/assessments', data)
}

