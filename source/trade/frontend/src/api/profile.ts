import http from '@/api/http'
import type { ApiResponse } from '@/types/common'
import type { ActivityProfile } from '@/types/profile'
import { currentCustomerList, currentAccounts } from '@/api/currentClient'
import type { InvestmentAgreement } from '@/types/agreement'
import { resolveCustomer } from '@/utils/clientFlow'
import { filterDisplayRecords } from '@/utils/format'
import type { ClientProfileSummary } from '@/types/profile'

export async function getClientProfileSummary(): Promise<ClientProfileSummary> {
  const activity = (await http.get<unknown, ApiResponse<ActivityProfile>>('/api/client/activity/profile')).data
  const [customerRes, accountRes] = await Promise.allSettled([
    currentCustomerList(),
    currentAccounts(),

  ])

  const customer = customerRes.status === 'fulfilled' ? resolveCustomer(customerRes.value.data?.records || []) : null
  const accounts = accountRes.status === 'fulfilled' ? filterDisplayRecords(accountRes.value.data?.records || [], ['accountNo', 'customerNo', 'customerName', 'productName']) : []

  const agreements=(await http.get<unknown,ApiResponse<InvestmentAgreement[]>>('/api/client/workspace/agreements')).data
  const signedAgreementCount = agreements.length

  return {
    activity,
    customer: customer ? { ...customer, email: activity.email, region: activity.region, age: activity.age } : null,
    accounts,
    agreements,
    signedAgreementCount,
    accountCount: accounts.length,
    source: '/api/client/profile/summary + /api/wealth-accounts + /api/investment-agreements',
  }
}

