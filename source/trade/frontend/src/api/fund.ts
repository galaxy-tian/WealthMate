import http from '@/api/http'
import type { ApiResponse, PageResult } from '@/types/common'
import type {
  FundAnalytics,
  FundCharts,
  FundCompany,
  FundCompanyDetail,
  FundListItem,
  FundManager,
  FundNav,
  FundQuery,
  FundTag,
  ResearchBasket,
} from '@/types/fund'

export function getFunds(params: FundQuery) {
  return http.get<unknown, ApiResponse<PageResult<FundListItem>>>('/api/funds', {
    params,
    paramsSerializer: { indexes: null },
  })
}

export function getFundProfile(fundId: number) {
  return http.get<unknown, ApiResponse<unknown>>(`/api/funds/${fundId}/profile`)
}

export function getFundNav(fundId: number, params?: { startDate?: string; endDate?: string; days?: number }) {
  return http.get<unknown, ApiResponse<FundNav[]>>(`/api/funds/${fundId}/nav`, { params })
}

export function getFundAnalytics(fundId: number, params?: { days?: number }) {
  return http.get<unknown, ApiResponse<FundAnalytics>>(`/api/funds/${fundId}/analytics`, { params })
}

export function getFundCharts(fundId: number, params?: { days?: number }) {
  return http.get<unknown, ApiResponse<FundCharts>>(`/api/funds/${fundId}/charts`, { params })
}

export function getFundTags(params?: { tagType?: string }) {
  return http.get<unknown, ApiResponse<FundTag[]>>('/api/fund-tags', { params })
}

export function getFundCompanies(params: { keyword?: string; pageNo?: number; pageSize?: number }) {
  return http.get<unknown, ApiResponse<PageResult<FundCompany>>>('/api/fund-companies', { params })
}

export function getFundCompanyDetail(companyId: number) {
  return http.get<unknown, ApiResponse<FundCompanyDetail>>(`/api/fund-companies/${companyId}`)
}

export function getFundManagers(params: { keyword?: string; pageNo?: number; pageSize?: number }) {
  return http.get<unknown, ApiResponse<PageResult<FundManager>>>('/api/fund-managers', { params })
}

export function getFundManagerDetail(managerId: number) {
  return http.get<unknown, ApiResponse<FundManager>>(`/api/fund-managers/${managerId}`)
}

export function getResearchBaskets(params: { keyword?: string; pageNo?: number; pageSize?: number }) {
  return http.get<unknown, ApiResponse<PageResult<ResearchBasket>>>('/api/research-baskets', { params })
}

export function getResearchBasketDetail(basketId: number) {
  return http.get<unknown, ApiResponse<ResearchBasket>>(`/api/research-baskets/${basketId}`)
}

export function createResearchBasket(data: { basketName: string; description?: string; fundIds: number[] }) {
  return http.post<unknown, ApiResponse<{ basketId: number }>>('/api/research-baskets', data)
}

export function addFundsToResearchBasket(basketId: number, fundIds: number[]) {
  return http.post<unknown, ApiResponse<ResearchBasket>>(`/api/research-baskets/${basketId}/funds`, { fundIds })
}

export function removeFundFromResearchBasket(basketId: number, fundId: number) {
  return http.delete<unknown, ApiResponse<ResearchBasket>>(`/api/research-baskets/${basketId}/funds/${fundId}`)
}
