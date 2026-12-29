export function toNumber(value: unknown, fallback = 0) {
  const numeric = Number(value)
  return Number.isFinite(numeric) ? numeric : fallback
}

const internalCodePattern = /^[A-Z][A-Z0-9]*(?:_[A-Z0-9]+)+$|^[A-Z]{3,}$/

const businessEnumMap: Record<string, string> = {
  BUY_FEE: '申购费',
  REDEEM_FEE: '赎回费',
  SERVICE_FEE: '投顾服务费',
  CHARGED: '已扣收',
  DEBITED: '已扣收',
  REFUNDED: '已退还',
  RECORDED_ONLY: '仅记账',
  SUBSCRIPTION_REFUND: '申购费退还',
  ACKNOWLEDGED: '已确认',
  STOCK: '股票型',
  EQUITY: '股票型',
  BOND: '债券型',
  MIXED: '混合型',
  INDEX: '指数型',
  MONEY: '货币型',
  FOF: '基金中基金',
  QDII: '境外投资型',
  COMMODITY: '商品型',
  OTHER: '其他类型',

  LOW: '低风险',
  MEDIUM_LOW: '中低风险',
  MEDIUM: '中风险',
  MEDIUM_HIGH: '中高风险',
  HIGH: '高风险',
  VERY_HIGH: '高风险',

  CREATED: '已创建',
  PENDING: '待处理',
  PENDING_APPROVAL: '待确认',
  PROCESSING: '处理中',
  ACTIVE: '运行中',
  INACTIVE: '已停用',
  SUBMITTED: '已提交',
  APPROVED: '已通过',
  REJECTED: '已驳回',
  CONFIRMED: '已确认',
  PARTIAL_CONFIRMED: '部分确认',
  SUCCESS: '成功',
  PARTIAL_SUCCESS: '部分成功',
  FAILED: '失败',
  CANCELLED: '已取消',
  CANCELED: '已取消',
  COMPLETED: '已完成',
  CLOSED: '已关闭',
  DRAFT: '草稿',
  LISTED: '已上架',
  SUSPENDED: '已暂停',
  OFFLINE: '已下架',
  TERMINATED: '已终止',
  UNDER_REVIEW: '审批中',
  ORDER_GENERATED: '已生成交易单',
  EXECUTING: '执行中',
  RUNNING: '执行中',
  SETTLED: '已交割',
  ERROR_RETRY: '差错补单',
  RESUBMITTED: '已补单',
  SIGNED: '已签署',
  REVOKED: '已撤销',
  EXPIRED: '已过期',
  HANDLED: '已处理',
  IGNORED: '已忽略',
  OPEN: '待处理',

  STRATEGY_REBALANCE: '策略再平衡',
  PRODUCT_REBALANCE: '产品主动调仓',
  RISK_WARNING: '风险预警触发',
  MANUAL: '人工发起',
  THRESHOLD: '偏离阈值触发',
  PERIODIC: '周期调仓',
  HOLDING_DEVIATION: '持仓偏离',
  RISK_ADJUSTMENT: '风险调整',
  HYBRID: '综合调仓',
  WARNING: '预警触发',

  STYLE_GROWTH: '成长型',
  STYLE_VALUE: '价值型',
  STYLE_DIVIDEND: '红利型',
  STYLE_LOW_VOLATILITY: '低波动型',
  STYLE_LOW_VOL: '低波动型',
  STYLE_MOMENTUM: '动量型',
  STYLE_QUALITY: '质量型',
  STYLE_BALANCED: '均衡型',
  STYLE_DEFENSIVE: '防御型',
  STYLE_AGGRESSIVE: '进取型',
  STYLE_INCOME: '收益型',

  ANNOUNCEMENT: '产品公告',
  RISK_NOTICE: '风险提示',
  REBALANCE_NOTICE: '调仓通知',
  POSITION_REPORT: '持仓报告',
  QUARTERLY_REPORT: '季度报告',
  MONTHLY_REPORT: '月度报告',
  SERVICE_NOTICE: '投顾服务通知',
  ADVISORY_SERVICE_NOTICE: '投顾服务通知',
  RISK_DISCLOSURE: '风险揭示',
  PERIODIC_REPORT: '定期报告',
  TEMP_NOTICE: '临时公告',
  COMPLIANCE: '合规披露',
  PRODUCT_HOLDERS: '产品持有人',

  ADVISORY_FEE: '投顾服务费',
  SUBSCRIPTION_FEE: '申购费',
  REDEMPTION_FEE: '赎回费',
  MANAGEMENT_FEE: '管理费',
  CUSTODY_FEE: '托管费',
  SALES_SERVICE_FEE: '销售服务费',

  INITIAL_BUY: '初始建仓',
  PERIODIC_REBALANCE: '周期再平衡',
  MANUAL_REBALANCE: '手动调仓',
  THRESHOLD_REBALANCE: '偏离阈值调仓',
  REBALANCE_TRADE: '组合调仓',
  CLIENT_BUY: '客户申购',
  CLIENT_REDEEM: '客户赎回',
  TRADE_ORDER: '交易单',
  DELIVERY_ORDER: '交割单',
  SETTLEMENT: '交割',
  ADVISORY_BILL: '投顾服务费账单',
  ACCOUNT: '账户',
  HOLD: '保持',
  SUBMIT: '提交',
  APPROVE: '通过',
  REJECT: '驳回',
  BUY: '买入',
  BUY_APPLY: '申购申请',
  BUY_CONFIRM: '申购确认',
  BUY_FREEZE: '买入冻结',
  TRANSIT: '卖出转在途', CASH_ARRIVE: '卖出款到账', STAGE_HOLD: '调仓冻结', STAGE_RELEASE: '调仓解冻',
  SUBSCRIBE: '申购',
  PURCHASE: '申购',
  REDEEM: '赎回',
  REDEEM_APPLY: '赎回申请',
  REDEEM_CONFIRM: '赎回确认',
  REDEEM_ARRIVE: '赎回到账',
  REDEEM_SUCCESS: '赎回到账',
  SELL: '卖出',
  SWITCH: '转换',
  ACCOUNT_REBALANCE: '账户调仓',
  ACCOUNT_REBALANCE_CONFIRM: '账户调仓确认',
  REBALANCE: '调仓',
  REBALANCE_CONFIRM: '调仓确认',
  REBALANCE_BUY: '调仓买入',
  REBALANCE_SELL: '调仓卖出',
  DIVIDEND: '分红',
  FEE: '费用扣收',
  FEE_DEBIT: '费用扣收',
  FEE_DEDUCT: '费用扣收',
  TRADE_FEE: '交易费用',
  TRANSFER_IN: '转入',
  TRANSFER_OUT: '转出',
  OPEN_ACCOUNT: '开户入金',
  DAILY_INCOME: '日收益入账',
  ETF: '交易型开放式基金',
  LOF: '上市开放式基金',
  AI: '人工智能',
  API: '接口',
  PUBLISHED: '已发布',
  ARCHIVED: '已归档',
  VALIDATED: '校验通过',
  ANALYZED: '已完成偏离分析',
  PARTIAL_COMPLETED: '部分完成',
  PARTIAL_RESOLVED: '部分解决',
  PENDING_PUBLISH: '待发布',
  NORMAL: '正常',
  ATTENTION: '需关注',
  PASS: '通过',
  BLOCKED: '阻断',
}

