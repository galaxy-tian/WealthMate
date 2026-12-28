import { defineStore } from 'pinia'
import { getUserInfo } from '@/api/auth'
import { useMenuStore } from '@/stores/menu'
import { cleanText } from '@/utils/format'
import type { LoginResponse, UserInfoResponse } from '@/types/system'

interface UserState {
  userId: number | null
  username: string
  displayName: string
  roles: string[]
  permissions: string[]
}

export const useUserStore = defineStore('user', {
  state: (): UserState => ({
    userId: null,
    username: '',
    displayName: '',
    roles: [],
    permissions: [],
  }),
  getters: {
    displayLabel: (state) => state.displayName || state.username || '未登录',
  },
  actions: {
    updateDisplayName(value: string) {
      this.displayName = value
      const saved = sessionStorage.getItem('session')
      if (!saved) return
      try {
        const session = JSON.parse(saved)
        if (session?.account && Number(session.account.id) === this.userId) {
          session.account.displayName = value
          sessionStorage.setItem('session', JSON.stringify(session))
        }
      } catch {
        sessionStorage.removeItem('session')
      }
    },
    setUserInfo(info: LoginResponse | UserInfoResponse) {
      this.userId = info.userId
      this.username = cleanText(info.username)
      this.updateDisplayName(info.displayName?.trim() || this.username)
      this.roles = info.roles || []
      this.permissions = info.permissions || []
    },
    clearUserInfo() {
      this.userId = null
      this.username = ''
      this.displayName = ''
      this.roles = []
      this.permissions = []
    },
    async fetchUserInfo() {
      const res = await getUserInfo()
      this.setUserInfo(res.data)
      useMenuStore().setMenus(res.data.menus || [])
      return res.data
    },
  },
})
