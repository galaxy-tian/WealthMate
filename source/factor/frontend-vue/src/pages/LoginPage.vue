<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { login } from '../api'
import LoginPanel from '../zh-ui/LoginPanel.vue'

const router = useRouter()
const registering = ref(false)
const loading = ref(false)
const message = ref('')

function switchMode(value) {
  registering.value = value
  message.value = ''
}

async function handleLogin({ username, password, userType }) {
  if (loading.value) return
  loading.value = true
  message.value = ''
  try {
    const res = await login({ username, password, userType })
    localStorage.setItem('session', JSON.stringify(res))
    ElMessage.success(`登录成功：${res.account.displayName}`)
    await router.push(`/workspace/${res.account.userType.toLowerCase()}/home`)
  } catch (e) {
    message.value = e?.response?.data?.message || e.message || '登录失败'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <LoginPanel system="因子管理子系统" identity :registering="registering" :loading="loading" :error="message"
              registration-help="请联系系统管理员申请账号，并确认所需的岗位权限。"
              @mode="switchMode" @login="handleLogin" />
</template>
