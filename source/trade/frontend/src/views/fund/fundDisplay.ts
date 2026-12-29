import { fundTypeText, riskText } from '@/utils/format'
import type { FundListItem } from '@/types/fund'

export function category(type?: string | null) {
  const group = type?.split('-')[0].trim()
  return group === 'QDII' || group === 'FOF' ? group : fundTypeText(group) || '未分类'
}

export function categoryDetail(type?: string | null) {
  // 保留 FOF、QDII 和原始细分类，避免与基金筛选页显示的分类不一致。
  return type && (type.includes('-') || type === 'FOF' || type === 'QDII') ? type : fundTypeText(type)
}

export function riskMatch(level?: number | null) {
  if (!level || !Number.isInteger(level) || level < 1 || level > 5) return '暂无评级'
  return `风险承受能力 C${level}（${riskText('C' + level)}）${level < 5 ? '及以上' : ''}`
}

type RecentFund = Pick<FundListItem, 'fundId' | 'fundCode' | 'fundName'>
const historyKey = (userId: number) => `wm:recent-funds:${userId}`

export function recentFunds(userId: number | null): RecentFund[] {
  if (!userId) return []
  try {
    const data = JSON.parse(localStorage.getItem(historyKey(userId)) || '[]')
    return Array.isArray(data) ? data.filter(item => item && Number.isInteger(item.fundId) && item.fundName && item.fundCode).slice(0, 5) : []
  } catch { return [] }
}

export function rememberFund(userId: number | null, fund: RecentFund) {
  if (!userId || !fund.fundId) return
  const { fundId, fundCode, fundName } = fund
  const items = [{ fundId, fundCode, fundName }, ...recentFunds(userId).filter(item => item.fundId !== fundId)]
  try { localStorage.setItem(historyKey(userId), JSON.stringify(items.slice(0, 5))) }
  catch { /* 禁用浏览器存储时仍可查看详情。 */ }
}
