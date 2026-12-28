import { describe, expect, it } from 'vitest'
import { accountRoute, legacyAccountPath, personalTabs } from './accountNavigation'
import { canAccessPath } from './workspaceAccess'
import { systemRoutes } from '@/router/modules/system'

describe('个人中心保留当前工作台', () => {
  it.each([
    ['RESEARCHER', 'research', ['profile', 'preferences', 'display', 'password']],
    ['CLIENT', 'client', ['profile', 'investor', 'password']],
    ['TRADER', 'operation', ['profile', 'password']],
    ['ADMIN', 'operation', ['profile', 'password']],
  ] as const)('%s 的旧链接和分端入口', (role, workspace, tabs) => {
    const path = accountRoute(workspace).path
    expect(legacyAccountPath([role], undefined)).toBe(path)
    expect(canAccessPath(path, [role])).toBe(true)
    expect(personalTabs(workspace, [role]).map(t => t.key)).toEqual(tabs)
  })

  it('因子旧链接按身份回到研究端，伪造来源不会给客户研究权限', () => {
    expect(legacyAccountPath(['RESEARCHER'], 'factor')).toBe('/research/me')
    expect(legacyAccountPath(['CLIENT'], 'factor')).toBe('/client/me')
    expect(canAccessPath('/research/me', ['CLIENT'])).toBe(false)
    expect(canAccessPath('/client/me?tab=investor', ['TRADER'])).toBe(false)
    expect(canAccessPath('/operation/me', ['RESEARCHER'])).toBe(false)
  })

  it('多角色用户只显示当前工作台的专属选项', () => {
    const roles = ['ADMIN', 'CLIENT', 'RESEARCHER']
    expect(personalTabs('operation', roles).map(t => t.key)).toEqual(['profile', 'password'])
    expect(personalTabs('research', roles).some(t => t.key === 'investor')).toBe(false)
    expect(personalTabs('client', roles).some(t => t.key === 'preferences')).toBe(false)
  })

  it('运营端下的系统管理页沿用独立的管理员鉴权', () => {
    for (const page of systemRoutes) {
      expect(page.path).toMatch(/^\/system\//)
      expect(canAccessPath(page.path, ['ADMIN'])).toBe(true)
      expect(canAccessPath(page.path, ['TRADER'])).toBe(false)
    }
  })
})
