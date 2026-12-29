import { describe, expect, it } from 'vitest'
import {
  agreementStatusText,
  assetClassText,
  assetTypeText,
  backtestBenchmarkText,
  backtestCycleText,
  backtestStatusText,
  backtestStatusType,
  backtestTradeDirectionText,
  businessEnumText,
  calculationFrequencyText,
  cleanDisplayText,
  cleanText,
  disclosureTypeText,
  factorCategoryText,
  factorDirectionText,
  factorSourceTypeText,
  factorStatusText,
  factorTypeText,
  feeTypeText,
  failureReasonText,
  filterDisplayRecords,
  flowTypeText,
  formatDate,
  formatDateTimeMinute,
  formatFactorValue,
  formatDecimal,
  formatQuantityText,
  formatYuan,
  formatMoney,
  formatPercent,
  fundTypeText,
  isTestDisplayText,
  missingNavMethodText,
  missingValueMethodText,
  monitorOperatorText,
  monitorRiskStatusText,
  normalizeRatio,
  normalizationMethodText,
  orderTypeText,
  outlierMethodText,
  productStatusText,
  productTypeText,
  rebalanceCycleText,
  rebalanceDirectionText,
  rebalanceModeText,
  rebalanceProductMetaText,
  rebalanceProductNameText,
  rebalanceReasonText,
  rebalanceTaskNameText,
  rebalanceTaskStatusText,
  rebalanceTaskStatusType,
  rebalanceTriggerStatusText,
  riskText,
  riskType,
  riskValidationStatusText,
  riskValidationStatusType,
  sanitizeDisplayName,
  sanitizeProductCode,
  sourceFactorTypeText,
  statusText,
  strategyRoleTypeText,
  strategyStatusText,
  strategyStatusType,
  strategyTypeText,
  styleNameText,
  toChineseBusinessText,
  toNumber,
  warningLevelText,
  warningLevelType,
  warningStatusText,
  warningStatusType,
  warningTypeText,
} from './format'

