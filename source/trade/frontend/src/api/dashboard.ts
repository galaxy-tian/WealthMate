import http from '@/api/http'
import type { ApiResponse } from '@/types/common'
import type { DashboardCharts, DashboardSummary } from '@/types/dashboard'

export function getDashboardSummary() {
  return http.get<unknown, ApiResponse<DashboardSummary>>('/api/dashboard/summary')
}

export function getDashboardCharts() {
  return http.get<unknown, ApiResponse<DashboardCharts>>('/api/dashboard/charts')
}
