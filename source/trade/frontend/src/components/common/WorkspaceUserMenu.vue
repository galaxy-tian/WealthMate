<template>
  <el-dropdown trigger="click" @command="handleCommand">
    <button type="button" class="wm-icon" aria-label="个人菜单" :aria-current="route.meta.accountWorkspace ? 'page' : undefined" :title="userStore.displayLabel">
      <svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="12" cy="7" r="4"/><path d="M4 21v-2a6 6 0 0 1 6-6h4a6 6 0 0 1 6 6v2"/></svg>
      <span v-if="links.some(link => link.count)" class="unread" aria-label="有新的待办"></span>
    </button>
    <template #dropdown>
      <el-dropdown-menu>
        <li class="account-name">{{ userStore.displayLabel }} · {{ roleLabel }}</li>
        <el-dropdown-item v-for="link in links" :key="link.path" :command="link.path">
          {{ link.title }}<span v-if="link.count" class="count">{{ link.count }}</span>
        </el-dropdown-item>
        <el-dropdown-item command="logout" :divided="links.length > 0">退出登录</el-dropdown-item>
      </el-dropdown-menu>
    </template>
  </el-dropdown>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useUserStore } from '@/stores/user'
import { userMenuLinks, visibleNavigation } from '@/utils/navigation'
import { isAdminRole, isClientRole, isOperationRole } from '@/utils/workspaceAccess'

interface Shortcut {title:string; path:string; count?:number}
const props = defineProps<{ variant: 'client' | 'operation' | 'research'; researchDesk?: boolean; shortcuts?: Shortcut[] }>()
const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const userStore = useUserStore()
const roleLabel = computed(() => {
  const roles = userStore.roles
  return isAdminRole(roles) ? '审核管理' : isOperationRole(roles) ? '运营管理' : isClientRole(roles) ? '投资服务' : '研究分析'
})
const researchLinks = [
  { title:'我的研究', path:'/research.html#research' },
  { title:'最近浏览', path:'/research.html#recent' },
  { title:'我的社区', path:'/research.html#mine' },
  { title:'机构服务', path:'/research.html#institution' },
  { title:'数据中心', path:'/dashboard' },
  { title:'指标说明', path:'/research.html#help' },
]
const links = computed<Shortcut[]>(() => [
  ...userMenuLinks(userStore.roles, props.variant === 'client'),
  ...(props.variant==='research' && userStore.roles.includes('RESEARCHER') ? researchLinks : []),
  ...visibleNavigation(props.shortcuts || [], userStore.roles),
])

async function handleCommand(command: string) {
  if (command === 'logout') {
    try {
      await authStore.logout()
    } finally {
      await router.replace('/login')
    }
  } else if (command === '/me') {
    if (route.meta.accountWorkspace) return
    const query = props.variant === 'research' && !props.researchDesk ? { from: 'data' } : {}
    await router.push({ path: '/' + props.variant + '/me', query })
  } else if (command.startsWith('/research.html#')) {
    window.location.assign(command)
  } else {
    await router.push(command)
  }
}
</script>

<style scoped>
.account-name { min-width:158px; max-width:240px; overflow-wrap:anywhere; font-weight:600; color:var(--wm-ink); padding:9px 16px; margin-bottom:4px; border-bottom:1px solid var(--wm-line) }
.count { margin-left:auto; color:var(--wm-purple); padding-left:12px }
.unread { position:absolute; width:6px; height:6px; border-radius:50%; top:5px; right:1px; background:#c73d49; box-shadow:0 0 0 1px var(--wm-nav-bg) }
</style>
