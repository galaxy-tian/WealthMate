import type { SysMenu } from '@/types/system'

export function normalizeMenuPath(path?: string | null) {
  if (!path) {
    return ''
  }
  if (path.startsWith('/')) {
    return path
  }
  return `/${path}`
}

export function flattenMenus(menus: SysMenu[] = []): SysMenu[] {
  const result: SysMenu[] = []

  const walk = (nodes: SysMenu[]) => {
    nodes
      .slice()
      .sort((left, right) => (left.sortNo ?? 0) - (right.sortNo ?? 0))
      .forEach((node) => {
        result.push(node)
        if (node.children?.length) {
          walk(node.children)
        }
      })
  }

  walk(menus)
  return result
}

export function toMenuPath(menu: SysMenu) {
  return normalizeMenuPath(menu.path) || normalizeMenuPath(menu.menuCode)
}

export function buildMenuBreadcrumb(path: string, menus: SysMenu[]) {
  const trail: SysMenu[] = []
  const targetPath = normalizeMenuPath(path)

  const search = (nodes: SysMenu[], stack: SysMenu[]) => {
    for (const node of nodes) {
      const currentStack = [...stack, node]
      const nodePath = toMenuPath(node)
      if (nodePath && nodePath === targetPath) {
        trail.splice(0, trail.length, ...currentStack)
        return true
      }
      if (node.children?.length && search(node.children, currentStack)) {
        return true
      }
    }
    return false
  }

  search(menus, [])
  return trail
}
