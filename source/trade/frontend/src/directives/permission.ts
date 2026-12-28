import type { Directive, DirectiveBinding } from 'vue'
import { usePermission } from '@/composables/usePermission'

type PermissionBinding = string | string[]

function toPermissionList(value: PermissionBinding) {
  return Array.isArray(value) ? value : [value]
}

function hasDirectivePermission(binding: DirectiveBinding<PermissionBinding>) {
  const { hasAllPermissions, hasAnyPermission, hasPermission } = usePermission()
  const value = binding.value
  if (typeof value === 'string') return hasPermission(value)
  if (!Array.isArray(value)) return false
  if (binding.arg === 'all') return hasAllPermissions(toPermissionList(value))
  return hasAnyPermission(toPermissionList(value))
}

function applyPermission(el: HTMLElement, binding: DirectiveBinding<PermissionBinding>) {
  if (hasDirectivePermission(binding)) return
  el.parentNode?.removeChild(el)
}

export const permissionDirective: Directive<HTMLElement, PermissionBinding> = {
  mounted: applyPermission,
  updated: applyPermission,
}
