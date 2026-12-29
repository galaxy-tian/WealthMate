import type { RouteRecordRaw } from 'vue-router'

export const systemRoutes: RouteRecordRaw[] = [
  {
    path: '/system/users',
    name: 'system-users',
    component: () => import('@/views/system/UserListView.vue'),
    meta: {
      title: '用户管理',
      menuTitle: '用户管理',
      icon: 'UserFilled',
    },
  },
  {
    path: '/system/roles',
    name: 'system-roles',
    component: () => import('@/views/system/RoleListView.vue'),
    meta: {
      title: '角色管理',
      menuTitle: '角色管理',
      icon: 'User',
    },
  },
  {
    path: '/system/menus',
    name: 'system-menus',
    component: () => import('@/views/system/MenuListView.vue'),
    meta: {
      title: '菜单管理',
      menuTitle: '菜单管理',
      icon: 'Menu',
    },
  },
  {
    path: '/system/permissions',
    name: 'system-permissions',
    component: () => import('@/views/system/PermissionListView.vue'),
    meta: {
      title: '权限管理',
      menuTitle: '权限管理',
      icon: 'Lock',
    },
  },
  {
    path: '/system/dicts',
    name: 'system-dicts',
    component: () => import('@/views/system/DictListView.vue'),
    meta: {
      title: '字典管理',
      menuTitle: '字典管理',
      icon: 'Notebook',
    },
  },
  {
    path: '/system/operation-logs',
    name: 'system-operation-logs',
    component: () => import('@/views/system/OperationLogView.vue'),
    meta: {
      title: '操作日志',
      menuTitle: '操作日志',
      icon: 'Document',
    },
  },
]
