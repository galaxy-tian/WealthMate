<template>
  <div v-if="session" class="workspace-shell">
    <header class="wm-header">
      <div class="wm-top">
        <a class="wm-brand" href="/research.html"><img :src="'/mark.svg'" alt="">富伴WealthMate</a>
        <nav class="wm-primary" aria-label="一级导航">
          <a href="/research.html">首页</a>
          <a href="/research.html#funds">基金研究</a>
          <RouterLink :to="navItems[0].path" class="is-current" aria-current="page">因子管理</RouterLink>
          <a href="/research.html#progress">研究成果跟踪</a>
          <a href="/research.html#community">研究社区</a>
        </nav>
        <div class="wm-actions">
          <a class="wm-icon" href="/research.html#search" aria-label="全局搜索" title="全局搜索">
            <svg viewBox="0 0 24 24" aria-hidden="true">
              <circle cx="10.5" cy="10.5" r="7.5"/><path d="m16 16 6 6"/>
            </svg>
          </a>
          <el-dropdown trigger="click" placement="bottom-end">
            <button type="button" class="wm-icon" aria-label="个人菜单" title="个人菜单">
              <svg viewBox="0 0 24 24" aria-hidden="true">
                <circle cx="12" cy="7" r="4"/><path d="M4 21v-2a6 6 0 0 1 6-6h4a6 6 0 0 1 6 6v2"/>
              </svg>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item disabled>{{ session.account.displayName }} · 研究分析</el-dropdown-item>
                <el-dropdown-item divided @click="visit('/research/me?from=factor')">个人中心</el-dropdown-item>
                <el-dropdown-item @click="visit('/research.html#research')">我的研究</el-dropdown-item>
                <el-dropdown-item @click="visit('/research.html#recent')">最近浏览</el-dropdown-item>
                <el-dropdown-item @click="visit('/research.html#mine')">我的社区</el-dropdown-item>
                <el-dropdown-item divided @click="visit('/research.html#institution')">机构服务</el-dropdown-item>
                <el-dropdown-item @click="openDashboard">数据中心</el-dropdown-item>
                <el-dropdown-item @click="visit('/research.html#help')">指标说明</el-dropdown-item>
                <el-dropdown-item @click="chatVisible = true">智能助手</el-dropdown-item>
                <el-dropdown-item divided @click="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </div>
    </header>

    <div class="wm-body">
      <aside v-if="navItems.length" class="wm-side" :hidden="sideHidden" aria-label="因子管理二级导航">
        <nav v-if="!sideHidden" class="wm-side-nav">
          <RouterLink v-for="item in navItems" :key="item.key" :to="item.path"
                     :aria-current="route.path.replace(/\/$/, '') === item.path ? 'page' : undefined"
                     :class="{ 'is-current': route.path.replace(/\/$/, '') === item.path }">{{ item.label }}
          </RouterLink>
        </nav>
        <button type="button" class="wm-side-toggle" :aria-label="sideHidden ? '显示菜单' : '隐藏菜单'"
                :title="sideHidden ? '显示菜单' : '隐藏菜单'" @click="sideHidden = !sideHidden">
          <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 7h16M4 12h16M4 17h16"/></svg><template v-if="!sideHidden"><span>隐藏菜单</span></template>
        </button>
      </aside>
      <main class="wm-main" :class="{ 'workspace-main': !navItems.length }">
        <router-view />
      </main>
    </div>
    <ChatSidebar :visible="chatVisible" @close="chatVisible = false" />
  </div>
</template>

<script setup>
import { ref, watchPostEffect, reactive, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import ChatSidebar from '../components/ChatSidebar.vue'

const router = useRouter()
const route = useRoute()
const localSession = JSON.parse(sessionStorage.getItem('session') || 'null')
const session = localSession && reactive(localSession)
// A profile change or a password reset in another tab takes effect on return.
async function refreshAccount() {
  const token = sessionStorage.getItem('ra_token')
  if (!token || !session) return
  try {
    const response = await fetch('/api/me', { headers: { Authorization: 'Bearer '+token } })
    const result = await response.json()
    if (token !== sessionStorage.getItem('ra_token')) return
    if (response.status===401 || result.code===401) {
      sessionStorage.removeItem('session')
      sessionStorage.removeItem('ra_token')
      location.replace('/login')
      return
    }
    if (result.success && String(result.data.userId) === String(session.account.id)) {
      session.account.displayName = result.data.displayName
      sessionStorage.setItem('session',JSON.stringify(session))
    }
  } catch { /* Keep the last known name until the next server response. */ }
}
onMounted(() => {
  refreshAccount()
  window.addEventListener('focus', refreshAccount)
})
onUnmounted(() => window.removeEventListener('focus', refreshAccount))
const chatVisible = ref(false)
const sideHidden = ref(false)
const rolePath = session?.account.userType.toLowerCase()
const canManage = ['RESEARCHER', 'SYSTEM_ADMIN'].includes(session?.account.userType)

const navItems = [
  { key: 'factor-overview', label: '因子查询' },
  { key: 'base-factor', label: '基础因子管理', management: true },
  { key: 'derived-factor', label: '衍生因子管理', management: true },
  { key: 'style-factor', label: '风格因子管理', management: true },
  { key: 'multi-factor', label: '多因子分析' },
  { key: 'research-handoff', label: '研究组合分析', management: true }
].filter(item => canManage || !item.management)
  .map(item => ({ ...item, path: `/workspace/${rolePath}/${item.key}` }))

if (!session) router.replace('/login')

watchPostEffect(() => {
  const active = navItems.find(item => route.path.replace(/\/$/, '') === item.path)
  document.title = `${active?.label || '因子管理'} · 富伴WealthMate`
})

function visit(path) { location.assign(path) }
function openDashboard() {
  location.assign('/dashboard')
}

async function logout() {
  const token = sessionStorage.getItem('ra_token')
  await fetch('/api/auth/logout', { method: 'POST', headers: { Authorization: 'Bearer ' + token } }).catch(() => {})
  sessionStorage.removeItem('ra_token')
  sessionStorage.removeItem('session')
  location.replace('/login')
}
</script>
