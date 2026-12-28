<template>
  <header ref="header" class="wm-header">
    <div class="wm-top">
      <a v-if="external" class="wm-brand" :href="home"><img src="/mark.svg" alt="">富伴WealthMate</a>
      <router-link v-else class="wm-brand" :to="home"><img src="/mark.svg" alt="">富伴WealthMate</router-link>
      <nav class="wm-primary" aria-label="一级导航">
        <template v-if="external">
          <a v-for="item in menus" :key="item.path" :href="item.path">{{ item.title }}</a>
        </template>
        <template v-else>
          <router-link v-for="item in menus" :key="item.path" :to="item.children?.[0]?.path || item.path"
                     :aria-current="active === item ? 'page' : undefined"
                     :class="{ 'is-current': active === item }">{{ item.title }}</router-link>
        </template>
      </nav>
      <div class="wm-actions">
        <slot />
        <WorkbenchSwitcher />
        <WorkspaceSearch v-if="variant !== 'research'" :client="variant === 'client'" />
        <a v-else-if="canResearch" class="wm-icon" href="/research.html#search" aria-label="全局搜索" title="全局搜索">
          <svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="10" cy="10" r="7"/><path d="m15 15 6 6"/></svg>
        </a>
        <WorkspaceUserMenu :variant="variant" :research-desk="external" :shortcuts="shortcuts" />
      </div>
    </div>
    <div v-if="route.meta.accountWorkspace" class="wm-secondary">
      <nav aria-label="个人中心">
        <button v-for="item in tabs" :key="item.key" type="button"
                :class="{ 'is-current': tab === item.key }"
                :aria-current="tab === item.key ? 'page' : undefined"
                @click="switchTab(item.key)">{{ item.label }}</button>
      </nav>
    </div>
    <div v-else-if="secondary.length > 1" class="wm-secondary">
      <nav aria-label="二级导航">
        <router-link v-for="item in secondary" :key="item.path" :to="item.path"
                     :aria-current="selected === item.path ? 'page' : undefined"
                     :class="{ 'is-current': selected === item.path }">{{ item.title }}</router-link>
      </nav>
    </div>
  </header>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useAccountTabs } from '@/composables/useAccountTabs'
import { useUserStore } from '@/stores/user'
import WorkbenchSwitcher from './WorkbenchSwitcher.vue'
import WorkspaceSearch from './WorkspaceSearch.vue'
import WorkspaceUserMenu from './WorkspaceUserMenu.vue'

interface MenuEntry { title: string; path: string; children?: MenuEntry[] }
const props = defineProps<{
  variant: 'operation' | 'client' | 'research'
  menus: MenuEntry[]
  external?: boolean
  secondaryMenus?: MenuEntry[]
  page?: string
  shortcuts?: { title:string; path:string; count?:number }[]
}>()
const route = useRoute()
const { tabs, tab, switchTab } = useAccountTabs()
const user = useUserStore()
const canResearch = computed(() => user.roles.includes('RESEARCHER'))
const header = ref<HTMLElement>()
const home = computed(() => props.menus[0]?.path || '/')
// 以最长路径为准，避免将 /products/approvals 误判为 /products。
const selected = computed(() => {
  const path = props.page || route.matched[route.matched.length - 1]?.aliasOf?.path || route.path
  const pages = props.secondaryMenus ?? props.menus.flatMap(item => item.children || [item])
  return pages.filter(item => path === item.path || path.startsWith(item.path + '/'))
    .sort((a, b) => b.path.length - a.path.length)[0]?.path
})
const active = computed(() => props.menus.find(item =>
  item.path === selected.value || item.children?.some(child => child.path === selected.value)
))

const secondary = computed(() => props.secondaryMenus ?? active.value?.children ?? [])

watch([selected, tab, header], () => {
  if (!selected.value && !route.meta.accountWorkspace) return
  header.value?.querySelectorAll<HTMLElement>('nav > .is-current').forEach(link => {
    const nav = link.parentElement!
    if (nav.scrollWidth > nav.clientWidth) {
      const left = link.getBoundingClientRect().left - nav.getBoundingClientRect().left
      if (left < 0 || left + link.offsetWidth > nav.clientWidth)
        nav.scrollLeft += left - (nav.clientWidth - link.offsetWidth) / 2
    }
  })
}, { flush: "post" })
</script>
