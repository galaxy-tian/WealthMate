import type { RouteRecordRaw } from 'vue-router'
import { defaultEntryPath, isResearchRole, normalizedRoles } from './workspaceAccess'

export type AccountWorkspace = 'research' | 'operation' | 'client'

export function accountRoute(workspace: AccountWorkspace): RouteRecordRaw {
  return {
    path: '/' + workspace + '/me',
    name: workspace + '-personal-account',
    component: () => import('@/views/account/PersonalAccountView.vue'),
    meta: { title: '个人中心', hidePageTitle: true, accountWorkspace: workspace },
  }
}

// 老书签在用户信息加载后分流。来源只能选择已授权的工作台，不接受任意返回地址。
export function legacyAccountPath(roles: string[], from: unknown) {
  if ((from === 'research' || from === 'factor') && isResearchRole(roles)) return '/research/me'
  const home = defaultEntryPath(roles)
  if (home === '/operation/workbench') return '/operation/me'
  if (home === '/client/home') return '/client/me'
  return '/research/me'
}

export function personalTabs(workspace: unknown, roles: string[]) {
  const items = [{ key: 'profile', label: '个人资料' }]
  if (workspace === 'client') items.push({ key: 'investor', label: '投资档案' })
  if (workspace === 'research' && normalizedRoles(roles).includes('RESEARCHER')) {
    items.push({ key: 'preferences', label: '研究偏好' }, { key: 'display', label: '个性化显示' })
  }
  items.push({ key: 'password', label: '修改密码' })
  return items
}