describe('format utilities', () => {
  it('distinguishes the reason for opening positions from the trade direction', () => {
    expect(toChineseBusinessText('INITIAL_BUY')).toBe('初始建仓')
    expect(backtestTradeDirectionText('INITIAL_BUY')).toBe('初始买入')
    expect(toChineseBusinessText('REBALANCE_BUY')).toBe('调仓买入')
    expect(toChineseBusinessText('REBALANCE_SELL')).toBe('调仓卖出')
    expect(toChineseBusinessText('周期再平衡')).toBe('周期再平衡')
    expect(toChineseBusinessText('账户 WA1508 · CLIENT_REDEEM')).toBe('账户 WA1508 · 客户赎回')
    expect(strategyTypeText('FOF')).toBe('基金中基金策略')
    expect(productTypeText('FOF_PRODUCT')).toBe('基金中基金产品')
  })

  it('formats money, percent and date values with empty-value fallback', () => {
    expect(toNumber('invalid', 7)).toBe(7)
    expect(formatMoney(1234.5)).toBe('1,234.50')
    expect(formatMoney(null)).toBe('-')
    expect(formatPercent(3.456)).toBe('+3.456%')
    expect(formatPercent(-1.2)).toBe('-1.20%')
    expect(formatDate('2026-06-20T12:34:56')).toBe('2026-06-20')
    expect(formatDateTimeMinute('2026-06-20')).toBe('2026-06-20 00:00')
    expect(formatDateTimeMinute('2026-06-20T12:34:56')).toBe('2026-06-20 12:34')
    expect(formatDateTimeMinute('bad')).toBe('bad')
  })

  it('区分申购补单扣费、原单退费和仅记账记录', () => {
    expect(statusText('DEBITED')).toBe('已扣收')
    expect(statusText('REFUNDED')).toBe('已退还')
    expect(statusText('RECORDED_ONLY')).toBe('仅记账')
    expect(feeTypeText('SUBSCRIPTION_REFUND')).toBe('申购费退还')
  })

  it('maps core risk, order and status codes to labels and tag types', () => {
    expect(riskText('R4')).toBeTruthy()
    expect(riskText(null)).toBeTruthy()
    expect(riskType('HIGH')).toBe('danger')
    expect(riskType('C2')).toBe('primary')
    expect(riskType('UNKNOWN')).toBe('info')
    expect(statusText('PARTIAL_SUCCESS')).toBeTruthy()
    expect(statusText('1')).toBeTruthy()
    expect(statusText(null)).toBeTruthy()
    expect(productStatusText('ACTIVE')).toBeTruthy()
    expect(orderTypeText('ERROR_RETRY')).not.toBe('-')
    expect(orderTypeText()).toBe('-')
  })

  it('sanitizes internal display text and keeps readable business text', () => {
    const chineseFailure = '\u4e2d\u6587\u5931\u8d25\u539f\u56e0'

    expect(businessEnumText('RAW_INTERNAL_CODE', 'UNKNOWN')).toBe('UNKNOWN')
    expect(businessEnumText('custom label', 'UNKNOWN')).toBe('custom label')
    expect(failureReasonText('insufficient-balance')).not.toBe('-')
    expect(failureReasonText('Showcase error: settlement confirmation failed or partially confirmed and requires operation handling.')).toContain('交割确认失败')
    expect(failureReasonText(chineseFailure)).toBe(chineseFailure)
    expect(failureReasonText('RAW_INTERNAL_CODE')).toBe('-')
    expect(toChineseBusinessText('Same fund type and acceptable risk level; recommended for the retry order.')).toBe('基金类型相同，风险等级在客户可承受范围内，适合作为替代基金。')
    expect(toChineseBusinessText('Tradable fund with sufficient liquidity; available as an operational backup candidate.')).toBe('基金状态可交易且流动性满足要求，可作为人工复核备选方案。')
    expect(toChineseBusinessText('REDEEM_APPLY')).toBe('赎回申请')
    expect(toChineseBusinessText('custom english note', '业务说明待补充')).toBe('业务说明待补充')
    expect(cleanDisplayText('E2E_DEMO_PRODUCT')).toBe('')
    expect(cleanDisplayText('Stable Portfolio')).toBe('Stable Portfolio')
    expect(cleanText('portfolio product smoke test')).not.toContain('smoke test')
    expect(sanitizeProductCode('RA20260611134956DANGOA')).toBe('RA2026001')
    expect(sanitizeProductCode('TEST_PRODUCT')).toBe('')
    expect(sanitizeDisplayName('Playwright random batch')).toBe('')
    expect(isTestDisplayText('mock portfolio product')).toBe(true)

    const records = [
      { productCode: 'RA2026001', productName: 'Stable Portfolio' },
      { productCode: 'TEST_001', productName: 'Playwright smoke test product' },
    ]
    expect(filterDisplayRecords(records, ['productCode', 'productName'])).toEqual([records[0]])
  })

  it('normalizes ratios and formats factor values by generic numeric path', () => {
    expect(normalizeRatio(0.1234)).toBe(12.34)
    expect(normalizeRatio(12.34)).toBe(12.34)
    expect(formatFactorValue(1.23456)).toBe('1.23456')
    expect(formatFactorValue(null)).toBe('-')
  })

  it('maps product, agreement, fee, disclosure and flow labels used by client pages', () => {
    expect(fundTypeText('INDEX')).toBeTruthy()
    expect(fundTypeText()).toBe('')
    expect(assetClassText('BOND')).toBeTruthy()
    expect(assetClassText()).toBeTruthy()
    expect(productTypeText('FOF_PRODUCT')).toBeTruthy()
    expect(productTypeText()).toBeTruthy()
    expect(assetTypeText('CASH')).not.toBe('-')
    expect(feeTypeText('ADVISORY_FEE')).not.toBe('-')
    expect(disclosureTypeText('RISK_NOTICE')).not.toBe('-')
    expect(flowTypeText('BUY_CONFIRM')).not.toBe('-')
    expect(agreementStatusText('SIGNED')).toBeTruthy()
    expect(agreementStatusText(null)).toBeTruthy()
  })

  it('maps strategy, factor, backtest and validation statuses', () => {
    expect(strategyTypeText('ASSET_ALLOCATION')).not.toBe('-')
    expect(strategyStatusText('ACTIVE')).toBeTruthy()
    expect(strategyStatusType('ACTIVE')).toBe('success')
    expect(strategyStatusType('PAUSED')).toBe('danger')
    expect(strategyRoleTypeText('CORE')).not.toBe('-')
    expect(riskValidationStatusText('BLOCKED')).not.toBe('-')
    expect(riskValidationStatusType('PASS')).toBe('success')
    expect(riskValidationStatusType('WARNING')).toBe('warning')
    expect(riskValidationStatusType('BLOCKED')).toBe('danger')
    expect(backtestStatusText('SUCCESS')).toBeTruthy()
    expect(backtestStatusType('FAILED')).toBe('danger')
    expect(backtestCycleText('MONTHLY')).not.toBe('-')
    expect(backtestBenchmarkText('CUSTOM')).not.toBe('-')
    expect(missingNavMethodText('FORWARD_FILL')).not.toBe('-')
    expect(backtestTradeDirectionText('REBALANCE_SELL')).not.toBe('-')
    expect(factorTypeText('DERIVED')).not.toBe('-')
    expect(factorCategoryText('RETURN')).not.toBe('-')
    expect(factorSourceTypeText('SQL')).not.toBe('-')
    expect(factorStatusText('RUNNING')).not.toBe('-')
    expect(factorDirectionText('NEGATIVE')).not.toBe('-')
    expect(normalizationMethodText('MIN_MAX')).not.toBe('-')
    expect(missingValueMethodText('MEAN')).not.toBe('-')
    expect(outlierMethodText('WINSORIZE')).not.toBe('-')
    expect(sourceFactorTypeText('BASE')).not.toBe('-')
    expect(styleNameText('STYLE_GROWTH')).toBeTruthy()
    expect(calculationFrequencyText('DAILY')).not.toBe('-')
  })

  it('maps rebalance display fields and warning states', () => {
    const row = {
      taskName: 'TASK_001',
      productId: 21,
      productCode: 'RA2026001',
      productName: 'Stable Portfolio',
      strategyId: 7,
      strategyCode: 'STR001',
      strategyName: 'Strategy One',
      triggerReason: 'STRATEGY_REBALANCE',
    }

    expect(rebalanceModeText('PRODUCT_REBALANCE')).not.toBe('-')
    expect(rebalanceReasonText('TRADE_LIFECYCLE_ACCEPTANCE_TASK')).toBeTruthy()
    expect(rebalanceProductNameText(row)).toBe('Stable Portfolio')
    expect(rebalanceProductMetaText(row)).toBe('RA2026001')
    expect(rebalanceTaskNameText(row)).not.toBe('TASK_001')
    expect(rebalanceCycleText('WEEKLY')).not.toBe('-')
    expect(rebalanceTriggerStatusText('TASK_CREATED')).not.toBe('-')
    expect(rebalanceTaskStatusText('APPROVED')).not.toBe('-')
    expect(rebalanceTaskStatusType('APPROVED')).toBe('success')
    expect(rebalanceTaskStatusType('REJECTED')).toBe('danger')
    expect(rebalanceDirectionText('HOLD')).not.toBe('-')
    expect(warningLevelText('CRITICAL')).not.toBe('-')
    expect(warningLevelType('CRITICAL')).toBe('danger')
    expect(warningStatusText('PROCESSING')).not.toBe('-')
    expect(warningStatusType('OPEN')).toBe('danger')
    expect(warningTypeText('NAV_MISSING')).not.toBe('-')
    expect(monitorOperatorText('ABS_GT')).not.toBe('-')
    expect(monitorRiskStatusText('WARNING')).not.toBe('-')
  })
})

