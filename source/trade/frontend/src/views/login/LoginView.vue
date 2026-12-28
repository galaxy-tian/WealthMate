<script setup lang="ts">
import { nextTick, onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { canAccessPath, defaultEntryPath } from '@/utils/workspaceAccess'
import { register } from '@/api/auth'
import { useAuthStore } from '@/stores/auth'
import type { LoginResponse } from '@/types/system'
import { mountSurface } from './marketSurface'

type Mode = 'login' | 'register'
const mode = ref<Mode>('login')
const canvas = ref<HTMLCanvasElement>()
const passwordInput = ref<HTMLInputElement>()
const usernameInput = ref<HTMLInputElement>()
let disposeSurface:ReturnType<typeof mountSurface>
const roles = [['research','研究分析'],['trader','运营管理'],['client','投资服务'],['admin','审核管理']]
const selected = ref('research'), name = ref('research'), pass = ref(''), visible = ref(false)
const fullName = ref(''), confirmPass = ref(''), notice = ref('')
const router = useRouter()
const route = useRoute()
const authStore = useAuthStore()
const loading = ref(false)
const error = ref('')

function clearSecrets() {
  pass.value = confirmPass.value = notice.value = error.value = ''
  visible.value = false
}

function choose(id:string) {
  if (loading.value || (id === selected.value && name.value === id)) return
  selected.value = name.value = id
  clearSecrets()
  passwordInput.value?.focus()
}

async function show(next:Mode) {
  if (loading.value || next === mode.value) return
  clearSecrets()
  fullName.value = ''
  mode.value = next
  selected.value = name.value = next === 'login' ? 'research' : ''
  await nextTick()
  if (window.matchMedia('(pointer: fine)').matches)
    (next==='register' ? usernameInput : passwordInput).value?.focus({preventScroll:true})
}

// 注册按钮在提交时会暂时失焦，Esc 也应能从错误提示返回登录。
function onKeydown(event:KeyboardEvent) {
  if (event.key === 'Escape' && !event.isComposing && !event.defaultPrevented && mode.value === 'register') {
    show('login')
  }
}

onMounted(() => {
  window.addEventListener('keydown', onKeydown)
  if (canvas.value) disposeSurface = mountSurface(canvas.value)
})
onUnmounted(() => {
  window.removeEventListener('keydown', onKeydown)
  disposeSurface?.()
})

async function submit() {
  if (loading.value) return
  const username=name.value.trim(), password=pass.value
  error.value = notice.value = ''
  if (!username) { error.value='请输入账户'; return }
  loading.value = true
  try {
    if (mode.value === 'register') {
      if (!/^[A-Za-z][A-Za-z0-9_]{3,31}$/.test(username)) {
        error.value='账户须以字母开头，由 4–32 位字母、数字或下划线组成'
        return
      }
      if (!fullName.value.trim()) { error.value='请输入姓名'; return }
      if (password !== confirmPass.value) { error.value='两次输入的密码不一致'; return }
      await register({username,password,realName:fullName.value.trim()})
      clearSecrets()
      mode.value = 'login'
      selected.value = 'client'
      name.value = username
      fullName.value = ''
      notice.value = '注册成功，请使用新账户和密码登录。'
      await nextTick()
      passwordInput.value?.focus()
      return
    }
    const user = await authStore.login(username,password)
    const path = resolveLoginRedirect(user)
    if (path === '/research.html') { location.replace(path); return }
    await router.replace(path)
  } catch (e) {
    error.value = e instanceof Error && !/^(Request failed|Network Error|timeout)/.test(e.message)
      ? e.message : '暂时无法连接服务，请稍后重试。'
  } finally {
    loading.value = false
  }
}

function resolveLoginRedirect(user: LoginResponse) {
  const defaultPath = defaultEntryPath(user.roles || [])
  const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
  return redirect.startsWith('/') && !redirect.startsWith('//') && redirect !== '/login' && canAccessPath(redirect,user.roles || [])
    ? redirect : defaultPath
}
</script>

<template>
  <div class="entry">
    <header>
      <img src="/mark.svg" alt="">
    </header>
    <main>
      <section class="identity">
        <h1>富伴 <span lang="en">WealthMate</span></h1>
        <p>基金投顾与组合管理系统</p>
      </section>
      <canvas ref="canvas" aria-hidden="true"></canvas>
      <form @submit.prevent="submit" :aria-busy="loading" :class="{signup:mode==='register'}" aria-labelledby="access-heading">
        <h2 id="access-heading">{{ mode==='login' ? '账户登录' : '注册账户' }}</h2>
        <nav v-if="mode==='login'" class="roles" aria-label="选择角色">
          <button v-for="[id,title] in roles" :key="id" type="button" :aria-pressed="id===selected"
                  :disabled="loading" @click="choose(id)">{{ title }}</button>
        </nav>
        <p v-else class="hint">仅开放投资服务账户注册，其他角色由管理员开通。</p>

        <label for="username">账户</label>
        <input id="username" ref="usernameInput" v-model="name" autocomplete="username" :readonly="loading" autocapitalize="none"
               :placeholder="mode==='login'?'请输入账户':'字母开头，4–32 位字母、数字或下划线'" required
               @input="selected=roles.find(([id])=>id===name.trim())?.[0] || ''; notice=''; error=''" />
        <template v-if="mode==='register'">
          <label for="fullName">姓名</label>
          <input id="fullName" v-model="fullName" autocomplete="name" placeholder="请输入姓名" maxlength="32" :readonly="loading" required />
        </template>
        <label for="password">密码</label>
        <div class="password">
          <input id="password" ref="passwordInput" v-model="pass" :type="visible?'text':'password'" :readonly="loading"
                 :placeholder="mode==='login'?'请输入密码':'8–32 位，含字母和数字，不含空格'"
                 :autocomplete="mode==='login'?'current-password':'new-password'" required />
          <button type="button" :aria-label="visible?'隐藏密码':'显示密码'" :aria-pressed="visible" @click="visible=!visible">
            <svg viewBox="0 0 24 24" aria-hidden="true">
              <path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z"/>
              <circle cx="12" cy="12" r="3"/>
              <path v-if="visible" d="m3 3 18 18"/>
            </svg>
          </button>
        </div>
        <template v-if="mode==='register'">
          <label for="confirm">确认密码</label>
          <input id="confirm" v-model="confirmPass" type="password" autocomplete="new-password" placeholder="请再次输入密码" :readonly="loading" required />
        </template>
        <p role="alert" v-if="error">{{ error }}</p>
        <p role="status" v-else-if="notice">{{ notice }}</p>
        <button type="submit" class="submit" :disabled="loading">
          {{ mode==='login' ? (loading?'登录中…':'登录') : (loading?'提交中…':'注册') }}
        </button>
        <div class="secondary">
          <details v-if="mode==='login'">
            <summary>实训账户说明<svg viewBox="0 0 20 20" aria-hidden="true"><path d="m4 7 6 6 6-6"/></svg></summary>
            <div>选择角色可填入对应的实训账号，初始密码为 <b>FundDemo@2026</b>。可在不同标签页分别登录。</div>
          </details>
          <button class="alternate" type="button" :disabled="loading" @click="show(mode==='login' ? 'register' : 'login')">
            {{ mode==='login' ? '注册账户' : '返回登录' }}
          </button>
        </div>
      </form>
    </main>
  </div>
</template>

<style scoped>
.entry {
  --copy:#51416f;
  --gutter:max(5.7vw, (100vw - 1920px)/2);
  --entry-column:clamp(368px,32.2vw,544px);
  position:relative;
  min-height:100vh;
  min-height:100dvh;
  display:flex;
  isolation:isolate;
  overflow:clip;
  background:#fff;
  color:var(--copy);
  font:400 clamp(15px,1.08vw,18px)/1.55 var(--el-font-family);
}
header { position:absolute; z-index:2; display:flex; align-items:center; left:var(--gutter); right:var(--gutter) }
header { top:clamp(26px,5.5vh,82px); width:max-content; font-size:clamp(21px,1.9vw,34px) }
header img { width:2.3em; height:2.3em }
main {
  display:grid;
  align-items:center;
  grid-template-columns:minmax(0,1fr) var(--entry-column);
  width:100%;
  padding:clamp(82px,9.5vh,140px) var(--gutter) clamp(88px,13.8vh,160px);
  box-sizing:border-box;
}
.identity { position:absolute; z-index:1; top:20%; left:var(--gutter); pointer-events:none }
.identity h1 {
  margin:0;
  color:var(--copy);
  white-space:nowrap;
  font-size:clamp(40px,4.28vw, min(90px,7.9vh));
  line-height:1.25;
  font-weight:650;
}
.identity h1 span { color:#7154ae; font-family:Arial,sans-serif; font-weight:700; letter-spacing:-.045em }
.identity p { margin:.53em 0 0; color:#7a6d96; font-size:clamp(18px,1.58vw,min(30px,3vh)); letter-spacing:.12em }
canvas {
  position:absolute; z-index:0; bottom:0; left:0; display:block;
  width:calc(100% - var(--gutter) - var(--entry-column) - 1vw); height:min(66%,60vw);
  mask-image:linear-gradient(to right,black 0%,black 70%,transparent 99%),linear-gradient(to bottom,black 75%,transparent 92%);
  mask-composite:intersect;
}
form {
  position:relative;
  grid-column:2;
  justify-self:center;
  width:clamp(332px,25.4vw,376px);
  max-width:100%;
  min-width:0;
  font-size:14px;
  line-height:20px;
  color:var(--ink);
}
h2 { font-size:24px; line-height:32px; font-weight:600; margin:0; color:var(--ink) }
button { font:inherit; color:inherit; background:none; border:none; border-radius:0; padding:0; cursor:pointer }
button:disabled { cursor:wait }
button:focus-visible, summary:focus-visible { outline:2px solid var(--fp); outline-offset:3px }
svg { width:18px; height:18px; stroke:currentColor; stroke-width:1.65; fill:none; stroke-linecap:round; stroke-linejoin:round }
.roles {
  display:flex;
  justify-content:space-between;
  margin:18px 0 24px;
  border-bottom:1px solid var(--rule);
}
.roles button { padding:10px 0 11px; color:#465268; white-space:nowrap }
.roles button:hover, .roles [aria-pressed=true] { color:var(--fp) }
.roles [aria-pressed=true] { box-shadow:0 2px var(--fp); font-weight:600 }
.hint { color:var(--muted); margin:10px 0 22px; font-size:13px }
label { display:block; margin:18px 0 7px; color:#344057; font-weight:400 }
input {
  box-sizing:border-box;
  display:block;
  width:100%;
  height:40px;
  padding:0 12px;
  color:var(--ink);
  border:1px solid #cbd3e1;
  border-radius:0;
  font:inherit;
  background:white;
}
input::placeholder { color:#8994a8 }
input:hover { border-color:#9eaac0 }
input:focus { outline:1px solid var(--fp); outline-offset:-1px; border-color:var(--fp) }
.password { position:relative }
.password input { padding-right:42px }
.password button {
  display:grid;
  place-items:center;
  position:absolute;
  right:0;
  top:0;
  height:100%;
  width:40px;
  color:var(--muted);
}
.password button:hover { color:var(--fp) }
.submit {
  display:block;
  width:100%;
  height:40px;
  margin-top:26px;
  background:var(--fp);
  color:white;
  font-size:15px;
  font-weight:500;
}
.submit:hover { background:var(--el-color-primary-dark-2) }
.submit:disabled { opacity:.75 }
.secondary { position:relative; margin-top:14px; min-height:22px; line-height:22px; font-size:13px }
.alternate { position:absolute; right:0; top:0; color:var(--fp); font-size:14px }
.alternate:hover { text-decoration:underline; text-underline-offset:3px }
details { color:var(--muted) }
summary { cursor:pointer; display:flex; width:fit-content; align-items:center; gap:4px; list-style:none }
summary::-webkit-details-marker { display:none }
summary svg { width:15px; height:15px }
details[open] summary svg { transform:rotate(180deg) }
summary:hover { color:var(--fp) }
details div { padding-top:8px }
details b { color:var(--ink); user-select:all; font-weight:600 }
/* 纵向空间充足时，展开账户说明不挪动正在填写的表单。 */
@media (min-height:700px) {
  details div { position:absolute; inset:100% 0 auto }
}
p[role] { font-size:13px; color:#bb2b39; margin:10px 0 0 }
p[role=status] { color:#257061 }
.signup label { margin:14px 0 6px }
@media (min-width:861px) and (max-height:730px) {
  main { padding-block:62px 76px }
  header { top:20px }
  .identity { top:21% }
  .signup label { margin:10px 0 5px }
  .signup .hint { margin:13px 0 }
  .signup .submit { margin-top:18px }
}
@media (max-width:1050px) {
  .entry { --gutter:4.5vw }
  .identity h1 { font-size:4.5vw }
  .identity p { font-size:17px }
}
@media (max-width:860px) {
  .entry { --gutter:clamp(20px,6.5vw,55px); font-size:15px; flex-direction:column }
  header { display:none }
  main {
    flex:1; display:flex; flex-direction:column; justify-content:center; align-items:center; gap:clamp(38px,7.4vh,76px);
    padding:clamp(36px,6.5vh,70px) var(--gutter) 32px;
  }
  .identity { position:relative; inset:auto; text-align:center }
  .identity h1 { display:flex; align-items:center; gap:.21em; font-size:clamp(27px,7.5vw,38px) }
  .identity h1::before { content:""; width:1.15em; height:1.15em; background:url('/mark.svg') center/contain no-repeat }
  .identity p { margin:.28em 0 0; font-size:14px; letter-spacing:.16em }
  canvas { height:clamp(160px,25vh,290px); top:0; width:100%; opacity:.4; mask-image:linear-gradient(transparent 0%,#000 64%,transparent 100%) }
  form { width:100%; max-width:376px }
  h2 { font-size:22px }
  .roles { margin:14px 0 22px }
  input, .submit { height:42px }
  .alternate, summary { padding:4px 0 }
  .secondary { min-height:30px; margin-top:10px }
}
@media (max-width:365px) {
  .roles button, .signup input { font-size:13px }
  .entry { --gutter:16px }
}
</style>
