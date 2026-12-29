import http from '@/api/http'
import type { ApiResponse } from '@/types/common'
import type { ClientMessage, ClientMessageStats } from '@/types/message'

export async function getUnreadCount() {
  const result = await http.get<unknown, ApiResponse<ClientMessageStats>>('/api/client/messages/statistics')
  return result.data.unread
}

export async function getClientMessages() {
  const res = await http.get<unknown, ApiResponse<ClientMessage[]>>('/api/client/messages')
  return (res.data || []).map((item) => ({
    ...item,
    source: '/api/client/messages',
    unread: Boolean(item.unread),
  }))
}

export function getClientMessageStats(messages: ClientMessage[]): ClientMessageStats {
  return {
    unread: messages.filter((item) => item.unread).length,
    risk: messages.filter((item) => item.category === 'RISK').length,
    trade: messages.filter((item) => item.category === 'TRADE').length,
    rebalance: messages.filter((item) => item.category === 'REBALANCE').length,
    report: messages.filter((item) => item.category === 'REPORT').length,
  }
}

export async function markClientMessageRead(messageId: string) {
  await http.post<unknown, ApiResponse<void>>(`/api/client/messages/${messageId}/read`)
}

export async function markAllClientMessagesRead() {
  await http.post<unknown, ApiResponse<void>>('/api/client/messages/mark-all-read')
}
