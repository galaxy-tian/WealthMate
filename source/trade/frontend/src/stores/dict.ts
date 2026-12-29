import { defineStore } from 'pinia'
import { getDictByType } from '@/api/system'
import type { SysDict } from '@/types/system'

export const useDictStore = defineStore('dict', {
  state: () => ({
    cache: {} as Record<string, SysDict[]>,
  }),
  actions: {
    async loadDict(dictType: string) {
      if (this.cache[dictType]) {
        return this.cache[dictType]
      }
      const res = await getDictByType(dictType)
      this.cache[dictType] = res.data || []
      return this.cache[dictType]
    },
    clear() {
      this.cache = {}
    },
  },
})
