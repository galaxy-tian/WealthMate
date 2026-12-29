import { onMounted, onUnmounted } from 'vue'

/** Switching tabs can fire visibilitychange and focus together. Refresh only once. */
export function useClientRefresh(refresh: () => void) {
  let pending: number | undefined
  function schedule() {
    window.clearTimeout(pending)
    if (document.hidden) return
    pending = window.setTimeout(() => {
      if (!document.hidden) refresh()
    }, 100)
  }
  onMounted(() => {
    window.addEventListener('focus', schedule)
    document.addEventListener('visibilitychange', schedule)
  })
  onUnmounted(() => {
    window.clearTimeout(pending)
    window.removeEventListener('focus', schedule)
    document.removeEventListener('visibilitychange', schedule)
  })
}
