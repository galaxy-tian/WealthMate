import { formatDecimal } from '@/utils/format'
import type { ReconciliationIssue, TraceCoverage } from '@/types/reconciliation'

export function parseDetail(issue: ReconciliationIssue | null): Record<string, unknown> {
  const source = issue?.detailJson
  if (!source) return {}
  try {
    const value = typeof source === 'string' ? JSON.parse(source) : source
    return value && typeof value === 'object' && !Array.isArray(value) ? value : {}
  } catch {
    return {}
  }
}

function evidenceText(value: unknown) {
  return (Array.isArray(value) ? value : [value]).filter(v => typeof v === 'string' && v.trim()).join('、')
}

export function describeEvidence(issue: ReconciliationIssue) {
  const detail = parseDetail(issue)
  const pending = ['BLOCKED', 'PENDING_MANUAL_EVIDENCE'].includes(issue.status || '')
  const uncertain = [issue.issueType, issue.blockingReasons].some(v => v?.includes('CASH_EVIDENCE_UNPROVEN'))
  const references = [issue.orderNo, issue.deliveryNo, issue.sourceAuditNo].filter(Boolean).join('、')
  return {
    pending,
    reviewer: evidenceText(detail.reviewer) || '未登记',
    found: evidenceText(detail.found_evidence) || references || '未登记可核对的凭证',
    missing: evidenceText(detail.missing_evidence) || (pending || uncertain ? '请核对原始资金流水、外部交易确认或历史快照' : '未登记待补清单'),
    cash: uncertain || pending ? '待核实，不能据此认定损失为零' : evidenceText(detail.cash_conclusion) || '未登记现金结论',
  }
}

export function coverageText(data: Pick<TraceCoverage, 'newTraceTotalCount' | 'newTraceCompleteRate'>) {
  return data.newTraceTotalCount ? `${formatDecimal(data.newTraceCompleteRate)}%` : '无可统计流水'
}
