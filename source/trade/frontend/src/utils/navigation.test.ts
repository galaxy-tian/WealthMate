import { describe, expect, it } from 'vitest'
import { userMenuLinks, visibleNavigation, workspaceLinks } from './navigation'
import { canAccessPath, defaultEntryPath } from './workspaceAccess'

describe('导航与页面权限', () => {
  it.each([
    ['OPERATOR', '/operation/workbench'],
    ['trader', '/operation/workbench'],
    ['RESEARCHER', '/dashboard'],
    ['research', '/dashboard'],
    ['CLIENT', '/client/home'],
  ])('%s 只有一个工作台，不提供越权切换入口', (role, path) => {
    expect(workspaceLinks([role]).map(link => link.path)).toEqual([path])
    expect(defaultEntryPath([role])).toBe(role === 'RESEARCHER' ? '/research.html' : path)
    expect(userMenuLinks([role], false).map(link => link.path)).toEqual(['/me'])
  })

  it('运营人员可查看风险预警，系统管理、日志审计仅限管理员', () => {
    expect(canAccessPath('/operation/strategy-warnings/46', ['OPERATOR'])).toBe(true)
    expect(canAccessPath('/operation/strategy-warnings', ['RESEARCHER'])).toBe(false)
    expect(canAccessPath('/system/operation-logs', ['RESEARCHER'])).toBe(false)
    expect(userMenuLinks(['ADMIN'], false).map(link => link.title)).toEqual(['个人中心', '系统管理', '日志审计'])
    expect(defaultEntryPath(['ADMIN'])).toBe('/operation/workbench')
    expect(workspaceLinks(['ADMIN']).map(link => link.path)).toEqual(['/dashboard', '/operation/workbench'])
  })

  it('保留多角色账号被授权的所有工作台，但普通客户仅有个人中心', () => {
    expect(userMenuLinks(['CLIENT'], true).map(link => link.title)).toEqual(['个人中心'])
    expect(workspaceLinks(['super_admin', 'CLIENT']).map(link => link.title)).toEqual(['研究分析工作台', '运营管理工作台', '用户端'])
    expect(workspaceLinks([])).toEqual([])
    expect(canAccessPath('/operation-other', ['OPERATOR'])).toBe(false)
  })

  it('按子页面权限过滤，移除空分组且切换角色不会污染原始菜单', () => {
    const menus = [
      { path: '/dashboard' },
      { path: '/research-root', children: [{ path: '/funds' }, { path: '/system/operation-logs' }] },
      { path: '/trade-root', children: [{ path: '/operation/trades' }] },
    ]
    expect(visibleNavigation(menus, ['RESEARCHER'])).toEqual([
      menus[0], { path: '/research-root', children: [{ path: '/funds' }] },
    ])
    expect(visibleNavigation(menus, ['OPERATOR'])).toEqual([menus[2]])
    expect(visibleNavigation(menus, ['ADMIN'])).toEqual(menus)
    expect(visibleNavigation(menus, [])).toEqual([])
  })
})
