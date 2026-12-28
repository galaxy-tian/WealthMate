import http from '@/api/http'
import type { ApiResponse } from '@/types/common'
import type { PortfolioProduct } from '@/types/portfolio'

interface Matches {
  riskLevel: string | null
  listedCount: number
  records: PortfolioProduct[]
}
export function getRecommendations() {
  return http.get<unknown,ApiResponse<Matches>>('/api/client/recommendations')
}
