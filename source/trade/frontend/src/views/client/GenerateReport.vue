<template>
  <el-button type="primary" @click="open">{{ previous ? '生成修订版' : '生成报告' }}</el-button>
  <el-dialog v-model="visible" title="发布投资报告" width="min(500px, 94vw)" append-to-body>
    <el-form label-position="top">
      <el-form-item label="财富账户">
        <el-select v-model="account" :disabled="!!previous" placeholder="请选择报告对应的账户">
          <el-option v-for="row in accounts" :key="row.wealthAccountId" :value="row.wealthAccountId"
            :label="(row.productName || row.productCode || '组合') + ' · 尾号 ' + row.accountNo?.slice(-4)" />
        </el-select>
      </el-form-item>
      <el-form-item label="报告类型">
        <el-radio-group v-model="type" :disabled="!!previous"><el-radio value="MONTHLY">月度</el-radio><el-radio value="QUARTERLY">季度</el-radio></el-radio-group>
      </el-form-item>
      <el-form-item label="报告截止日期">
        <el-date-picker v-model="end" type="date" value-format="YYYY-MM-DD" :clearable="false" :disabled-date="blocked" />
      </el-form-item>
    </el-form>
    <p v-if="end">{{ start }} 至 {{ end }}，按期间内实际账户快照统计。</p>
    <p>{{ previous ? '保留原报告和阅读记录，另行发布一个新版本。' : '同一账户已发布的同一期间报告可直接查看，修订请从详情发起。' }}</p>
    <template #footer>
      <el-button @click="visible=false">取消</el-button>
      <el-button type="primary" :loading="busy" :disabled="!account || !end || !owner" @click="submit">确认发布</el-button>
    </template>
  </el-dialog>
</template>
<script setup lang="ts">
import { computed,ref } from 'vue'
import { useRouter } from 'vue-router'
import { currentAccounts, getBoundProfile } from '@/api/currentClient'
import type { WealthAccount } from '@/types/client'
import type { ClientReportDetail } from '@/types/clientDisclosureReport'
import type { ApiResponse } from '@/types/common'
import http from '@/api/http'

const props=defineProps<{previous?: ClientReportDetail}>()
const router=useRouter()
const visible=ref(false), busy=ref(false), type=ref('MONTHLY'), end=ref('')
const account=ref<number>(), owner=ref<number>(), accounts=ref<WealthAccount[]>([])
const start=computed(()=>{
  if (!end.value) return ''
  const [year,month] = end.value.split('-').map(Number)
  const first = type.value==='MONTHLY' ? month : Math.floor((month-1)/3)*3+1
  return year+'-'+String(first).padStart(2,'0')+'-01'
})
function blocked(day:Date) {
  if(day.getTime()>Date.now()) return true
  const base=props.previous?.periodStart
  if(!base) return false
  const [year,month]=base.split('-').map(Number)
  const group=type.value==='MONTHLY'?1:3
  return day.getFullYear()!==year || Math.floor(day.getMonth()/group)!==Math.floor((month-1)/group)
}
async function open() {
  const [profile,list]=await Promise.all([getBoundProfile(),currentAccounts()])
  owner.value=profile.customerId
  accounts.value=list.data.records
  account.value=props.previous?.accountId
  end.value=props.previous?.periodEnd || ''
  type.value=props.previous?.reportType || 'MONTHLY'
  visible.value=true
}
async function submit() {
  if(busy.value || !account.value || !end.value || !start.value) return
  busy.value=true
  try {
    const res=await http.post<unknown,ApiResponse<{reportId:number}>>('/api/client-reports/generate',{
      customerId:owner.value,accountId:account.value,reportType:type.value,periodStart:start.value,periodEnd:end.value,
      publishAfterGenerate:true,reviseReportId:props.previous?.reportId,
    })
    visible.value=false
    await router.push('/client/reports/'+res.data.reportId)
  } finally { busy.value=false }
}
</script>
