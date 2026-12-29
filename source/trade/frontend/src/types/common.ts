export interface ApiResponse<T> {
  success: boolean
  code: number
  message: string
  data: T
}

export interface PageResult<T> {
  records: T[]
  total: number
  pageNo: number
  pageSize: number
}

export interface PageQuery {
  pageNo?: number
  pageSize?: number
}

export interface ChartMetricItem {
  name: string
  code?: string
  value: number
}

export interface ChartTrendItem {
  date: string
  value?: number
  amount?: number
}
