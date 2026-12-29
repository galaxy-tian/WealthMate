import http from '@/api/http'
import type { ApiResponse } from '@/types/common'
import type { Customer } from '@/types/customer'
import { getWealthAccounts } from '@/api/account'

interface BoundProfile {
  customerStatus?: string
  assessmentStatus?: string
  openingCash?: number
  customerId: number
  customerName: string
  customerNoMasked: string
  mobileMasked?: string
  riskLevel?: string
  riskLevelLabel?: string
}

export async function getBoundProfile() {
  const {data} = await http.get<unknown, ApiResponse<BoundProfile>>('/api/client/profile/summary')
  if (!data?.customerId) throw new Error('登录用户未绑定客户')
  return data
}

export async function currentCustomerList() {
  const me = await getBoundProfile()
  const customer: Customer = { id: me.customerId, customerNo: me.customerNoMasked,
    customerName: me.customerName, mobile: me.mobileMasked, riskLevel: me.riskLevel, status: me.customerStatus, assessmentStatus: me.assessmentStatus }
  return { data: { records: [customer] } }
}

export async function currentAccounts() {
  const me = await getBoundProfile()
  return getWealthAccounts({customerId: me.customerId, pageNo:1, pageSize:100})
}
