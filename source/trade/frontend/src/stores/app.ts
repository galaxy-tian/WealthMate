import { defineStore } from 'pinia'

export const useAppStore = defineStore('app', {
  state: () => ({
    sidebarCollapsed: localStorage.getItem('ra_sidebar_collapsed') === '1',
    theme: localStorage.getItem('ra_theme') || 'light',
    pageLoading: false,
  }),
  actions: {
    toggleSidebar() {
      this.sidebarCollapsed = !this.sidebarCollapsed
      localStorage.setItem('ra_sidebar_collapsed', this.sidebarCollapsed ? '1' : '0')
    },
    setTheme(theme: string) {
      this.theme = theme
      localStorage.setItem('ra_theme', theme)
    },
    setPageLoading(loading: boolean) {
      this.pageLoading = loading
    },
  },
})
