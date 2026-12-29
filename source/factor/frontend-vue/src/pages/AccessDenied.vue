<template>
  <main style="display:grid;place-items:center;min-height:100vh;background:#f6f8fb">
    <el-result icon="warning" title="403" sub-title="当前账号无权访问该页面。">
      <template #extra><el-button type="primary" @click="$router.replace(landing)">返回我的工作台</el-button></template>
    </el-result>
  </main>
</template>
<script setup>
const user = JSON.parse(sessionStorage.getItem('session') || 'null')?.account
const landing = user ? `/workspace/${user.userType.toLowerCase()}/factor-overview` : '/login'
</script>

