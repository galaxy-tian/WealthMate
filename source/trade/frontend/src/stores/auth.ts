import type { LoginResponse } from '@/types/system'
import { defineStore } from 'pinia'
import { login as loginApi, logout as logoutApi } from '@/api/auth'
import { useMenuStore } from '@/stores/menu'
import { useUserStore } from '@/stores/user'

const TOKEN_KEY = 'ra_token'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: sessionStorage.getItem(TOKEN_KEY) || '',
  }),
  getters: {
    isLoggedIn: (state) => Boolean(state.token),
  },
  actions: {
    setToken(token: string) {
      this.token = token
      sessionStorage.setItem(TOKEN_KEY, token)
    },
    clearToken() {
      this.token = ''
      sessionStorage.removeItem(TOKEN_KEY)
      sessionStorage.removeItem('session')
      useUserStore().clearUserInfo()
      useMenuStore().clearMenus()
    },
    async login(username: string, password: string) {
      const res = await loginApi({ username, password })
      const payload = res.data
      this.setToken(payload.token)
      sessionStorage.removeItem('session')
      const fx = (payload as LoginResponse & {factorSession?:unknown}).factorSession
      if(fx) sessionStorage.setItem('session',JSON.stringify(fx))
      useUserStore().setUserInfo(payload)
      useMenuStore().setMenus(payload.menus || [])
      return payload
    },
    async logout() {
      try {
        if (this.token) {
          await logoutApi()
        }
      } finally {
        this.clearToken()
      }
    },
  },
})
