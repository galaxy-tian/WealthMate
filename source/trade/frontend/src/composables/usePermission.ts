import { computed } from 'vue'
import { useUserStore } from '@/stores/user'

const ADMIN_USERNAMES = ['admin', 'administrator', 'superadmin', 'root']
const ADMIN_ROLES = ['admin', 'administrator', 'super_admin', 'superadmin', 'role_admin', 'role_super_admin']

function normalizeCode(value: unknown) {
  return String(value || '').trim().toLowerCase()
}

function normalizeRole(value: unknown) {
  return normalizeCode(value).replace(/^role_/, '')
}

export function usePermission() {
  const userStore = useUserStore()

  const normalizedPermissions = computed(() => new Set((userStore.permissions || []).map(normalizeCode).filter(Boolean)))
  const normalizedRoles = computed(() => new Set((userStore.roles || []).map(normalizeRole).filter(Boolean)))

  function isAdmin() {
    const username = normalizeCode(userStore.username)
    if (ADMIN_USERNAMES.includes(username)) return true
    return ADMIN_ROLES.some((role) => normalizedRoles.value.has(normalizeRole(role)))
  }

  function hasPermission(code: string) {
    const normalized = normalizeCode(code)
    if (!normalized) return false
    if (isAdmin()) return true
    return normalizedPermissions.value.has(normalized)
  }

  function hasAnyPermission(codes: string[]) {
    const list = Array.isArray(codes) ? codes : []
    if (!list.length) return false
    return list.some(hasPermission)
  }

  function hasAllPermissions(codes: string[]) {
    const list = Array.isArray(codes) ? codes : []
    if (!list.length) return false
    return list.every(hasPermission)
  }

  function can(code: string) {
    return hasPermission(code)
  }

  return {
    can,
    hasAllPermissions,
    hasAnyPermission,
    hasPermission,
    isAdmin,
  }
}
