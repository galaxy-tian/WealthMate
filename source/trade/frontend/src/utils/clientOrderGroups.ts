import type { ClientOrderListItem, ClientOrderQuery } from '@/types/clientC2'
import type { PageResult } from '@/types/common'
import { collectPages } from './searchPages'

// 与 ClientOrderServiceImpl 的三个汇总口径保持一致，部分确认不属于其中任何一组。
export const orderGroups = [
  { value: 'GROUP_PROCESSING', label: '处理中（全部）', statuses: ['CREATED', 'PENDING_APPROVAL', 'SUBMITTED', 'PROCESSING', 'EXECUTING'] },
  { value: 'GROUP_CONFIRMED', label: '已确认（全部）', statuses: ['CONFIRMED', 'SUCCESS', 'COMPLETED'] },
  { value: 'GROUP_ABNORMAL', label: '失败或异常', statuses: ['FAILED', 'REJECTED', 'CANCELLED', 'CANCELED'] },
]

type ReadOrders = (query: ClientOrderQuery) => Promise<{ data: PageResult<ClientOrderListItem> }>

export async function orderGroupPage(query: ClientOrderQuery, read: ReadOrders) {
  const group = orderGroups.find(item => item.value === query.orderStatus)
  if (!group) return (await read(query)).data

  // 接口仅支持单个状态。保留产品、日期等条件，分组后再分页，避免漏掉后续页的委托。
  const { pageNo = 1, pageSize = 20, ...filters } = query
  const rows = await collectPages(page => read({ ...filters, orderStatus: undefined, pageNo: page, pageSize: 100 }))
  const filtered = rows.filter(row => group.statuses.includes(row.status.toUpperCase()))
  const start = (pageNo - 1) * pageSize
  return { records: filtered.slice(start, start + pageSize), total: filtered.length, pageNo, pageSize }
}
