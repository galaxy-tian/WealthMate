import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { personalTabs } from '@/utils/accountNavigation'

export function useAccountTabs() {
  const route = useRoute()
  const router = useRouter()
  const user = useUserStore()
  const tabs = computed(() => personalTabs(route.meta.accountWorkspace, user.roles))
  const current = computed(() => tabs.value.find(item => item.key === route.query.tab) || tabs.value[0])
  const tab = computed(() => current.value.key)
  function switchTab(key: string) {
    if (key !== tab.value && tabs.value.some(item => item.key === key)) {
      void router.replace({ path: route.path, query: { ...route.query, tab: key } })
    }
  }
  return { tabs, current, tab, switchTab }
}
