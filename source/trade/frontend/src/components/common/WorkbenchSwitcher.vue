<template>
  <el-dropdown v-if="links.length > 1" trigger="click" @command="goToWorkspace">
    <button class="wm-link" type="button">
      
      <span>工作台切换</span>

      <el-icon><ArrowDown /></el-icon>
    </button>
    <template #dropdown>
      <el-dropdown-menu>
        <el-dropdown-item v-for="link in links" :key="link.path" :command="link.path"
                          :class="{ 'is-current-workbench': currentWorkspace?.path === link.path }">
          {{ link.title }}
          <span v-if="currentWorkspace?.path === link.path" class="current-mark">当前</span>
        </el-dropdown-item>
      </el-dropdown-menu>
    </template>
  </el-dropdown>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { ElMessage } from 'element-plus'
import { useRoute, useRouter } from 'vue-router'
import { ArrowDown } from '@element-plus/icons-vue'
import { PAGE_DENIED } from '@/constants/permissions'
import { useUserStore } from '@/stores/user'
import { canAccessPath } from '@/utils/workspaceAccess'
import { workspaceLinks } from '@/utils/navigation'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const links = computed(() => workspaceLinks(userStore.roles))
const currentWorkspace = computed(() => {
  const home = route.matched[0]?.path === '/operation' ? '/operation/workbench'
    : /^\/(client|portfolios)(\/|$)/.test(route.path) ? '/client/home' : '/dashboard'
  return links.value.find(link => link.path === home)
})

async function goToWorkspace(path: string) {
  if (route.path === path) return
  if (!canAccessPath(path, userStore.roles)) {
    ElMessage.warning({ message: PAGE_DENIED, grouping: true })
    return
  }
  await router.push(path)
}
</script>

<style scoped>
.current-mark {
  margin-left: 8px;
  color: #5931b5;
  font-size: 12px;
}

:global(.is-current-workbench) {
  color: #5931b5 !important;
  font-weight: 800;
}
</style>
