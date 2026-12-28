import type { PageQuery } from '@/types/common'

export interface CustomerQuery extends PageQuery {
  keyword?: string
  riskLevel?: string
  status?: string
}

export interface Customer {
  assessmentStatus?: string
  id: number
  customerNo?: string
  customerName?: string
  mobile?: string
  email?: string
  gender?: string
  age?: number
  region?: string
  riskLevel?: string
  status?: string
  createdAt?: string
  updatedAt?: string
}

