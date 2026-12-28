import type { TradeOrderDetail, TradeOrderListItem } from '@/types/trade'
import { formatMoney, orderTypeText, statusText } from '@/utils/format'

export const orderTypes: Record<string,string> = {
  PURCHASE: '申购', REDEEM: '赎回', REBALANCE: '组合调仓', ACCOUNT_REBALANCE: '账户调仓', ERROR_RETRY: '差错补单',
  AUTO_INVEST: '定投', CONVERT: '转换', DIVIDEND: '分红', FEE: '费用扣收', SELL: '卖出',
}
export const orderStates: Record<string,string> = {
  CREATED: '待下单', SUBMITTED: '已提交', PARTIAL_CONFIRMED: '部分确认', CONFIRMED: '已确认', FAILED: '失败',
  REJECTED: '已驳回', CANCELLED: '已取消', PENDING_APPROVAL: '待审批', PROCESSING: '处理中', SUCCESS: '已完成',
}
export const settlementStates: Record<string,string> = {
  NONE: '未生成', PENDING: '待确认', SUCCESS: '成功', PARTIAL_SUCCESS: '部分成功', FAILED: '失败', CANCELLED: '已取消',
}
export const directions: Record<string,string> = { BUY: '买入', SELL: '卖出' }
export const typeName = (code = '') => ['BUY','SUBSCRIBE'].includes(code) ? '申购' : orderTypes[code] || orderTypeText(code)
export const stateName = (code = '') => orderStates[code] || statusText(code)
export const directionName = (code = '') => code === 'MIXED' ? '买入 / 卖出' : directions[code] || orderTypeText(code)
export const reviewable = (row?: TradeOrderListItem | null) => row?.status === 'CREATED'
  && ['REBALANCE','ACCOUNT_REBALANCE','ERROR_RETRY'].includes(row.orderType || '')

export function summary(order: TradeOrderDetail) {
  const lines = order.items || []
  const amount = (side: string) => formatMoney(lines.filter(i => i.direction === side).reduce((sum,i) => sum + Number(i.amount), 0))
  return `${order.accountNo} · ${order.productName} · ${lines.length} 条明细。买入 ${amount('BUY')} 元，卖出 ${amount('SELL')} 元。`
}
export function progress(rows: TradeOrderListItem[]) {
  const original = rows.filter(r => r.orderType !== 'ERROR_RETRY')
  return {
    accounts: new Set(original.map(r => r.wealthAccountId)).size,
    pending: rows.reduce((n,r) => n + (r.pendingCount || 0), 0),
    open: rows.reduce((n,r) => n + (r.openErrorCount || 0), 0),
    retry: rows.filter(r => r.orderType === 'ERROR_RETRY' && ['CREATED','SUBMITTED','PROCESSING','PENDING_APPROVAL','EXECUTING'].includes(r.status || '')).length,
  }
}
