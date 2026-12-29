<template>
  <InvestorProfile v-if="tab === 'investor'" />
  <section v-else v-loading="loading" class="me-main">
    <div v-if="failed" class="me-failure">
      个人资料加载失败。<button type="button" @click="load">重新加载</button>
    </div>
    <div v-else-if="profile && draft" class="me-grid">
      <form class="me-form" @submit.prevent="submit">
        <h1>{{ current.label }}</h1>
        <fieldset :disabled="busy">
          <template v-if="tab === 'profile'">
            <label>显示名称
              <input v-model="draft.displayName" autocomplete="nickname" maxlength="32" required />
              <small v-if="client">修改显示名称不会变更投资档案中的客户姓名。</small>
            </label>
            <label>个人简介
              <textarea v-model="draft.bio" maxlength="100" rows="4" placeholder="填写个人简介（选填）"></textarea>
              <small class="count">{{ draft.bio.length }} / 100</small>
            </label>
          </template>
          <template v-else-if="tab === 'preferences'">
            <div class="pair">
              <label>风险偏好
                <select v-model="draft.risk"><option v-for="item in ['稳健型','平衡型','进取型']" :key="item">{{ item }}</option></select>
              </label>
              <label>投资目标
                <select v-model="draft.target"><option v-for="item in ['稳健收益','长期成长','主题投资','资产配置']" :key="item">{{ item }}</option></select>
              </label>
            </div>
            <div class="pair">
              <label>可接受最大回撤（%）
                <input v-model="draft.maxDD" type="number" min="0" max="100" step="0.1" placeholder="不限" />
              </label>
              <label>偏好类型
                <select v-model="draft.interest">
                  <option value="">全部类型</option>
                  <option v-for="item in ['股票型','混合型','债券型','指数型','FOF','QDII']" :key="item">{{ item }}</option>
                </select>
              </label>
            </div>
            <label>关注标签
              <input v-model="draft.focus" maxlength="80" placeholder="例如 低回撤、债券基金" />
              <small>风险偏好影响基金评分。最大回撤和基金类型用于筛选推荐样本。</small>
            </label>
          </template>
          <template v-else-if="tab === 'display'">
            <label>首页指数行情
              <select v-model="draft.tickers"><option>显示</option><option>隐藏</option></select>
            </label>
            <label>首页社区默认内容
              <select v-model="draft.scope"><option>自选相关</option><option>最新讨论</option></select>
            </label>
            <label>首页组合默认区间
              <select v-model="draft.range">
                <option v-for="value in ['63','126','252']" :key="value" :value="value">{{ value }} 日</option>
              </select>
            </label>
            <label>表格行距
              <select v-model="draft.density"><option>标准</option><option>紧凑</option></select>
            </label>
          </template>
          <template v-else-if="tab === 'password'">
            <input type="text" name="username" :value="profile.username" autocomplete="username" hidden />
            <label>原密码
              <input v-model="password.old" type="password" autocomplete="current-password" required />
            </label>
            <label>新密码
              <input v-model="password.next" type="password" autocomplete="new-password" required />
              <small>8 至 32 位，包含字母和数字，不含空格。</small>
            </label>
            <label>确认新密码
              <input v-model="password.confirm" type="password" autocomplete="new-password" required />
              <small>修改成功后，所有已登录的设备都需要重新登录。</small>
            </label>
          </template>
          <p v-if="error" role="alert">{{ error }}</p>
          <div class="me-buttons">
            <button type="submit" class="save">{{ busy ? '提交中…' : tab === 'password' ? '确认修改' : '保存设置' }}</button>
            <button v-if="tab === 'display'" type="button" @click="restoreDisplay">恢复默认</button>
            <button v-else type="button" @click="resetForm">重置</button>
          </div>
        </fieldset>
      </form>
      <aside aria-label="当前账户">
        <h2>账户信息</h2>
        <dl>
          <dt>登录账户</dt><dd>{{ profile.username }}</dd>
          <dt>当前角色</dt><dd>{{ roleLabel }}</dd>
          <dt>显示名称</dt><dd>{{ profile.displayName }}</dd>
        </dl>
        <button v-if="client" type="button" @click="switchTab('investor')">查看投资档案</button>
      </aside>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, defineAsyncComponent, onMounted, reactive, ref, watch } from 'vue'
