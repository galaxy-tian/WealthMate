import { describe, expect, it } from 'vitest'
import type { Customer } from '@/types/customer'
import type { WealthAccount } from '@/types/client'
import {
  getQueryNumber,
  maskBankCard,
  maskIdNo,
  maskMobile,
  pickFirstRecord,
  resolveAccount,
  resolveCustomer,
  riskLabel,
  riskOrder,
} from './clientFlow'

describe('client flow utilities', () => {
  it('uses the scoped identity and never substitutes another customer when unbound', () => {
    const records: Customer[] = [
      { id: 9, customerNo: 'E2E_TEST_CUSTOMER', customerName: 'Playwright 测试客户' },
      { id: 1, customerNo: 'CUST20260001', customerName: '张明远', riskLevel: 'MEDIUM' },
    ]

    expect(resolveCustomer(records)).toEqual(records[0])
    expect(resolveCustomer([])).toEqual({ id: 0, status: 'UNBOUND' })
    expect(pickFirstRecord(records)).toEqual(records[0])
    expect(pickFirstRecord([])).toBeNull()
  })

  it('prefers the active wealth account of the signed-in customer', () => {
    const accounts: WealthAccount[] = [
      { wealthAccountId: 12, status: 'INACTIVE', accountNo: 'TEST_ACCOUNT', customerName: 'mock account' },
      { wealthAccountId: 1, status: 'ACTIVE', accountNo: 'WA20260001', customerNo: 'CUST20260001', customerName: '张明远' },
    ]

    expect(resolveAccount(accounts)).toEqual(accounts[1])
    expect(resolveAccount(null)).toBeNull()
  })

  it('masks sensitive client identifiers and handles missing values', () => {
    expect(maskMobile('13912345678')).toBe('139****5678')
    expect(maskMobile()).toBe('未提供')
    expect(maskIdNo('310101199001011234')).toBe('310***********1234')
    expect(maskBankCard('6222000011118888')).toBe('6222 **** **** 8888')
  })

  it('maps risk labels, ordering and route query numbers', () => {
    expect(riskLabel('C4')).toBe('C4 成长型')
    expect(riskLabel('R1')).toBe('低风险')
    expect(riskOrder('MEDIUM_HIGH')).toBe(4)
    expect(riskOrder('UNKNOWN')).toBe(0)
    expect(getQueryNumber(['42'])).toBe(42)
    expect(getQueryNumber('0', 7)).toBe(7)
  })
})
