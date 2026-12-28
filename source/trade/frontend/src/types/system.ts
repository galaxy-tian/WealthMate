import type { PageQuery } from '@/types/common'

export interface SysMenu {
  id: number
  parentId?: number | null
  menuName: string
  menuCode: string
  path?: string | null
  component?: string | null
  icon?: string | null
  sortNo?: number | null
  status?: number | null
  createdAt?: string
  updatedAt?: string
  children?: SysMenu[]
}

export interface LoginResponse {
  token: string
  userId: number
  username: string
  displayName: string
  roles: string[]
  permissions: string[]
  menus: SysMenu[]
}

export interface UserInfoResponse {
  userId: number
  username: string
  displayName: string
  roles: string[]
  permissions: string[]
  menus: SysMenu[]
}

export interface SysUser {
  id: number
  username: string
  displayName: string
  phone?: string | null
  email?: string | null
  status?: number | null
  roleIds?: number[]
  roles?: string[]
  createdAt?: string
  updatedAt?: string
}

export interface SysRole {
  id: number
  roleCode: string
  roleName: string
  status?: number | null
  remark?: string | null
  menuIds?: number[]
  permissionIds?: number[]
  createdAt?: string
  updatedAt?: string
}

export interface SysPermission {
  id: number
  permissionCode: string
  permissionName: string
  permissionType: string
  path?: string | null
  requestMethod?: string | null
  status?: number | null
  createdAt?: string
  updatedAt?: string
}

export interface SysDict {
  id: number
  dictType: string
  dictLabel: string
  dictValue: string
  sortNo?: number | null
  status?: number | null
  remark?: string | null
  createdAt?: string
  updatedAt?: string
}

export interface OperationLog {
  id: number
  userId?: number | null
  operation?: string | null
  module?: string | null
  requestUri?: string | null
  requestMethod?: string | null
  ip?: string | null
  result?: string | null
  errorMessage?: string | null
  createdAt?: string
  updatedAt?: string
}

export interface UserQuery extends PageQuery {
  keyword?: string
  username?: string
  status?: number
}

export interface RoleQuery extends PageQuery {
  keyword?: string
  roleCode?: string
  roleName?: string
  status?: number
}

export interface PermissionQuery extends PageQuery {
  keyword?: string
  permissionType?: string
  status?: number
}

export interface DictQuery extends PageQuery {
  dictType?: string
  keyword?: string
  status?: number
}

export interface OperationLogQuery extends PageQuery {
  userId?: number
  module?: string
  operation?: string
  result?: string
  startTime?: string
  endTime?: string
}

export type UserSavePayload = Pick<SysUser, 'username' | 'displayName' | 'phone' | 'email' | 'status'> & {
  password?: string
}

export type RoleSavePayload = Pick<SysRole, 'roleCode' | 'roleName' | 'remark' | 'status'>

export type MenuSavePayload = Pick<SysMenu, 'parentId' | 'menuName' | 'menuCode' | 'path' | 'component' | 'icon' | 'sortNo' | 'status'>

export type PermissionSavePayload = Pick<
  SysPermission,
  'permissionCode' | 'permissionName' | 'permissionType' | 'path' | 'requestMethod' | 'status'
>

export type DictSavePayload = Pick<SysDict, 'dictType' | 'dictLabel' | 'dictValue' | 'sortNo' | 'status' | 'remark'>
