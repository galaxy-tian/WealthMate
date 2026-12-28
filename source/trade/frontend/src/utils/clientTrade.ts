import { formatMoney } from './format'
export type ClientTradeMode = 'PURCHASE' | 'REDEMPTION'

// Keep the original string until validation; Number() alone would accept exponents or trim precision.
export function inputError(mode: ClientTradeMode, text: string) {
  const buy = mode === 'PURCHASE'
  const name = buy ? '买入金额' : '赎回份额'
  if (!/^\d+(\.\d+)?$/.test(text) || Number(text) <= 0) return `${name}必须为正数`
  if ((text.split('.')[1] || '').length > (buy ? 2 : 6)) return `${name}最多支持${buy ? '两' : '六'}位小数`
  if (text.replace(/^0+/, '').replace('.', '').length > 15) return `${name}超出可输入范围`
  return ''
}

// Trade previews and fee records both return decimal rates (0.001 = 0.10%).
const feeRateFormatter = new Intl.NumberFormat('zh-CN', {
  style: 'percent', minimumFractionDigits: 2, maximumFractionDigits: 6,
})

export function formatFeeRate(rate?: number | null) {
  return rate == null ? '—' : feeRateFormatter.format(rate)
}

export function units(value?: number | null) {
  return value == null ? '—' : formatMoney(value)
}

export function requestId() {
  // randomUUID is unavailable on a LAN served over plain HTTP.
  return 'web-' + Array.from(crypto.getRandomValues(new Uint8Array(16)), n => n.toString(16).padStart(2, '0')).join('')
}
