export type PlanProgress = {
  status?: string
  approvalStatus?: string
  approvalTaskId?: number
  tradeOrderId?: number
  tradeOrderStatus?: string
}

export const planLabels: Record<string, string> = {
  DRAFT: '草稿', ANALYZED: '已完成偏离分析', VALIDATED: '校验通过', CONFIRMED: '已确认',
  ORDER_GENERATED: '已生成交易单', EXECUTING: '执行中', PARTIAL_COMPLETED: '部分完成',
  COMPLETED: '已完成', REJECTED: '已驳回', CANCELLED: '已取消',
}

const orderLabels: Record<string, string> = {
  CREATED: '待下单', PENDING_APPROVAL: '待审批', SUBMITTED: '已下单', PROCESSING: '处理中',
  REJECTED: '已驳回', CANCELLED: '已取消', CONFIRMED: '已确认', PARTIAL_CONFIRMED: '部分确认',
  SUCCESS: '已成交', FAILED: '失败',
}

export function tradeStatusText(status?: string) {
  return orderLabels[status || ''] || '待核对'
}

export function planProgress(plan: PlanProgress) {
  // RB and AR may both inherit the order's final status. The TO is authoritative once issued.
  if (plan.status === 'COMPLETED' && ['PARTIAL_CONFIRMED','FAILED'].includes(plan.tradeOrderStatus || '')) {
    return `已完成（原单${tradeStatusText(plan.tradeOrderStatus)}）`
  }
  if (plan.tradeOrderId) return `交易单${tradeStatusText(plan.tradeOrderStatus)}`
  if (plan.status === 'CANCELLED') return '方案已取消'
  if (plan.approvalStatus === 'REJECTED') return '审批已驳回'
  if (plan.approvalStatus === 'CANCELLED') return '审批已取消'
  if (!plan.approvalTaskId) return planLabels[plan.status || ''] || '未关联审批'
  if (['UNDER_REVIEW', 'SUBMITTED', 'PENDING_APPROVAL'].includes(plan.approvalStatus || '')) return '待独立审批'
  if (plan.approvalStatus === 'APPROVED') {
    if (plan.status === 'CONFIRMED') return '已确认，待制单'
    if (['DRAFT', 'ANALYZED', 'VALIDATED'].includes(plan.status || '')) return '审批通过，待确认'
  }
  return planLabels[plan.status || ''] || '待核对'
}