function isInternalCodeText(value: string) {
  return internalCodePattern.test(value.trim())
}

function safeBusinessFallback(value: string, fallback = '未知') {
  return isInternalCodeText(value) ? fallback : value
}

export function businessEnumText(value?: string | number | null, fallback = '未知') {
  if (value === null || value === undefined || value === '') return fallback
  const source = String(value).trim()
  if (!source) return fallback
  const normalized = source.toUpperCase()
  if (businessEnumMap[normalized]) return businessEnumMap[normalized]
  if (/[\u4e00-\u9fa5]/.test(source)) {
    if (!/[A-Z]/.test(source)) return source.replace(/\s{2,}/g, ' ').replace(/\s*\/\s*$/, '').trim() || fallback
    let cleaned = source
    Object.entries(businessEnumMap).forEach(([code, label]) => {
      cleaned = cleaned
        .replace(new RegExp(`\\s*/\\s*${code}\\b`, 'g'), '')
        .replace(new RegExp(`\\b${code}\\b`, 'g'), label)
    })
    return cleaned.replace(/\s{2,}/g, ' ').replace(/\s*\/\s*$/, '').trim() || fallback
  }
  return safeBusinessFallback(source, fallback)
}

const failureReasonMap: Record<string, string> = {
  simulated_settlement_failure: '模拟交割失败',
  insufficient_balance: '可用资金不足',
  fund_subscription_restricted: '基金暂停申购',
  fund_redemption_restricted: '基金暂停赎回',
  account_restricted: '账户交易受限',
  invalid_order: '无效交易指令',
  settlement_timeout: '交割超时',
  system_error: '系统处理异常',
  fund_suspended: '基金暂停交易',
  fund_restricted: '基金交易受限',
  insufficient_share: '可用份额不足',
  nav_missing: '净值数据缺失',
  limit_exceeded: '超出交易限额',
  confirmation_failed: '基金确认失败',
  data_error: '数据异常',
}

const businessPhraseRules: Array<{ pattern: RegExp; text: string }> = [
  {
    pattern: /settlement confirmation failed|failed or partially confirmed|operation handling/i,
    text: '交割确认失败或部分确认，需要运营人员进行差错处理。',
  },
  {
    pattern: /same fund type.*acceptable risk|acceptable risk.*same fund type/i,
    text: '基金类型相同，风险等级在客户可承受范围内，适合作为替代基金。',
  },
  {
    pattern: /same fund type.*operator should review|operator should review.*same fund type/i,
    text: '基金类型相同，需复核账户风险承受能力后作为替代基金。',
  },
  {
    pattern: /tradable fund.*sufficient liquidity|operational backup candidate/i,
    text: '基金状态可交易且流动性满足要求，可作为人工复核备选方案。',
  },
  {
    pattern: /same fund type/i,
    text: '基金类型相同，可作为替代基金候选。',
  },
  {
    pattern: /acceptable risk/i,
    text: '风险等级在客户可承受范围内。',
  },
  {
    pattern: /retry order/i,
    text: '适合作为本次补单的替代基金。',
  },
]

export function toChineseBusinessText(value?: string | number | null, fallback = '-') {
  if (value === null || value === undefined || value === '') return fallback
  const source = cleanText(String(value)).trim()
  if (!source) return fallback

  const normalizedFailure = source.toLowerCase().replace(/[\s-]+/g, '_')
  if (failureReasonMap[normalizedFailure]) return failureReasonMap[normalizedFailure]

  const enumText = businessEnumText(source, '')
  if (enumText && enumText !== source && enumText !== '未知') return enumText

  const phrase = businessPhraseRules.find((rule) => rule.pattern.test(source))
  if (phrase) return phrase.text

  if (/[\u4e00-\u9fa5]/.test(source)) return enumText || source

  if (/[A-Za-z]/.test(source)) {
    return fallback
  }

  return source
}

export function failureReasonText(value?: string | null, fallback = '-') {
  if (!value) return fallback
  const source = cleanText(value).trim()
  if (!source) return fallback
  const normalized = source.toLowerCase().replace(/[\s-]+/g, '_')
  if (failureReasonMap[normalized]) return failureReasonMap[normalized]
  const businessText = toChineseBusinessText(source, '')
  if (businessText && businessText !== source) return businessText
  const enumText = businessEnumText(source, '')
  if (enumText && enumText !== source && enumText !== '未知') return enumText
  if (/[\u4e00-\u9fa5]/.test(source)) return source
  return safeBusinessFallback(source, fallback)
}

