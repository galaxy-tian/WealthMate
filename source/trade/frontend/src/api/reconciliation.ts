import http from '@/api/http'
import type { ApiResponse, PageResult } from '@/types/common'
import type {
  LedgerTrace,
  TraceCoverage,
  PositionChangeLog,
  PositionChangeLogQuery,
  ReconciliationIssue,
  ReconciliationIssueQuery,
  ReconciliationSummary,
} from '@/types/reconciliation'

export function getReconciliationSummary(params?: { includeTestData?: boolean }) {
  return http.get<unknown, ApiResponse<ReconciliationSummary>>('/api/operation/reconciliation/summary', { params })
}

export function getReconciliationIssues(params?: ReconciliationIssueQuery) {
  return http.get<unknown, ApiResponse<PageResult<ReconciliationIssue>>>('/api/operation/reconciliation/issues', { params })
}

export function getReconciliationIssue(issueCode: string, params?: { includeTestData?: boolean }) {
  return http.get<unknown, ApiResponse<ReconciliationIssue>>(`/api/operation/reconciliation/issues/${encodeURIComponent(issueCode)}`, { params })
}

export function getTradeLedgerTrace(tradeOrderId: number, params?: { includeTestData?: boolean }) {
  return http.get<unknown, ApiResponse<LedgerTrace>>(`/api/operation/trades/${tradeOrderId}/ledger-trace`, { params })
}

export function queryTradeLedgerTrace(params?: { tradeOrderId?: number; orderNo?: string; businessKey?: string; includeTestData?: boolean }) {
  return http.get<unknown, ApiResponse<LedgerTrace>>('/api/operation/trades/ledger-trace', { params })
}

export function getSettlementLedgerTrace(deliveryOrderId: number, params?: { includeTestData?: boolean }) {
  return http.get<unknown, ApiResponse<LedgerTrace>>(`/api/operation/settlements/${deliveryOrderId}/ledger-trace`, { params })
}

export function querySettlementLedgerTrace(params?: { deliveryOrderId?: number; deliveryNo?: string; includeTestData?: boolean }) {
  return http.get<unknown, ApiResponse<LedgerTrace>>('/api/operation/settlements/ledger-trace', { params })
}

export function getPositionChangeLogs(params?: PositionChangeLogQuery) {
  return http.get<unknown, ApiResponse<PageResult<PositionChangeLog>>>('/api/operation/positions/change-logs', { params })
}

export function getTraceCoverage(params: { accountNo: string; pageNo: number; pageSize: number; includeTestData: boolean }) {
  return http.get<unknown, ApiResponse<TraceCoverage>>('/api/operation/reconciliation/coverage', { params })
}
