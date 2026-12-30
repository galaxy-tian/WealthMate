const ADMIN_ROLES = ['ADMIN', 'SUPER_ADMIN'] as const
const OPERATION_ROLES = [
  'OPERATION',
  'OPERATIONS',
  'OPERATOR',
  'TRADER',
  'OPERATION_ADMIN',
  'TRADE_OPERATOR',
  'PRODUCT_OPERATOR',
  'RISK_OPERATOR',
] as const
const RESEARCH_ROLES = [
  'RESEARCH',
  'RESEARCHER',
  'ANALYST',
  'INVESTMENT_RESEARCH',
  'INVEST_RESEARCH',
  'FACTOR_ANALYST',
  'PORTFOLIO_MANAGER',
] as const
const CLIENT_ROLES = ['CLIENT', 'CUSTOMER'] as const

export function normalizedRoles(roles: string[]) {
  return roles.map((role) => String(role).trim().toUpperCase())
}

export function isAdminRole(roles: string[]) {
  return normalizedRoles(roles).some((role) => ADMIN_ROLES.includes(role as typeof ADMIN_ROLES[number]))
}

export function isOperationRole(roles: string[]) {
  return normalizedRoles(roles).some((role) => OPERATION_ROLES.includes(role as typeof OPERATION_ROLES[number]))
}

export function isResearchRole(roles: string[]) {
  return normalizedRoles(roles).some((role) => RESEARCH_ROLES.includes(role as typeof RESEARCH_ROLES[number]))
}

export function isClientRole(roles: string[]) {
  return normalizedRoles(roles).some((role) => CLIENT_ROLES.includes(role as typeof CLIENT_ROLES[number]))
}

export function defaultEntryPath(roles: string[]) {
  if (isAdminRole(roles)) return '/operation/workbench'
  if (normalizedRoles(roles).includes('RESEARCHER')) return '/research.html'
  if (isResearchRole(roles)) return '/dashboard'
  if (isOperationRole(roles)) return '/operation/workbench'
  return '/client/home'
}

export function canAccessPath(path: string, roles: string[]) {
  const normalizedPath = path.split(/[?#]/, 1)[0].toLowerCase()
  const within = (root: string) => normalizedPath === root || normalizedPath.startsWith(`${root}/`)
  if (normalizedPath === '/403' || normalizedPath === '/login') return true
  if (normalizedPath === '/me') return roles.length > 0
  if (normalizedPath === '/research/me') return isAdminRole(roles) || isResearchRole(roles)
  if (within('/client') || within('/portfolios')) return isClientRole(roles)
  if (within('/system') || within('/fund-data')) return isAdminRole(roles)
  if (within('/operation')) return isAdminRole(roles) || isOperationRole(roles)
  if (isResearchWorkspacePath(normalizedPath)) return isAdminRole(roles) || isResearchRole(roles)
  return false
}

export function isResearchWorkspacePath(path: string) {
  return [
    '/dashboard',
    '/factors',
    '/factor-trees',
    '/derived-factors',
    '/style-factors',
    '/style-profiles',
    '/factor-calculations',
    '/factor-import-logs',
    '/funds',
    '/fund-companies',
    '/fund-managers',
    '/research-baskets',
    '/product-compare',
  ].some((prefix) => path === prefix || path.startsWith(`${prefix}/`))
}
