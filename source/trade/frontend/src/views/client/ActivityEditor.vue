<template>
  <el-button type="primary" link @click="start">编辑</el-button>
  <el-dialog v-model="open" :title="mode==='cards'?'编辑模拟银行卡':'编辑投资偏好'" width="min(600px, 92vw)" append-to-body destroy-on-close>
    <el-form v-if="draft" label-position="top" @submit.prevent="save">
      <template v-if="mode === 'cards'">
        <p>仅记录模拟卡尾号，不会连接银行或发起扣款。请勿输入真实卡号。</p>
        <div v-for="(card,i) in draft.cards" :key="i" class="card-edit">
          <el-form-item label="银行名称" required><el-input v-model.trim="card.bankName" maxlength="64" /></el-form-item>
          <el-form-item label="四位尾号" required><el-input v-model.trim="card.cardNo" inputmode="numeric" maxlength="4" /></el-form-item>
          <el-form-item label="用途"><el-input v-model.trim="card.description" maxlength="120" /></el-form-item>
          <el-button link type="danger" @click="draft.cards.splice(i,1)">移除</el-button>
        </div>
        <el-button link type="primary" :disabled="draft.cards.length>=10" @click="draft.cards.push({bankName:'',cardNo:'',description:''})">添加模拟卡</el-button>
      </template>
      <template v-else>
        <el-form-item label="投资目标"><el-input v-model.trim="draft.objective" maxlength="100" /></el-form-item>
        <el-form-item label="投资期限偏好"><el-input v-model.trim="draft.horizon" maxlength="50" /></el-form-item>
        <el-form-item label="关注领域"><el-input v-model.trim="draft.interests" maxlength="150" /></el-form-item>
        <p>投资偏好仅用于个人记录，风险等级以正式测评结果为准。</p>
      </template>
    </el-form>
    <template #footer>
      <el-button @click="open=false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="save">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/http'
import type { ActivityProfile } from '@/types/profile'
const props = defineProps<{ activity: ActivityProfile; mode: 'cards'|'preferences' }>()
const emit = defineEmits<{saved:[]}>()
const open = ref(false)
const saving = ref(false)
const draft = ref<Pick<ActivityProfile,'revision'|'objective'|'horizon'|'interests'|'cards'>>()
function start(){
  const { revision,objective,horizon,interests,cards } = props.activity
  draft.value = { revision,objective,horizon,interests,cards:cards.map(card=>({...card})) }
  open.value = true
}
async function save(){
  if(!draft.value || saving.value) return
  if(draft.value.cards.some(c=>!c.bankName || !/^[0-9]{4}$/.test(c.cardNo))){
    ElMessage.warning('请填写银行名称和四位数字尾号')
    return
  }
  saving.value = true
  try {
    await http.put('/api/client/activity/profile',draft.value)
    open.value = false
    ElMessage.success('资料已保存')
    emit('saved')
  } catch {
    // HTTP interceptor displays the validation or revision error. Preserve the user's draft.
  } finally { saving.value = false }
}
</script>
<style scoped>
p{margin:0 0 16px;color:#63677c;line-height:1.6}
.card-edit{display:grid;grid-template-columns:minmax(0,1fr) 90px minmax(0,1fr) auto;gap:12px;align-items:center}
@media(max-width:560px){.card-edit{grid-template-columns:1fr 100px}}
</style>
