export const PERMISSIONS = {
  PORTFOLIO_APPROVAL_SUBMIT: 'portfolio:approval:submit',
  PORTFOLIO_APPROVAL_DECISION: 'portfolio:approval:decision',
  PORTFOLIO_PRODUCT_LIST: 'portfolio:product:list',
  PORTFOLIO_PRODUCT_SUSPEND: 'portfolio:product:suspend',
  PORTFOLIO_PRODUCT_STATUS: 'portfolio:product:status',
  PORTFOLIO_HOLDING_SAVE: 'portfolio:holding:save',
  PORTFOLIO_RULE_SAVE: 'portfolio:rule:save',
  PORTFOLIO_DISCLOSURE_CREATE: 'portfolio:disclosure:create',
  PORTFOLIO_DISCLOSURE_UPDATE: 'portfolio:disclosure:update',
  PORTFOLIO_DISCLOSURE_PUBLISH: 'portfolio:disclosure:publish',
  PORTFOLIO_DISCLOSURE_ARCHIVE: 'portfolio:disclosure:archive',
  REBALANCE_APPROVE: 'rebalance:approve',
  REBALANCE_REJECT: 'rebalance:reject',
  TRADE_SETTLEMENT_CONFIRM: 'trade:settlement:confirm',
  TRADE_DELIVERY_CONFIRM: 'trade:delivery:confirm',
  TRADE_ERROR_RESUBMIT: 'trade:error:resubmit',
} as const

export type PermissionCode = (typeof PERMISSIONS)[keyof typeof PERMISSIONS]

export const NO_PERMISSION_TIP = '无权限操作'

export const PAGE_DENIED = '当前账号无权访问该页面。'