// 只用于展示；录入、估值和交易报文保留各自的精度和原始值。
type DisplayNumber = number | string | null | undefined
const displayPrecision = { minimumFractionDigits: 2, maximumFractionDigits: 6 }
const summaryDisplay = new Intl.NumberFormat('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
export function formatSummaryMoney(value?: DisplayNumber) {
  return displayNumber(value, summaryDisplay)
}
const moneyDisplay = new Intl.NumberFormat('zh-CN', displayPrecision)
const decimalDisplay = new Intl.NumberFormat('zh-CN', { ...displayPrecision, useGrouping: false })
const yuanDisplay = new Intl.NumberFormat('zh-CN', { ...displayPrecision, style: 'currency', currency: 'CNY' })

function displayNumber(value: DisplayNumber, formatter: Intl.NumberFormat, signed = false) {
  if (value == null || (typeof value === 'string' && !value.trim())) return '-'
  const n = Number(value)
  if (!Number.isFinite(n)) return '-'
  // 不显示因舍入产生的 -0.00 或 +0.00。
  if (Math.abs(n) < 0.0000005) return formatter.format(0)
  return (signed && n > 0 ? '+' : '') + formatter.format(n)
}

export function formatMoney(value?: DisplayNumber) {
  return displayNumber(value, moneyDisplay)
}

export function formatYuan(value?: DisplayNumber) {
  return displayNumber(value, yuanDisplay)
}

export function formatDecimal(value?: DisplayNumber, signed = false) {
  return displayNumber(value, decimalDisplay, signed)
}

export function formatPercent(value?: DisplayNumber) {
  const text = formatDecimal(value, true)
  return text === '-' ? text : `${text}%`
}

// 预检提示来自服务端。只格式化紧邻单位的数值，保留基金代码和订单号。
export function formatQuantityText(text: string) {
  return text.replace(/(?<![\w.,])[-+]?(?:0|[1-9]\d*)(?:\.\d+)?(?=\s*(?:份(?!额)|元|%))/g,
    number => displayNumber(number, moneyDisplay, number.startsWith('+')))
}

export function formatDate(value?: string | null) {
  if (!value) {
    return '-'
  }
  return value.slice(0, 10)
}

export function formatDateTimeMinute(value?: string | null) {
  if (!value) {
    return '-'
  }
  const normalized = value.replace('T', ' ')
  if (/^\d{4}-\d{2}-\d{2}$/.test(normalized)) {
    return `${normalized} 00:00`
  }
  return normalized.length >= 16 ? normalized.slice(0, 16) : normalized
}

export function riskText(value?: number | string | null) {
  const map: Record<string, string> = {
    '1': '低风险',
    '2': '中低风险',
    '3': '中风险',
    '4': '中高风险',
    '5': '高风险',
    LOW: '低风险',
    MEDIUM_LOW: '中低风险',
    MEDIUM: '中风险',
    MEDIUM_HIGH: '中高风险',
    HIGH: '高风险',
    VERY_HIGH: '高风险',
    C1: '保守型',
    C2: '稳健型',
    C3: '平衡型',
    C4: '成长型',
    C5: '进取型',
    R1: '低风险',
    R2: '中低风险',
    R3: '中风险',
    R4: '中高风险',
    R5: '高风险',
  }
  if (value === null || value === undefined || value === '') {
    return '未评级'
  }
  return map[String(value).toUpperCase()] || businessEnumText(value, '未评级')
}

export type ElementStatusType = 'primary' | 'success' | 'warning' | 'info' | 'danger'

export function riskType(value?: number | string | null): ElementStatusType {
  const normalized = String(value ?? '').toUpperCase()
  if (['1', 'LOW', 'C1', 'R1'].includes(normalized)) return 'success'
  if (['2', 'MEDIUM_LOW', 'C2', 'R2'].includes(normalized)) return 'primary'
  if (['3', 'MEDIUM', 'C3', 'R3'].includes(normalized)) return 'warning'
  if (['4', 'MEDIUM_HIGH', 'C4', 'R4', '5', 'HIGH', 'C5', 'R5'].includes(normalized)) return 'danger'
  return 'info'
}

export function statusText(value?: string | number | null) {
  const map: Record<string, string> = {
    ACTIVE: '启用',
    INACTIVE: '停用',
    LISTED: '已上架',
    SUSPENDED: '已暂停',
    OFFLINE: '已下架',
    TERMINATED: '已终止',
    DRAFT: '草稿',
    PENDING_APPROVAL: '待确认',
    APPROVED: '审批通过',
    REJECTED: '已驳回',
    UNDER_REVIEW: '审批中',
    ORDER_GENERATED: '已生成交易单',
    EXECUTING: '执行中',
    OPEN: '开放',
    CLOSED: '关闭',
    PENDING: '待确认',
    SUCCESS: '成功',
    PARTIAL_SUCCESS: '部分成功',
    FAILED: '失败',
    CREATED: '已创建',
    SUBMITTED: '已下单',
    PARTIAL_CONFIRMED: '部分确认',
    CONFIRMED: '已确认',
    CANCELLED: '已取消',
    CANCELED: '已取消',
    PROCESSING: '处理中',
    SETTLED: '已交割',
    ERROR_RETRY: '差错补单',
    RESUBMITTED: '已补单',
    SIGNED: '已签署',
    REVOKED: '已撤销',
    EXPIRED: '已过期',
    HANDLED: '已处理',
    IGNORED: '已忽略',
    PUBLISHED: '已发布',
    ARCHIVED: '已归档',
    VALIDATED: '校验通过',
    ANALYZED: '已完成偏离分析',
    PARTIAL_COMPLETED: '部分完成',
    PARTIAL_RESOLVED: '部分解决',
    PENDING_PUBLISH: '待发布',
    NORMAL: '正常',
    ATTENTION: '需关注',
    '1': '启用',
    '0': '停用',
  }
  if (value === null || value === undefined || value === '') {
    return '未知'
  }
  return map[String(value).toUpperCase()] || businessEnumText(value)
}

export function fundTypeText(value?: string | null) {
  const map: Record<string, string> = {
    INDEX: '指数型',
    FOF: '基金中基金',
    MIXED: '混合型',
    STOCK: '股票型',
    EQUITY: '股票型',
    BOND: '债券型',
    MONEY: '货币型',
    QDII: '境外投资型',
    COMMODITY: '商品型',
    OTHER: '其他类型',
    指数: '指数型',
    混合: '混合型',
    股票: '股票型',
    债券: '债券型',
    货币: '货币型',
    商品: '商品型',
  }
  if (!value) return ''
  return map[String(value).toUpperCase()] || map[String(value)] || businessEnumText(value, '其他类型')
}

export function assetClassText(value?: string | null) {
  const map: Record<string, string> = {
    INDEX: '权益类',
    STOCK: '权益类',
    EQUITY: '权益类',
    MIXED: '权益类',
    QDII: '权益类',
    FOF: '权益类',
    BOND: '固收类',
    MONEY: '货币类',
    COMMODITY: '商品及另类',
  }
  if (!value) return '其他'
  return map[String(value).toUpperCase()] || map[String(value)] || fundTypeText(value) || '其他'
}

export function productTypeText(value?: string | null) {
  const map: Record<string, string> = {
    PORTFOLIO: '投顾组合',
    FUND_PORTFOLIO: '基金组合',
    SMART_PORTFOLIO: '智能组合',
    STANDARD: '标准组合',
    CUSTOM: '定制组合',
    FOF: '基金中基金',
    STRATEGY_PRODUCT: '策略型组合产品',
    FOF_PRODUCT: '基金中基金产品',
    ASSET_ALLOCATION_PRODUCT: '大类资产配置产品',
    CUSTOM_PRODUCT: '自主配置产品',
  }
  if (!value) return '投顾组合'
  return map[String(value).toUpperCase()] || fundTypeText(value) || businessEnumText(value, '投顾组合')
}

export function orderTypeText(value?: string | null) {
  const map: Record<string, string> = {
    BUY: '买入',
    SUBSCRIBE: '申购',
    PURCHASE: '申购',
    REDEEM: '赎回',
    SELL: '卖出',
    ERROR_RETRY: '差错补单',
    ACCOUNT_REBALANCE: '账户调仓',
    REBALANCE: '调仓',
    DIVIDEND: '分红',
    FEE: '费用扣收',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

export function feeTypeText(value?: string | null) {
  return businessEnumText(value, '-')
}

export function disclosureTypeText(value?: string | null) {
  return businessEnumText(value, '-')
}

export function productStatusText(value?: string | number | null) {
  return statusText(value)
}

export function investmentPeriodText(value?: string | null) {
  const map: Record<string, string> = {
    SHORT: '短期',
    MEDIUM: '中期',
    LONG: '长期',
    SHORT_TERM: '短期',
    MEDIUM_TERM: '中期',
    LONG_TERM: '长期',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

export function flowTypeText(value?: string | null) {
  const map: Record<string, string> = {
    BUY_APPLY: '申购申请',
    BUY_CONFIRM: '申购确认',
    BUY_FREEZE: '买入冻结',
    TRANSIT: '卖出转在途', CASH_ARRIVE: '卖出款到账', STAGE_HOLD: '调仓冻结', STAGE_RELEASE: '调仓解冻',
    REDEEM_APPLY: '赎回申请',
    REDEEM_CONFIRM: '赎回确认',
    REDEEM_ARRIVE: '赎回到账',
    REDEEM_SUCCESS: '赎回到账',
    REBALANCE_CONFIRM: '调仓确认',
    ACCOUNT_REBALANCE_CONFIRM: '账户调仓确认',
    REBALANCE_BUY: '调仓买入',
    REBALANCE_SELL: '调仓卖出',
    ERROR_RETRY: '差错补单',
    ERROR_RETRY_CONFIRM: '差错补单确认',
    OPEN_ACCOUNT: '开户入金',
    DIVIDEND: '分红到账',
    TRANSFER_IN: '转入',
    TRANSFER_OUT: '转出',
    FEE: '费用扣收',
    FEE_DEBIT: '费用扣收',
    FEE_DEDUCT: '费用扣收',
    TRADE_FEE: '交易费用',
    INTEREST: '利息',
    DAILY: '日收益',
    DAILY_INCOME: '日收益入账',
    REDEEM: '赎回收益',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

export function agreementStatusText(value?: string | number | null) {
  const map: Record<string, string> = {
    SIGNED: '已签署',
    PENDING: '待签署',
    CANCELLED: '已撤销',
    CANCELED: '已撤销',
    REVOKED: '已撤销',
    TERMINATED: '已解约',
    EXPIRED: '已过期',
    ACTIVE: '可签署',
    INACTIVE: '已停用',
  }
  if (value === null || value === undefined || value === '') {
    return '未知'
  }
  return map[String(value).toUpperCase()] || statusText(value)
}

export const formatFundType = fundTypeText
export const formatRiskLevel = riskText
export const formatTradeType = orderTypeText
export const formatOrderStatus = statusText
export const formatAgreementStatus = agreementStatusText

export function strategyTypeText(value?: string | null) {
  const map: Record<string, string> = {
    ASSET_ALLOCATION: '大类资产配置策略',
    ASSET_ALLOC: '大类资产配置策略',
    FUND_ALLOCATION: '大类资产配置策略',
    FOF: '基金中基金策略',
    INDEX_PORTFOLIO: '指数增强组合策略',
    TIMING: '择时策略',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

export function strategyStatusText(value?: string | number | null) {
  const map: Record<string, string> = {
    DRAFT: '草稿',
    ACTIVE: '已启用',
    INACTIVE: '已停用',
    ARCHIVED: '已归档',
    PAUSED: '已停用',
  }
  if (value === null || value === undefined || value === '') return '未知'
  return map[String(value).toUpperCase()] || statusText(value)
}

export function strategyStatusType(value?: string | number | null): ElementStatusType {
  const normalized = String(value ?? '').toUpperCase()
  if (normalized === 'ACTIVE') return 'success'
  if (normalized === 'DRAFT') return 'info'
  if (normalized === 'ARCHIVED') return 'warning'
  if (normalized === 'INACTIVE' || normalized === 'PAUSED') return 'danger'
  return 'info'
}

export function assetTypeText(value?: string | null) {
  const map: Record<string, string> = {
    EQUITY: '权益类',
    STOCK: '权益类',
    BOND: '固收类',
    FIXED_INCOME: '固收类',
    MONEY: '货币现金类',
    MONEY_MARKET: '货币现金类',
    CASH: '货币现金类',
    COMMODITY: '商品及另类',
    ALTERNATIVE: '商品及另类',
    OVERSEAS: '海外资产',
    QDII: '海外资产',
    OTHER: '其他资产',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || map[String(value)] || businessEnumText(value, '-')
}

export function strategyRoleTypeText(value?: string | null) {
  const map: Record<string, string> = {
    CORE: '核心配置',
    SATELLITE: '卫星增强',
    DEFENSIVE: '防御配置',
    LIQUIDITY: '流动性管理',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

export function riskValidationStatusText(value?: string | null) {
  const map: Record<string, string> = {
    PASS: '通过',
    WARNING: '提示关注',
    BLOCKED: '阻断',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

export function riskValidationStatusType(value?: string | null): ElementStatusType {
  const normalized = String(value ?? '').toUpperCase()
  if (normalized === 'PASS') return 'success'
  if (normalized === 'WARNING') return 'warning'
  if (normalized === 'BLOCKED') return 'danger'
  return 'info'
}

export function backtestStatusText(value?: string | number | null) {
  const map: Record<string, string> = {
    PENDING: '待执行',
    RUNNING: '执行中',
    SUCCESS: '已完成',
    PARTIAL_SUCCESS: '部分完成',
    FAILED: '执行失败',
    CANCELLED: '已取消',
    CANCELED: '已取消',
  }
  if (value === null || value === undefined || value === '') return '未知'
  return map[String(value).toUpperCase()] || '未知'
}

export function backtestStatusType(value?: string | number | null): ElementStatusType {
  const normalized = String(value ?? '').toUpperCase()
  if (normalized === 'SUCCESS') return 'success'
  if (normalized === 'RUNNING') return 'primary'
  if (normalized === 'PENDING') return 'info'
  if (normalized === 'PARTIAL_SUCCESS') return 'warning'
  if (normalized === 'FAILED') return 'danger'
  if (normalized === 'CANCELLED' || normalized === 'CANCELED') return 'warning'
  return 'info'
}

export function backtestCycleText(value?: string | null) {
  const map: Record<string, string> = {
    NONE: '不调仓',
    WEEKLY: '每周',
    MONTHLY: '每月',
    QUARTERLY: '每季度',
    SEMI_ANNUAL: '每半年',
    ANNUAL: '每年',
    YEARLY: '每年',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || '-'
}

export function backtestBenchmarkText(value?: string | null) {
  const map: Record<string, string> = {
    NONE: '不设基准',
    EQUITY_BENCHMARK: '权益基准',
    BALANCED_BENCHMARK: '均衡基准',
    BOND_BENCHMARK: '固收基准',
    CUSTOM: '自定义基准',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || '-'
}

export function missingNavMethodText(value?: string | null) {
  const map: Record<string, string> = {
    FORWARD_FILL: '向前补齐',
    SKIP_DATE: '跳过日期',
    EXCLUDE_FUND: '排除基金',
    FAIL: '终止任务',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || '-'
}

export function backtestTradeDirectionText(value?: string | null) {
  const map: Record<string, string> = {
    INITIAL_BUY: '初始买入',
    REBALANCE_BUY: '调仓买入',
    REBALANCE_SELL: '调仓卖出',
    BUY: '买入',
    SELL: '卖出',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || '-'
}

const stablePortfolioNames = [
  '稳健配置精选组合',
  '核心资产均衡组合',
  '低波动债券增强组合',
  '红利价值长期组合',
  '全球视野进取组合',
  '成长进取科技组合',
  '现金管理增强组合',
  '养老目标稳健组合',
  '科技创新优选组合',
  '多资产稳健增值组合',
]

const portfolioNameAliases: Record<string, string> = {
  稳健增利精选组合: '稳健配置精选组合',
  均衡配置优选组合: '核心资产均衡组合',
  沪深300增强投顾组合: '核心资产均衡组合',
}

const dirtySuffixPattern = /\b(?:56DANGOA|13XCQRMT|DMK1R5|S5GLY8|7NUBMG|20260611134956DANGOA|20260611134713XCQRMT)\b/g
const technicalMarkerPattern = /\b(?:E2E|DEMO|TEST)_[A-Z0-9_-]+\b/gi

function escapeRegExp(value: string) {
  return value.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
}

function decodeDisplayText(value?: string | null) {
  if (!value) {
    return ''
  }
  const replacementChar = '\ufffd'
  const latin1Markers = ['\u00c3', '\u00c2', '\u00e4\u00b8', '\u00e5', '\u00e6', '\u00e7']
  const hasMojibake =
    /[\u0080-\u009f\ue000-\uf8ff]/.test(value) ||
    [replacementChar, ...latin1Markers].some((marker) => value.includes(marker))
  if (!hasMojibake) {
    return value
  }
  try {
    const bytes = Uint8Array.from(Array.from(value), (char) => char.charCodeAt(0) & 0xff)
    const decoded = new TextDecoder('utf-8', { fatal: false }).decode(bytes)
    return decoded && !decoded.includes(replacementChar) && decoded !== value ? decoded : value
  } catch {
    return value
  }
}

export function sanitizeProductCode(value?: string | null) {
  const text = decodeDisplayText(value).trim().toUpperCase()
  if (!text) {
    return ''
  }
  if (/^RA20260(?:0[1-9]|10)$/.test(text)) {
    return text
  }
  if (text.includes('DANGOA') || text.endsWith('56DANGOA')) {
    return 'RA2026001'
  }
  if (text.includes('XCQRMT') || text.endsWith('13XCQRMT')) {
    return 'RA2026002'
  }
  if (/^RA20260611[0-9A-Z]*$/.test(text)) {
    return 'RA2026001'
  }
  if (/^(?:E2E|DEMO|TEST)_/.test(text) || /PLAYWRIGHT|PORTFOLIO PRODUCT|SMOKE TEST/.test(text)) {
    return ''
  }
  return text.replace(dirtySuffixPattern, '').trim()
}

export function sanitizeDisplayName(value?: string | null) {
  let text = decodeDisplayText(value).trim()
  if (!text) {
    return ''
  }

  for (const [source, target] of Object.entries(portfolioNameAliases)) {
    text = text.replace(new RegExp(escapeRegExp(source), 'g'), target)
  }

  const stableNamePattern = new RegExp(`(${stablePortfolioNames.map(escapeRegExp).join('|')})\\s*[A-Z0-9]{5,}\\b`, 'g')
  text = text
    .replace(technicalMarkerPattern, '')
    .replace(/\s*·\s*V\d+(?:\.\d+)*$/i, '')
    .replace(/ v\d+(?= · \d{4}-\d\d-\d\d)/gi, '')
    .replace(/\b(?:E2E|DEMO|TEST)\b/gi, '')
    .replace(/Playwright/gi, '')
    .replace(/portfolio product/gi, '组合产品')
    .replace(/smoke test/gi, '')
    .replace(/\brandom(?:Suffix)?\b/gi, '')
    .replace(/\brunId\b/gi, '')
    .replace(/\bbatch\b/gi, '')
    .replace(/批次\s*[A-Z0-9_-]{4,}/gi, '')
    .replace(stableNamePattern, '$1')
    .replace(/([\u4e00-\u9fa5]{2,}组合)\s*[A-Z0-9]{5,}\b/g, '$1')
    .replace(/\bRA20260611[0-9A-Z]*\b/g, (code) => sanitizeProductCode(code))
    .replace(dirtySuffixPattern, '')
    .replace(/([\u4e00-\u9fa5])\s+([\u4e00-\u9fa5])/g, '$1$2')
    .replace(/\s{2,}/g, ' ')
    .trim()

  return text
}

export function cleanText(value?: string | null) {
  return sanitizeDisplayName(value)
}

export function isTestDisplayText(...values: unknown[]) {
  return values.some((value) => {
    if (value === null || value === undefined) {
      return false
    }
    const text = decodeDisplayText(String(value)).trim()
    const normalized = text.toLowerCase()
    return (
      normalized.includes('demo') ||
      normalized.includes('e2e') ||
      normalized.includes('test') ||
      normalized.includes('playwright') ||
      normalized.includes('mock') ||
      normalized.includes('random') ||
      normalized.includes('runid') ||
      normalized.includes('batch') ||
      normalized.includes('noperm') ||
      normalized.includes('errorretry') ||
      normalized.includes('smoke test') ||
      normalized.includes('portfolio product') ||
      normalized.includes('example.test') ||
      /^RA20260611[0-9A-Z]*$/.test(text) ||
      /[\u4e00-\u9fa5]{2,}组合\s*[A-Z0-9]{5,}\b/.test(text) ||
      text.includes('E2E_') ||
      text.includes('TEST_') ||
      text.includes('DEMO_') ||
      normalized.includes('portfolio product') ||
      normalized.includes('smoke test product')
    )
  })
}

export function cleanDisplayText(value?: string | null) {
  return isTestDisplayText(value) ? '' : cleanText(value)
}

export function filterDisplayRecords<T extends object>(records: T[], fields?: Array<keyof T | string>) {
  return records.filter((record) => {
    const source = record as Record<string, unknown>
    const values = fields?.length
      ? fields.map((field) => source[String(field)])
      : Object.values(source)
    return !isTestDisplayText(...values)
  })
}

export function normalizeRatio(value?: number | string | null) {
  const numeric = toNumber(value)
  if (Math.abs(numeric) <= 1) {
    return numeric * 100
  }
  return numeric
}

export function factorTypeText(value?: string | null) {
  const map: Record<string, string> = {
    BASIC: '基础因子',
    BASE: '基础因子',
    DERIVED: '衍生因子',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

export function factorCategoryText(value?: string | null) {
  const map: Record<string, string> = {
    'CAT-3': '区间收益',
    'CAT-4': '风险收益',
    'CAT-5': '复合评分',
    RETURN: '收益类',
    RISK: '风险类',
    RISK_ADJUSTED: '风险调整收益类',
    SCALE: '规模与流动性类',
    STYLE: '风格类',
    HOLDING: '持仓与集中度类',
    STABILITY: '稳定性类',
    SCORE: '综合评分类',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

export function factorSourceTypeText(value?: string | null) {
  const map: Record<string, string> = {
    MANUAL: '手工维护',
    LOCAL: '本地文件',
    API: '外部服务',
    CSV: '表格导入',
    XLSX: '表格导入',
    IMPORT: '文件导入',
    DATABASE: '数据库',
    SCRIPT: '脚本计算',
    SQL: '数据库',
    PYTHON: '脚本计算',
    DERIVED: '计算生成',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

export function factorStatusText(value?: string | number | null) {
  const map: Record<string, string> = {
    ACTIVE: '已启用',
    ENABLED: '已启用',
    INACTIVE: '已停用',
    DISABLED: '已停用',
    SUCCESS: '成功',
    PARTIAL_SUCCESS: '部分成功',
    FAILED: '失败',
    RUNNING: '计算中',
    PROCESSING: '处理中',
    PENDING: '待执行',
  }
  if (value === null || value === undefined || value === '') return '-'
  return map[String(value).toUpperCase()] || statusText(value)
}

export function factorDirectionText(value?: string | null) {
  const map: Record<string, string> = {
    POSITIVE: '正向',
    NEGATIVE: '负向',
    NEUTRAL: '中性',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

export function normalizationMethodText(value?: string | null) {
  const map: Record<string, string> = {
    ZSCORE: 'Z-Score标准化',
    MIN_MAX: '极差标准化',
    PERCENTILE: '百分位排名',
    NONE: '不标准化',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

export function missingValueMethodText(value?: string | null) {
  const map: Record<string, string> = {
    EXCLUDE: '排除样本',
    MEAN: '均值填充',
    MEDIAN: '中位数填充',
    ZERO: '零值填充',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

export function outlierMethodText(value?: string | null) {
  const map: Record<string, string> = {
    NONE: '不处理',
    WINSORIZE: '缩尾处理',
    CLIP_3SIGMA: '3σ截断',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

export function sourceFactorTypeText(value?: string | null) {
  const map: Record<string, string> = {
    BASE: '基础因子',
    DERIVED: '衍生因子',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

export function styleNameText(value?: string | null) {
  const map: Record<string, string> = {
    BALANCED: '均衡型',
    STYLE_GROW: '进取型',
    STYLE_DEF: '防御型',
    STYLE_TACT: '轮动型',
    STYLE_CORE: '长期配置型',
    STYLE_BAR: '杠铃型',
    STYLE_STEADY: '稳健型',
    STYLE_MULTI: '均衡型',
    STYLE_LOSS: '风险暴露型',
    STYLE_GROWTH: '成长型',
    STYLE_VALUE: '价值型',
    STYLE_BALANCED: '均衡型',
    STYLE_DEFENSIVE: '防御型',
    STYLE_AGGRESSIVE: '进取型',
    STYLE_DIVIDEND: '红利型',
    STYLE_LOW_VOL: '低波动型',
    STYLE_LOW_VOLATILITY: '低波动型',
    STYLE_MOMENTUM: '动量型',
    STYLE_QUALITY: '质量型',
    STYLE_INCOME: '收益型',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '未知风格')
}

export function calculationFrequencyText(value?: string | null) {
  const map: Record<string, string> = {
    DAILY: '日频',
    WEEKLY: '周频',
    MONTHLY: '月频',
    QUARTERLY: '季频',
    YEARLY: '年频',
    日频: '日频',
    周频: '周频',
    月频: '月频',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || map[String(value)] || businessEnumText(value, '-')
}

export function formatFactorValue(value?: number | string | null, unit?: string | null) {
  if (value === null || value === undefined || value === '') return '-'
  const numeric = toNumber(value)
  const normalizedUnit = String(unit || '')
  if (normalizedUnit.includes('百分') || normalizedUnit.includes('比例')) {
    const percent = Math.abs(numeric) <= 1 ? numeric * 100 : numeric
    return `${formatDecimal(percent)}%`
  }
  if (normalizedUnit.includes('金额')) {
    return formatMoney(numeric / 100000000) + '亿'
  }
  if (normalizedUnit.includes('天')) {
    return `${numeric.toFixed(0)}天`
  }
  if (normalizedUnit.includes('次')) {
    return `${numeric.toFixed(0)}次`
  }
  return formatDecimal(numeric)
}

export function rebalanceModeText(value?: string | null) {
  const map: Record<string, string> = {
    STRATEGY_REBALANCE: '策略再平衡',
    PRODUCT_REBALANCE: '产品主动调仓',
    RISK_WARNING: '风险预警触发',
    MANUAL: '人工发起',
    PERIODIC: '周期调仓',
    THRESHOLD: '偏离阈值触发',
    HOLDING_DEVIATION: '持仓偏离',
    RISK_ADJUSTMENT: '风险调整',
    HYBRID: '综合调仓',
    WARNING: '预警触发',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

export function rebalanceReasonText(value?: string | null) {
  if (!value) return '-'
  const source = String(value).trim()
  if (!source) return '-'
  const normalized = source.toUpperCase().replace(/[\s-]+/g, '_')
  const map: Record<string, string> = {
    TRADE_LIFECYCLE_ACCEPTANCE_TASK: '交易生命周期验收流程触发',
    TRADE_LIFECYCLE_REJECT_TASK: '交易生命周期驳回流程触发',
    TRADE_LIFECYCLE_ACCEPTANCE: '交易生命周期验收流程触发',
    TRADE_LIFECYCLE_REJECT: '交易生命周期驳回流程触发',
    STRATEGY_REBALANCE: '策略再平衡触发',
    PRODUCT_REBALANCE: '产品主动调仓触发',
    RISK_WARNING: '风险预警触发',
    MANUAL: '人工发起',
    THRESHOLD: '偏离阈值触发',
    PERIODIC: '周期调仓触发',
    HOLDING_DEVIATION: '持仓偏离触发',
    RISK_ADJUSTMENT: '风险调整触发',
    HYBRID: '综合再平衡触发',
    WARNING: '预警触发',
  }
  if (map[normalized]) return map[normalized]
  if (/[\u4e00-\u9fa5]/.test(source)) return businessEnumText(source, source)
  const mapped = businessEnumText(source, '-')
  if (mapped !== '-' && mapped !== source) return mapped
  return '业务流程触发'
}

interface RebalanceDisplaySource {
  taskName?: string | null
  productId?: number | string | null
  productCode?: string | null
  productName?: string | null
  strategyId?: number | string | null
  strategyCode?: string | null
  strategyName?: string | null
  triggerReason?: string | null
}

function hasBareEnglishDisplay(value?: string | null) {
  const source = String(value || '').trim()
  return Boolean(source && /[A-Za-z]/.test(source) && !/[\u4e00-\u9fa5]/.test(source))
}

export function rebalanceProductNameText(row: RebalanceDisplaySource) {
  const productName = cleanText(row.productName)
  if (productName) return productName
  if (cleanText(row.strategyName)) return '暂未关联组合产品'
  return '组合产品信息缺失'
}

export function rebalanceProductMetaText(row: RebalanceDisplaySource) {
  const productName = cleanText(row.productName)
  if (productName) {
    return row.productCode || (row.productId ? String(row.productId) : '-')
  }
  const strategyName = cleanText(row.strategyName)
  if (strategyName) {
    return `策略：${strategyName}`
  }
  const fields = [
    row.productId ? `产品内部编号：${row.productId}` : '',
    row.strategyId ? `策略内部编号：${row.strategyId}` : '',
    row.strategyCode ? `策略编码：${row.strategyCode}` : '',
  ].filter(Boolean)
  return fields.join(' / ') || '请检查任务关联字段'
}

export function rebalanceTaskNameText(row: RebalanceDisplaySource) {
  const rawName = cleanText(row.taskName)
  const reason = rebalanceReasonText(row.triggerReason)
  const subject = cleanText(row.productName) || cleanText(row.strategyName) || '组合'
  if (!rawName || hasBareEnglishDisplay(rawName) || /^[A-Z0-9_ /\-]+$/.test(rawName)) {
    return `${subject}${reason === '-' ? '调仓' : reason.replace(/触发$/, '')}`
  }
  return businessEnumText(rawName, rawName)
}

export function rebalanceCycleText(value?: string | null) {
  const map: Record<string, string> = {
    WEEKLY: '每周',
    MONTHLY: '每月',
    QUARTERLY: '每季度',
    SEMI_ANNUAL: '每半年',
    ANNUAL: '每年',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

export function rebalanceTriggerStatusText(value?: string | null) {
  const map: Record<string, string> = {
    NOT_TRIGGERED: '未触发',
    TRIGGERED: '已触发',
    SUGGESTED: '已生成建议',
    TASK_CREATED: '已生成任务',
    IGNORED: '已忽略',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

export function rebalanceTaskStatusText(value?: string | null) {
  const map: Record<string, string> = {
    DRAFT: '草稿',
    PENDING_APPROVAL: '审批中',
    SUBMITTED: '已提交',
    UNDER_REVIEW: '审批中',
    APPROVED: '审批通过',
    ORDER_GENERATED: '已生成交易单',
    EXECUTING: '执行中',
    PENDING: '待处理',
    CONFIRMED: '已确认',
    REJECTED: '已驳回',
    CANCELLED: '已取消',
    CANCELED: '已取消',
    COMPLETED: '已完成',
    CREATED: '已创建',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || statusText(value)
}

export function rebalanceTaskStatusType(value?: string | null): ElementStatusType {
  const normalized = String(value ?? '').toUpperCase()
  if (normalized === 'CONFIRMED' || normalized === 'COMPLETED' || normalized === 'APPROVED') return 'success'
  if (normalized === 'PENDING' || normalized === 'CREATED') return 'warning'
  if (normalized === 'REJECTED' || normalized === 'CANCELLED' || normalized === 'CANCELED') return 'danger'
  if (normalized === 'DRAFT') return 'info'
  return 'info'
}

export function rebalanceDirectionText(value?: string | null) {
  const map: Record<string, string> = {
    MIXED: '双向',
    BUY: '买入',
    SELL: '卖出',
    HOLD: '保持',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

export function warningLevelText(value?: string | null) {
  const map: Record<string, string> = {
    INFO: '提示',
    LOW: '低',
    MEDIUM: '中',
    HIGH: '高',
    CRITICAL: '严重',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

export function warningLevelType(value?: string | null): ElementStatusType {
  const normalized = String(value ?? '').toUpperCase()
  if (normalized === 'CRITICAL' || normalized === 'HIGH') return 'danger'
  if (normalized === 'MEDIUM') return 'warning'
  if (normalized === 'LOW') return 'primary'
  return 'info'
}

export function warningStatusText(value?: string | null) {
  const map: Record<string, string> = {
    OPEN: '待处理',
    ACKNOWLEDGED: '已确认',
    PROCESSING: '处理中',
    RESOLVED: '已解决',
    IGNORED: '已忽略',
    CLOSED: '已关闭',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

export function warningStatusType(value?: string | null): ElementStatusType {
  const normalized = String(value ?? '').toUpperCase()
  if (normalized === 'RESOLVED' || normalized === 'CLOSED') return 'success'
  if (normalized === 'PROCESSING') return 'warning'
  if (normalized === 'OPEN') return 'danger'
  if (normalized === 'ACKNOWLEDGED') return 'primary'
  if (normalized === 'IGNORED') return 'info'
  return 'info'
}

export function warningTypeText(value?: string | null) {
  const map: Record<string, string> = {
    RETURN_DROP: '收益下降',
    DRAWDOWN_LIMIT: '回撤超限',
    VOLATILITY_LIMIT: '波动率超限',
    FUND_CONCENTRATION: '单基金集中度',
    COMPANY_CONCENTRATION: '基金公司集中度',
    INDUSTRY_CONCENTRATION: '行业集中度',
    ASSET_DEVIATION: '资产偏离',
    CASH_SHORTAGE: '现金不足',
    RISK_LEVEL_CHANGE: '风险等级变化',
    NAV_MISSING: '净值缺失',
    REBALANCE_REQUIRED: '建议再平衡',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

export function monitorOperatorText(value?: string | null) {
  const map: Record<string, string> = {
    GT: '大于',
    GE: '大于等于',
    LT: '小于',
    LE: '小于等于',
    ABS_GT: '绝对值大于',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

export function monitorRiskStatusText(value?: string | null) {
  const map: Record<string, string> = {
    NORMAL: '正常',
    ATTENTION: '需关注',
    WARNING: '预警',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}
