<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { Hide, Lock, Monitor, User, UserFilled, View } from '@element-plus/icons-vue'
import advisor from './advisor.png'
import team from './team.png'
import allocate from './allocate.png'
import trust from './trust.png'
import './login.css'

const props = defineProps<{
  system: string
  registering: boolean
  loading: boolean
  error?: string
  identity?: boolean
  selfRegister?: boolean
  registrationHelp?: string
}>()
const emit = defineEmits<{
  (event: 'mode', registering: boolean): void
  (event: 'login', payload: { username: string; password: string; userType: string; agree: boolean }): void
  (event: 'register', payload: { username: string; password: string; confirmPassword: string; riskPreference: string; agree: boolean }): void
}>()
const features = [
  [advisor, '智能投顾', 'AI 算法深度分析', '定制投资方案'],
  [team, '专业团队', '投研团队协作', '严格风控体系'],
  [allocate, '科学配置', '资产多元化配置', '分散投资风险'],
  [trust, '透明安全', '信息透明可追溯', '资金安全管理'],
]
const notices = {
  '用户服务协议': '请使用本人获授权的账号，妥善保管登录信息，按岗位权限使用数据和服务。不得共享账号、代替他人审批或将客户资料用于无关用途。投资决策由投资者独立作出。',
  '隐私政策': '登录时使用账号、密码及必要的身份信息进行认证。浏览器在本机保存登录状态，便于访问授权页面。在共用设备上使用后请退出登录。如需更正账户信息，请联系管理人员。',
  '风险提示书': '基金投资存在市场风险、流动性风险及本金损失的可能。历史业绩和回测结果不代表未来表现。请在了解产品风险、费用和自身风险承受能力后审慎决策。',
  '其他登录方式': '暂未开通手机号、验证码及微信登录。请使用用户名和密码登录。',
}
type Notice = keyof typeof notices
const terms: Notice[] = ['用户服务协议', '隐私政策', '风险提示书']
const notice = ref<Notice>('用户服务协议')
const showNotice = ref(false)
function openNotice(key: Notice) {
  notice.value = key
  showNotice.value = true
}
const initial = () => ({ username: '', password: '', userType: 'RESEARCHER', confirmPassword: '', riskPreference: '平衡型', agree: false })
const form = reactive(initial())
const visible = ref(false)
const validation = ref('')
const edited = ref(false)
function clearError() {
  validation.value = ''
  edited.value = true
}
const hasForm = computed(() => !props.registering || props.selfRegister)
const usernameInput = ref<HTMLInputElement>()
const passwordInput = ref<HTMLInputElement>()
const confirmInput = ref<HTMLInputElement>()
const agreeInput = ref<HTMLInputElement>()
watch(() => props.registering, () => {
  Object.assign(form, initial())
  visible.value = false
  validation.value = ''
})
function fail(msg: string, field?: HTMLInputElement) {
  validation.value = msg
  field?.focus()
}
function submit() {
  if (props.loading || !hasForm.value) return
  const { password, userType, confirmPassword, riskPreference, agree } = form
  const username = form.username.trim()
  if (!username) return fail('请输入用户名', usernameInput.value)
  if (!password) return fail('请输入密码', passwordInput.value)
  if (props.registering) {
    if (password.length < 8 || password.length > 32) return fail('密码长度必须为 8–32 位', passwordInput.value)
    if (!/[A-Za-z]/.test(password) || !/\d/.test(password)) return fail('密码必须同时包含字母和数字', passwordInput.value)
    if (password.toLowerCase().includes(username.toLowerCase())) return fail('密码不能包含用户名', passwordInput.value)
    if (password !== confirmPassword) return fail('两次输入的密码不一致', confirmInput.value)
  }
  if (!agree) return fail('请先阅读并勾选协议和风险提示书', agreeInput.value)
  validation.value = ''
  edited.value = false
  if (props.registering) emit('register', { username, password, confirmPassword, riskPreference, agree })
  else emit('login', { username, password, userType, agree })
}
</script>

