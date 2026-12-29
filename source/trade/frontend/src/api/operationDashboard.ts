import http from '@/api/http'
import type { ApiResponse } from '@/types/common'
import type { OperationDashboardCharts, OperationDashboardSummary } from '@/types/operation'

export function getOperationDashboardSummary() {
  return http.get<unknown, ApiResponse<OperationDashboardSummary>>('/api/dashboard/summary')
}

export function getOperationDashboardCharts() {
  return http.get<unknown, ApiResponse<OperationDashboardCharts>>('/api/dashboard/charts')
}
