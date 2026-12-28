import http from '@/api/http'
import type { ApiResponse, PageResult } from '@/types/common'
import type { ClientSuitabilityCheckRequest, ClientSuitabilityCheckResponse, SuitabilityCheck, SuitabilityCheckQuery, SuitabilityCheckRequest } from '@/types/suitability'

export function runSuitabilityCheck(data: SuitabilityCheckRequest) {
  return http.post<unknown, ApiResponse<SuitabilityCheck>>('/api/suitability-checks/check', data)
}

export function runClientSuitabilityCheck(data: ClientSuitabilityCheckRequest) {
  return http.post<unknown, ApiResponse<ClientSuitabilityCheckResponse>>('/api/client/suitability/check', data)
}

export function getSuitabilityChecks(params?: SuitabilityCheckQuery) {
  return http.get<unknown, ApiResponse<PageResult<SuitabilityCheck>>>('/api/suitability-checks', { params })
}