<template>
  <main class="zh-access">
    <div class="zh-frame">
      <section class="zh-intro" aria-label="富伴WealthMate">
        <header class="zh-head">
          <div class="zh-identity">
            <img src="./mark.png" width="48" height="48" alt="" />
            <div><strong>富伴WealthMate</strong><span>基金投顾平台</span></div>
          </div>
        </header>
        <div class="zh-pitch">
          <h1>智能投资<span>科学配置</span><br />让理财更简单</h1>
          <p>AI 驱动的智能投顾平台，专业策略为您创造长期价值</p>
          <div class="zh-benefits">
            <div v-for="[icon, title, first, second] in features" :key="title">
              <img :src="icon" alt="" /><strong>{{ title }}</strong><small>{{ first }}<br />{{ second }}</small>
            </div>
          </div>
        </div>
        <div class="zh-skyline" aria-hidden="true"></div>
        <div class="zh-risk">
          <img src="./risk.png" alt="" />
          <div><strong>风险提示</strong><p>投资有风险，入市需谨慎。本平台提供的服务仅供参考，不构成任何投资建议。<br />过往业绩不代表未来表现，请根据自身风险承受能力理性投资。</p></div>
        </div>
      </section>
      <section class="zh-card login-card" :class="{ 'zh-dense': identity || registering }" :aria-label="system">
        <span class="zh-system"><Monitor />{{ system }}</span>
        <div class="zh-tabs" aria-label="账户操作">
          <button v-for="(label, i) in ['登录','注册']" :key="label" type="button" :aria-pressed="registering === !!i"
                  :disabled="loading" @click="registering !== !!i && emit('mode', !!i)">{{ label }}</button>
        </div>
        <template v-if="hasForm">
          <div v-if="!registering" class="zh-methods">
            <button v-for="label in ['手机号登录', '验证码登录']" :key="label" type="button" title="暂未开通，请使用密码登录" @click="openNotice('其他登录方式')">{{ label }}</button>
            <button type="button" aria-pressed="true" @click="usernameInput?.focus()">密码登录</button>
          </div>
          <form class="zh-form el-form" :aria-busy="loading" @submit.prevent="submit" @input="clearError">
            <label v-if="identity && !registering" class="zh-field">
              <UserFilled /><span>身份</span>
              <select v-model="form.userType" aria-label="身份">
                <option value="RESEARCHER">基金研究员</option><option value="TRADER">交易运营</option>
                <option value="CUSTOMER">客户</option><option value="SYSTEM_ADMIN">系统超级管理员</option>
              </select>
            </label>
            <label class="zh-field"><User /><input ref="usernameInput" v-model="form.username" aria-label="用户名" autocomplete="username" placeholder="请输入用户名" required /></label>
            <div class="zh-field">
              <Lock /><input ref="passwordInput" v-model="form.password" :type="visible ? 'text' : 'password'" aria-label="密码" required
                             :autocomplete="registering ? 'new-password' : 'current-password'" :placeholder="registering ? '设置密码（8–32 位字母和数字组合）' : '请输入密码'" />
              <button type="button" :aria-label="visible ? '隐藏密码' : '显示密码'" @click="visible = !visible"><Hide v-if="visible" /><View v-else /></button>
            </div>
            <template v-if="registering">
              <label class="zh-field"><Lock /><input ref="confirmInput" v-model="form.confirmPassword" type="password" autocomplete="new-password" aria-label="确认密码" placeholder="请再次输入密码" required /></label>
              <label class="zh-field"><span>风险偏好</span><select v-model="form.riskPreference" aria-label="风险偏好"><option>稳健型</option><option>平衡型</option><option>进取型</option></select></label>
            </template>
            <div class="zh-agree">
              <label><input ref="agreeInput" v-model="form.agree" type="checkbox" />我已阅读并同意</label>
              <button v-for="term in terms" :key="term" type="button" @click="openNotice(term)">《{{ term }}》</button>
            </div>
            <div v-if="validation || (!edited && error)" role="alert" class="zh-error">{{ validation || error }}</div>
            <button type="submit" class="zh-submit login-button" :disabled="loading">{{ registering ? (loading ? '注册中…' : '注册并进入系统') : (loading ? '登录中…' : '登录') }}</button>
          </form>
          <div v-if="!registering" class="zh-alternate">
            <div>其他登录方式</div>
            <button type="button" title="暂未开通，请使用密码登录" @click="openNotice('其他登录方式')"><span><img src="./wechat.png" alt="" /></span>微信登录</button>
          </div>
        </template>
        <div v-else class="zh-apply">
          <UserFilled /><h2>注册申请</h2><p>{{ registrationHelp }}</p>
          <button type="button" class="zh-submit" @click="emit('mode', false)">返回登录</button>
        </div>
      </section>
    </div>
    <el-dialog v-model="showNotice" :title="notice" class="zh-notice" width="min(460px, 90vw)" align-center append-to-body>
      <p>{{ notices[notice] }}</p>
      <template #footer><el-button type="primary" @click="showNotice = false">我知道了</el-button></template>
    </el-dialog>
  </main>
</template>
