import http from '@/api/http'
import type { ApiResponse, PageResult } from '@/types/common'
import type { RebalanceActionPayload, RebalanceApprovalLog, RebalanceTask, RebalanceTaskDetail, RebalanceTaskDiff, RebalanceTaskItem, RebalanceTaskQuery } from '@/types/operation'
import type { TradeOrderListItem } from '@/types/trade'

export function getRebalanceTasks(params?: RebalanceTaskQuery) {
  return http.get<unknown, ApiResponse<PageResult<RebalanceTask>>>('/api/rebalance-tasks', { params })
}

export function getRebalanceTaskDetail(taskId: number) {
  return http.get<unknown, ApiResponse<RebalanceTaskDetail>>(`/api/rebalance-tasks/${taskId}`)
}

export function validateRebalanceTask(taskId: number) {
  return http.post<unknown, ApiResponse<Record<string, unknown>>>(`/api/rebalance-tasks/${taskId}/validate`)
}

export function submitRebalanceTask(taskId: number, data?: RebalanceActionPayload) {
  return http.post<unknown, ApiResponse<void>>(`/api/rebalance-tasks/${taskId}/submit`, data || {})
}

export function approveRebalanceTask(taskId: number, data?: RebalanceActionPayload) {
  return http.post<unknown, ApiResponse<void>>(`/api/rebalance-tasks/${taskId}/approve`, data || {})
}

export function rejectRebalanceTask(taskId: number, data: RebalanceActionPayload) {
  return http.post<unknown, ApiResponse<void>>(`/api/rebalance-tasks/${taskId}/reject`, data)
}

export function getRebalanceTaskItems(taskId: number) {
  return http.get<unknown, ApiResponse<RebalanceTaskItem[]>>(`/api/rebalance-tasks/${taskId}/details`)
}

export function getRebalanceTaskDiff(taskId: number) {
  return http.get<unknown, ApiResponse<RebalanceTaskDiff>>(`/api/rebalance-tasks/${taskId}/diff`)
}

export function getRebalanceApprovalLogs(params?: { taskId?: number; pageNo?: number; pageSize?: number }) {
  return http.get<unknown, ApiResponse<PageResult<RebalanceApprovalLog>>>('/api/rebalance-approvals', { params })
}

export function generateRebalanceOrders(taskId: number) {
  return http.post<unknown, ApiResponse<TradeOrderListItem[]>>(`/api/rebalance-tasks/${taskId}/generate-orders`)
}

export function getRebalanceTaskTradeOrders(taskId: number) {
  return http.get<unknown, ApiResponse<TradeOrderListItem[]>>(`/api/rebalance-tasks/${taskId}/trade-orders`)
}

export interface RebalanceDraft {
  taskName: string
  triggerReason: string
  productId: number
  targets?: {fundId: number; weight: number}[]
}
export function createDraft(data: RebalanceDraft) {
  return http.post<unknown, ApiResponse<{taskId: number}>>('/api/rebalance-tasks', data)
}
export function updateDraft(id: number, data: RebalanceDraft) {
  return http.put<unknown, ApiResponse<void>>(`/api/rebalance-tasks/${id}`, data)
}
