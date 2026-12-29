import type { EChartsOption } from 'echarts'
import type { Customer } from '@/types/customer'
import type { WealthAccount } from '@/types/client'
import { chartColors as unifiedChartColors } from '@/utils/chartTheme'
import { createBarOption, createLineOption, createPieOption } from '@/utils/chartOptions'
import { riskText } from '@/utils/format'

export function pickFirstRecord<T>(records?: T[] | null) {
  return Array.isArray(records) && records.length ? records[0] : null
}

export function resolveCustomer(records?: Customer[] | null): Customer {
  return records?.[0] ?? {id: 0, status: 'UNBOUND'}
}

export function resolveAccount(records?: WealthAccount[] | null) {
  return records?.find(r => r.status === 'ACTIVE') ?? records?.[0] ?? null
}

export function maskMobile(value?: string | null) {
  if (!value) return '未提供'
  return value.replace(/^(\d{3})\d{4}(\d{4})$/, '$1****$2')
}

export function maskIdNo(value?: string | null) {
  if (!value) return '未提供'
  return value.replace(/^(.{3}).+(.{4})$/, '$1***********$2')
}

export function maskBankCard(value?: string | null) {
  if (!value) return '未提供'
  return value.replace(/^(.{4}).+(.{4})$/, '$1 **** **** $2')
}

export function riskLabel(value?: string | number | null) {
  const map: Record<string, string> = {
    LOW: '低风险',
    MEDIUM_LOW: 'C2 稳健型',
    MEDIUM: 'C3 平衡型',
    MEDIUM_HIGH: 'C4 成长型',
    HIGH: '高风险',
    C1: 'C1 保守型',
    C2: 'C2 稳健型',
    C3: 'C3 平衡型',
    C4: 'C4 成长型',
    C5: 'C5 进取型',
    R1: '低风险',
    R2: '中低风险',
    R3: '中风险',
    R4: '中高风险',
    R5: '高风险',
  }
  return map[String(value ?? '').toUpperCase()] || riskText(value)
}

export function riskOrder(value?: string | number | null) {
  const map: Record<string, number> = {
    LOW: 1,
    MEDIUM_LOW: 2,
    MEDIUM: 3,
    MEDIUM_HIGH: 4,
    HIGH: 5,
    R1: 1,
    R2: 2,
    R3: 3,
    R4: 4,
    R5: 5,
  }
  return map[String(value ?? '').trim().toUpperCase().replace(/^C?([1-5])$/, 'R$1')] || 0
}

export function chartColors() {
  return unifiedChartColors.palette
}

export function lineChartOption(labels: string[], values: number[], name = '趋势'): EChartsOption {
  return createLineOption(
    name,
    labels.map((label, index) => ({ date: label, value: values[index] })),
    'value',
  )
}

export function pieChartOption(data: Array<{ name: string; value: number }>, center?: string | { title?: string; value?: string }): EChartsOption {
  return createPieOption('占比', data, center)
}

export function barChartOption(data: Array<{ name: string; value: number }>, name = '金额'): EChartsOption {
  return createBarOption(name, data, false)
}

export function getQueryNumber(value: unknown, fallback = 1) {
  const parsed = Number(Array.isArray(value) ? value[0] : value)
  return Number.isFinite(parsed) && parsed > 0 ? parsed : fallback
}