describe('跨页面数值显示', () => {
  it.each([
    ['1000.000000', '1,000.00'], ['1000.100000', '1,000.10'], ['1.230400', '1.2304'],
    [266.625647, '266.625647'], [0.000001, '0.000001'], [-12.0003045, '-12.000305'],
    [9.9999999, '10.00'], [0, '0.00'], [-0.0000001, '0.00'], [null, '-'], ['  ', '-'], [NaN, '-'],
  ])('按两至六位显示 %s', (value, expected) => {
    expect(formatMoney(value)).toBe(expected)
  })

  it('百分比、无分组小数和人民币符号保留各自格式', () => {
    expect(formatPercent(0.0000001)).toBe('0.00%')
    expect(formatPercent(12.3400025)).toBe('+12.340003%')
    expect(formatDecimal(1234.5601)).toBe('1234.5601')
    expect(formatYuan(1234.5601)).toBe('¥1,234.5601')
  })

  it('预检提示保留编号和日期，不误改单位外的数字', () => {
    expect(formatQuantityText('000001份额变化 +1000.000 份，缺口 -0.000100 元')).toBe('000001份额变化 +1,000.00 份，缺口 -0.0001 元')
    expect(formatQuantityText('2026-12-21 000001 可卖 1000.000000 份，缺口 0.000500 元'))
      .toBe('2026-12-21 000001 可卖 1,000.00 份，缺口 0.0005 元')
  })
})
