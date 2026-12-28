import type { TraceErrorRecord } from '@/types/reconciliation'
import { formatMoney } from '@/utils/format'
export interface RetryAttempt {
  orderId: number; orderNo: string; status: string; fundName: string; fundCode: string
  applyAmount: number; applyShare: number; confirmedAmount?: number; confirmedShare?: number
  deliveryId?: number; deliveryNo?: string; result?: string; errorReason?: string
}
export interface RetrySummary {
  errorId: number; errorNo: string; orderId: number; orderNo: string; deliveryId: number; deliveryNo: string
  originalResult: string; direction: string; blockedReason?: string; shareBased: boolean; active: boolean; complete: boolean
  originalAmount: number; firstAmount: number; failedAmount: number; failedShare?: number
  filledAmount: number; filledShare: number; reservedAmount: number; reservedShare: number
  remainingAmount: number; remainingShare?: number; totalConfirmed: number; attempts: RetryAttempt[]
}
export function retryInput(text: string, cap: number) {
  const raw = text.trim()
  if (!/^\d+(\.\d{1,6})?$/.test(raw) || !(Number(raw) > 0)) return '请输入大于零的数值，最多六位小数'
  if (Number(raw) > cap) return `不能超过当前可补上限 ${formatMoney(cap)}`
  return ''
}
export function quantity(value?: number | null) {
  return value == null ? '—' : formatMoney(value)
}

// 同一笔差错合并来源与重试链。部分旧记录只有单号，缺少摘要时也保留原记录。
export function groupRetryHistory(records: TraceErrorRecord[] = [], summaries: RetrySummary[] = []) {
  const rest = new Set(summaries)
  const groups: { key: string; record?: TraceErrorRecord; summary?: RetrySummary }[] = []
  for (const record of records || []) {
    const summary = [...rest].find(s => record.id && s.errorId ? s.errorId === record.id : !!record.errorNo && record.errorNo === s.errorNo)
    if (summary) rest.delete(summary)
    groups.push({ key: `record-${record.id ?? record.errorNo ?? groups.length}`, record, summary })
  }
  for (const summary of rest) groups.push({ key: `summary-${summary.errorId}`, summary })
  return groups
}

export function issueErrorTypeText(value?: string | null) {
  const map: Record<string, string> = {
    FUND_SUSPENDED: '基金暂停交易',
    FUND_RESTRICTED: '基金交易受限',
    INSUFFICIENT_BALANCE: '可用资金不足',
    INSUFFICIENT_SHARE: '可用份额不足',
    NAV_MISSING: '净值数据缺失',
    ACCOUNT_RESTRICTED: '账户交易受限',
    LIMIT_EXCEEDED: '超出交易限额',
    CONFIRMATION_FAILED: '交割确认失败',
    DATA_ERROR: '数据异常',
    OTHER: '其他',
  }
  return value ? map[String(value).toUpperCase()] || '差错' : '-'
}

export function errorHandleStatusText(value?: string | null) {
  const map: Record<string, string> = {
    OPEN: '待处理',
    ANALYZING: '分析中',
    REPLACEMENT_SELECTED: '已选择替代基金',
    RETRY_ORDER_CREATED: '已生成补单',
    RESUBMITTED: '已重新下发',
    PARTIAL_RESOLVED: '部分解决',
    RESOLVED: '已解决',
    IGNORED: '已忽略',
    CLOSED: '已关闭',
  }
  return value ? map[String(value).toUpperCase()] || '待处理' : '-'
}
