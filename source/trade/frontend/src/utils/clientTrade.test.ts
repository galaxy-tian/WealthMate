import { describe, expect, it } from 'vitest'
import { formatFeeRate, inputError, requestId, units } from './clientTrade'

describe('client trade confirmation', () => {
  it('keeps cents and rejects hidden precision before conversion', () => {
    expect(inputError('PURCHASE', '1000.01')).toBe('')
    for (const bad of ['0', '-1', '0.00', '1.000', '1e3', ' 12', 'NaN', '']) {
      expect(inputError('PURCHASE', bad)).not.toBe('')
    }
  })
  it('accepts only positive shares with at most six decimals', () => {
    expect(inputError('REDEMPTION', '800.000001')).toBe('')
    for (const bad of ['0', '-1', '1.1234567']) expect(inputError('REDEMPTION', bad)).not.toBe('')
    expect(units(0)).toBe('0.00')
    expect(units(null)).toBe('—')
    expect(units(0.123456)).toBe('0.123456')
  })
  it('converts decimal trade fees to a percentage exactly once', () => {
    expect(formatFeeRate(0.001)).toBe('0.10%')
    expect(formatFeeRate(0.0015)).toBe('0.15%')
    expect(formatFeeRate(0.00000123)).toBe('0.000123%')
    expect(formatFeeRate(0)).toBe('0.00%')
    expect(formatFeeRate(null)).toBe('—')
    expect(formatFeeRate()).toBe('—')
  })
  it('generates different request keys for separate confirmations', () => {
    const first = requestId()
    expect(first).toMatch(/^web-[a-f0-9]{32}$/)
    expect(requestId()).not.toBe(first)
  })
})
