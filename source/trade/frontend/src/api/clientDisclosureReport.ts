import http from '@/api/http'
import type { ApiResponse, PageResult } from '@/types/common'
import type {
  ClientDisclosureDetail,
  ClientDisclosureItem,
  ClientDisclosureQuery,
  ClientDisclosureStats,
  ClientReportDetail,
  ClientReportItem,
  ClientReportQuery,
  ClientReportStats,
} from '@/types/clientDisclosureReport'

export function getClientDisclosures(params: ClientDisclosureQuery) {
  return http.get<unknown, ApiResponse<PageResult<ClientDisclosureItem>>>('/api/client/disclosures', { params })
}

export function getClientDisclosureStats() {
  return http.get<unknown, ApiResponse<ClientDisclosureStats>>('/api/client/disclosures/statistics')
}

export function getClientDisclosureDetail(disclosureId: number) {
  return http.get<unknown, ApiResponse<ClientDisclosureDetail>>(`/api/client/disclosures/${disclosureId}`)
}

export function markClientDisclosureRead(disclosureId: number) {
  return http.post<unknown, ApiResponse<void>>(`/api/client/disclosures/${disclosureId}/read`)
}

export function markAllClientDisclosuresRead() {
  return http.post<unknown, ApiResponse<void>>('/api/client/disclosures/mark-all-read')
}

export function getClientDisclosureUnreadCount() {
  return http.get<unknown, ApiResponse<{ count: number }>>('/api/client/disclosures/unread-count')
}

export function getClientProductPublishedDisclosures(productId: number, params?: ClientDisclosureQuery) {
  return http.get<unknown, ApiResponse<PageResult<ClientDisclosureItem>>>(`/api/client/products/${productId}/disclosures`, { params })
}

export function getClientReports(params: ClientReportQuery) {
  return http.get<unknown, ApiResponse<PageResult<ClientReportItem>>>('/api/client/reports', { params })
}

export function getClientReportStats() {
  return http.get<unknown, ApiResponse<ClientReportStats>>('/api/client/reports/statistics')
}

export function getClientReportDetail(reportId: number) {
  return http.get<unknown, ApiResponse<ClientReportDetail>>(`/api/client/reports/${reportId}`)
}
