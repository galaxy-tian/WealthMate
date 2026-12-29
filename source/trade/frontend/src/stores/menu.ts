import { defineStore } from 'pinia'
import { getMenuTree } from '@/api/system'
import type { SysMenu } from '@/types/system'

export const useMenuStore = defineStore('menu', {
  state: () => ({
    menus: [] as SysMenu[],
  }),
  actions: {
    setMenus(menus: SysMenu[]) {
      this.menus = menus || []
    },
    clearMenus() {
      this.menus = []
    },
    async fetchMenus() {
      const res = await getMenuTree({ status: 1 })
      this.setMenus(res.data || [])
      return this.menus
    },
  },
})
