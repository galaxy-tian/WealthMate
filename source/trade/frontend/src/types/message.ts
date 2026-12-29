export type ClientMessageCategory = 'ALL' | 'TRADE' | 'RISK' | 'REBALANCE' | 'SYSTEM' | 'REPORT'

export interface ClientMessage {
  id: string
  category: Exclude<ClientMessageCategory, 'ALL'>
  categoryLabel?: string
  title: string
  summary: string
  content: string
  createdAt?: string
  unread: boolean
  priority?: 'HIGH' | 'MEDIUM' | 'LOW'
  priorityLabel?: string
  source: string
  sourceMock?: boolean
  relatedType?: 'ORDER' | 'PORTFOLIO' | 'FUND' | 'ACCOUNT' | 'DISCLOSURE' | 'REPORT' | 'NONE'
  relatedId?: number
  actionText?: string
  actionPath?: string
  details?: Array<{
    label: string
    value: string | number
  }>
}

export interface ClientMessageStats {
  unread: number
  risk: number
  trade: number
  rebalance: number
  report: number
}