import { onBeforeRouteUpdate, useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { changePassword, loadProfile, updateProfile, type PersonalProfile } from '@/api/personal'
import { useAccountTabs } from '@/composables/useAccountTabs'
import { useAuthStore } from '@/stores/auth'
import { useUserStore } from '@/stores/user'

const InvestorProfile = defineAsyncComponent(() => import('@/views/client/ProfileView.vue'))
const user = useUserStore()
const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const profile = ref<PersonalProfile>()
const draft = ref<PersonalProfile>()
const loading = ref(false)
const failed = ref(false)
const busy = ref(false)
const error = ref('')
const password = reactive({old: '', next: '', confirm: ''})
const client = computed(() => route.meta.accountWorkspace === 'client')
const roleLabels: Record<string,string> = {
  ADMIN: '管理员', SUPER_ADMIN: '超级管理员', RESEARCHER: '研究员', OPERATOR: '交易运营',
  TRADER: '交易运营', CLIENT: '个人客户', CUSTOMER: '个人客户',
}
const roleLabel = computed(() => profile.value?.roles.map(r => roleLabels[r] || r).join('、'))
const { current, tab, switchTab } = useAccountTabs()
onBeforeRouteUpdate(() => !busy.value)
function resetForm() {
  error.value = ''
  draft.value = profile.value ? { ...profile.value } : undefined
  password.old = password.next = password.confirm = ''
}
function setProfile(result: PersonalProfile) {
  profile.value = result
  user.updateDisplayName(result.displayName)
  resetForm()
}
async function load() {
  loading.value = true
  failed.value = false
  try {
    setProfile(await loadProfile())
  } catch {
    failed.value = true
  } finally {
    loading.value = false
  }
}
async function submit() {
  if (busy.value || !draft.value) return
  error.value = ''
  busy.value = true
  try {
    if (tab.value === 'password') {
      if (password.next !== password.confirm) { error.value = '两次输入的新密码不一致'; return }
      if (password.old === password.next) { error.value = '新密码不能与原密码相同'; return }
      if (!/^(?=.*[a-zA-Z])(?=.*\d)\S{8,32}$/u.test(password.next)) {
        error.value = '请按要求填写新密码'
        return
      }
      await changePassword(password.old, password.next)
      auth.clearToken()
      resetForm()
      await router.replace('/login')
      ElMessage.success('密码已修改，请使用新密码登录')
      return
    }
    const { displayName, bio, risk, target, maxDD, interest, focus, tickers, scope, range, density } = draft.value
    if (tab.value === 'profile' && !displayName.trim()) { error.value = '请输入显示名称'; return }
    const changes = tab.value === 'preferences' ? {risk, target, maxDD: String(maxDD), interest, focus}
      : tab.value === 'display' ? {tickers, scope, range, density} : {displayName, bio}
    setProfile(await updateProfile(changes))
    ElMessage.success('设置已保存')
  } catch {
    // The HTTP interceptor shows the server's validation message.
  } finally {
    busy.value = false
  }
}
function restoreDisplay() {
  if (!draft.value) return
  Object.assign(draft.value, { tickers:'显示', scope:'自选相关', range:'252', density:'标准' })
  void submit()
}
watch(tab, resetForm)
onMounted(load)
</script>

<style scoped>
.me-main { min-height: 350px; padding: 18px 0 48px; color: var(--ink); font: 14px/1.55 var(--el-font-family); }
.me-grid { width: 100%; max-width: 1040px; display: grid; grid-template-columns: minmax(0, 1.8fr) minmax(245px, 1fr); gap: 8%; align-items: start; margin: 0 auto; }
.me-form h1, aside h2 { font-size: 20px; line-height: 30px; font-weight: 600; margin: 0 0 24px; }
aside h2 { font-size: 17px; }
.me-form fieldset { min-width: 0; padding: 0; margin: 0; border: 0; }
.me-form label { display: block; font-weight: 500; margin-bottom: 21px; }
.me-form :is(input:not([hidden]), textarea, select) {
  display: block; width: 100%; padding: 9px 12px; margin-top: 7px; box-sizing: border-box;
  border: 1px solid #cfd3e0; border-radius: 0; color: var(--ink); font: inherit; font-weight: 400; background: white;
}
.me-form textarea { resize: vertical; min-height: 84px; }
.me-form :is(input, textarea, select):focus { outline: 1px solid var(--fp); outline-offset: -1px; }
.me-form small { display: block; color: var(--muted); font-size: 13px; margin-top: 6px; font-weight: 400; }
.me-form .count { text-align: right; }
.pair { display: grid; grid-template-columns: 1fr 1fr; gap: 20px; }
.me-buttons { display: flex; align-items: center; gap: 24px; }
.me-main button { color: var(--fp); background: none; border: none; font: inherit; padding: 0; cursor: pointer; text-decoration: none; }
.me-main button:not(.save):hover, aside a:hover { text-decoration: underline; }
.me-form .save { background: var(--fp); color: white; padding: 9px 25px; }
.me-form .save:hover { background: #472398; }
.me-form button:disabled { cursor: wait; opacity: .7; }
.me-form [role="alert"] { color: #b82c39; }
aside { padding-left: 12%; border-left: 1px solid var(--rule); min-width: 0; }
aside dl { display: grid; grid-template-columns: max-content minmax(0, 1fr); gap: 17px 26px; margin: 0; }
aside dt { color: var(--muted); }
aside dd { overflow-wrap: anywhere; margin: 0; }
aside button { display: block; margin-top: 15px; }
.me-failure { text-align: center; margin: 44px 0; }
@media(max-width: 740px) {
  .me-grid { grid-template-columns: minmax(0, 1fr); gap: 32px; }
  .me-main { padding-top: 25px; }
  aside { border: none; border-top: 1px solid var(--rule); padding: 24px 0 0; }
}
@media(max-width: 450px) { .pair { grid-template-columns: 1fr; gap: 0; } }
</style>
