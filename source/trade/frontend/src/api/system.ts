import http from '@/api/http'
import type { ApiResponse, PageResult } from '@/types/common'
import type {
  DictQuery,
  DictSavePayload,
  MenuSavePayload,
  OperationLog,
  OperationLogQuery,
  PermissionQuery,
  PermissionSavePayload,
  RoleQuery,
  RoleSavePayload,
  SysDict,
  SysMenu,
  SysPermission,
  SysRole,
  SysUser,
  UserQuery,
  UserSavePayload,
} from '@/types/system'

export function getUsers(params: UserQuery) {
  return http.get<unknown, ApiResponse<PageResult<SysUser>>>('/api/system/users', { params })
}

export function getUser(id: number) {
  return http.get<unknown, ApiResponse<SysUser>>(`/api/system/users/${id}`)
}

export function createUser(payload: UserSavePayload) {
  return http.post<unknown, ApiResponse<number>>('/api/system/users', payload)
}

export function updateUser(id: number, payload: UserSavePayload) {
  return http.put<unknown, ApiResponse<null>>(`/api/system/users/${id}`, payload)
}

export function updateUserStatus(id: number, status: number) {
  return http.post<unknown, ApiResponse<null>>(`/api/system/users/${id}/status`, { status })
}

export function assignUserRoles(id: number, roleIds: number[]) {
  return http.post<unknown, ApiResponse<null>>(`/api/system/users/${id}/roles`, { roleIds })
}

export function getRoles(params: RoleQuery) {
  return http.get<unknown, ApiResponse<PageResult<SysRole>>>('/api/system/roles', { params })
}

export function getRole(id: number) {
  return http.get<unknown, ApiResponse<SysRole>>(`/api/system/roles/${id}`)
}

export function createRole(payload: RoleSavePayload) {
  return http.post<unknown, ApiResponse<number>>('/api/system/roles', payload)
}

export function updateRole(id: number, payload: RoleSavePayload) {
  return http.put<unknown, ApiResponse<null>>(`/api/system/roles/${id}`, payload)
}

export function updateRoleStatus(id: number, status: number) {
  return http.post<unknown, ApiResponse<null>>(`/api/system/roles/${id}/status`, { status })
}

export function assignRoleMenus(id: number, menuIds: number[]) {
  return http.post<unknown, ApiResponse<null>>(`/api/system/roles/${id}/menus`, { menuIds })
}

export function assignRolePermissions(id: number, permissionIds: number[]) {
  return http.post<unknown, ApiResponse<null>>(`/api/system/roles/${id}/permissions`, { permissionIds })
}

export function getMenus(params?: { status?: number }) {
  return http.get<unknown, ApiResponse<SysMenu[]>>('/api/system/menus', { params })
}

export function getMenuTree(params?: { status?: number }) {
  return http.get<unknown, ApiResponse<SysMenu[]>>('/api/system/menus/tree', { params })
}

export function createMenu(payload: MenuSavePayload) {
  return http.post<unknown, ApiResponse<number>>('/api/system/menus', payload)
}

export function updateMenu(id: number, payload: MenuSavePayload) {
  return http.put<unknown, ApiResponse<null>>(`/api/system/menus/${id}`, payload)
}

export function updateMenuStatus(id: number, status: number) {
  return http.post<unknown, ApiResponse<null>>(`/api/system/menus/${id}/status`, { status })
}

export function getPermissions(params: PermissionQuery) {
  return http.get<unknown, ApiResponse<PageResult<SysPermission>>>('/api/system/permissions', { params })
}

export function createPermission(payload: PermissionSavePayload) {
  return http.post<unknown, ApiResponse<number>>('/api/system/permissions', payload)
}

export function updatePermission(id: number, payload: PermissionSavePayload) {
  return http.put<unknown, ApiResponse<null>>(`/api/system/permissions/${id}`, payload)
}

export function updatePermissionStatus(id: number, status: number) {
  return http.post<unknown, ApiResponse<null>>(`/api/system/permissions/${id}/status`, { status })
}

export function getDicts(params: DictQuery) {
  return http.get<unknown, ApiResponse<PageResult<SysDict>>>('/api/system/dicts', { params })
}

export function getDictByType(dictType: string) {
  return http.get<unknown, ApiResponse<SysDict[]>>(`/api/system/dicts/type/${dictType}`)
}

export function createDict(payload: DictSavePayload) {
  return http.post<unknown, ApiResponse<number>>('/api/system/dicts', payload)
}

export function updateDict(id: number, payload: DictSavePayload) {
  return http.put<unknown, ApiResponse<null>>(`/api/system/dicts/${id}`, payload)
}

export function updateDictStatus(id: number, status: number) {
  return http.post<unknown, ApiResponse<null>>(`/api/system/dicts/${id}/status`, { status })
}

export function getOperationLogs(params: OperationLogQuery) {
  return http.get<unknown, ApiResponse<PageResult<OperationLog>>>('/api/system/operation-logs', { params })
}
