import type { Customer } from '@/types/customer'
import type { WealthAccount } from '@/types/client'
import type { InvestmentAgreement } from '@/types/agreement'

export interface ActivityProfile {
  email?: string
  region?: string
  age?: number
  joined?: string
  objective?: string
  horizon?: string
  interests?: string
  revision: number
  follows: number
  cards: { bankName: string; cardNo: string; description: string }[]
}

export interface ClientProfileSummary {
  activity: ActivityProfile
  customer: Customer | null
  accounts: WealthAccount[]
  agreements: InvestmentAgreement[]
  signedAgreementCount: number
  accountCount: number
  source: string
}

export interface ProfileInfoRow {
  label: string
  value: string
  action?: string
}

