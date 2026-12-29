import { canAccessPath } from './workspaceAccess'

// 分组的 path/key 仅用于展开菜单；只有实际页面需要鉴权。过滤后不保留空分组。
export function visibleNavigation<T extends { path?: string; children?: T[] }>(items: readonly T[], roles: string[]): T[] {
  const result: T[] = []
  for (const item of items) {
    if (item.children) {
      const children = visibleNavigation(item.children, roles)
      if (children.length) result.push({ ...item, children })
    } else if (item.path && canAccessPath(item.path, roles)) {
      result.push(item)
    }
  }
  return result
}

const workspaces = [
  { path: '/dashboard', title: '研究分析工作台', label: '研究分析' },
  { path: '/operation/workbench', title: '运营管理工作台', label: '运营管理' },
  { path: '/client/home', title: '用户端', label: '用户端' },
]

export function workspaceLinks(roles: string[]) {
  return visibleNavigation(workspaces, roles)
}

const staffLinks = [
  { path: '/system/users', title: '系统管理' },
  { path: '/system/operation-logs', title: '日志审计' },
]
export function userMenuLinks(roles: string[], client: boolean) {
  return visibleNavigation([
    { path: '/me', title: '个人中心' },
    ...(client ? [] : staffLinks),
  ], roles)
}
