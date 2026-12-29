<template>
  <div class="billing" v-loading="busy">
    <el-card shadow="never">
      <el-form class="operation-query-bar" label-position="top" @submit.prevent="search">
        <el-form-item label="财富账户或组合名称"><el-input v-model.trim="keyword" clearable placeholder="输入账户或产品片段" /></el-form-item>
        <el-form-item label="计提截止日"><el-date-picker v-model="day" type="date" value-format="YYYY-MM-DD" :clearable="false" @change="bill = undefined" /></el-form-item>
        <el-form-item class="query-actions"><el-button type="primary" native-type="submit">查询</el-button><el-button @click="reset">重置</el-button></el-form-item>
      </el-form>
      <el-table :data="accounts" empty-text="暂无匹配的已配置账户">
        <el-table-column prop="accountNo" label="财富账户" min-width="120" />
        <el-table-column prop="productName" label="组合名称" min-width="165" />
        <el-table-column label="年费率" align="right" width="108"><template #default="{row}">{{ formatFeeRate(row.annualRate) }}</template></el-table-column>
        <el-table-column label="扣收周期" width="110"><template #default="{row}">{{ row.months === 3 ? '按季' : '按月' }}</template></el-table-column>
        <el-table-column prop="effectiveFrom" label="生效日" width="128" />
        <el-table-column label="操作" fixed="right" width="105"><template #default="{row}"><el-button type="primary" link @click="requestBill('preview', row.accountId)">核对计提</el-button></template></el-table-column>
      </el-table>
    </el-card>
    <el-alert v-if="error" type="error" :title="error" show-icon :closable="false" />
    <el-card v-if="bill" shadow="never">
      <template #header><div class="bill-head"><strong>{{ bill.accountNo }} · {{ bill.start }} 至 {{ day }}</strong>
        <el-tag :type="bill.state === 'PAID' ? 'success' : 'info'">{{ labels[bill.state] }}</el-tag></div></template>
      <div class="bill-head">
        <span>期间合计 <b>{{ bill.total == null ? '待核实' : formatMoney(bill.total) + ' 元' }}</b></span>
        <span>可用资金 {{ formatMoney(bill.cash) }} 元</span><span>期末 {{ bill.end }}</span>
        <el-button type="primary" :disabled="bill.state !== 'DRAFT' || busy" @click="requestBill('accrue', bill.accountId)">确认计提</el-button>
        <el-button type="primary" :disabled="bill.state !== 'READY' || busy" @click="collect">扣收服务费</el-button>
      </div>
      <el-alert v-if="bill.state === 'MISSING'" type="warning" title="缺少有效资产快照，请核对下方缺失日期。" :closable="false" />
      <p>日终估值仅记应计费用。日资产乘以当期规则年费率，除以当年天数，期末逐日汇总后再扣收。V0 表示初始计费政策。</p>
      <el-table :data="bill.days" max-height="420">
        <el-table-column prop="day" label="计费日期" min-width="124" />
        <el-table-column label="日资产（元）" min-width="130" align="right"><template #default="{row}">{{ row.base == null ? '缺少快照' : formatMoney(row.base) }}</template></el-table-column>
        <el-table-column label="年费率" width="105" align="right"><template #default>{{ formatFeeRate(bill.rate) }}</template></el-table-column>
        <el-table-column label="日计提（元）" min-width="135" align="right"><template #default="{row}">{{ row.accrued == null ? '—' : formatMoney(row.accrued) }}</template></el-table-column>
        <el-table-column label="计提来源" min-width="165">
          <template #default="{row}">{{ row.sourceMode === 'CLOSE' ? '日终批次 ' + row.runId : row.sourceMode === 'MANUAL' ? '人工确认' : row.saved ? '历史记录' : '—' }}<span v-if="row.ruleRevision!=null"> · V{{ row.ruleRevision }}</span></template>
        </el-table-column>
        <el-table-column label="状态" width="110"><template #default="{row}">{{ row.saved ? (bill.state === 'PAID' ? '已结算' : '已计提') : row.base == null ? '待补证' : '待计提' }}</template></el-table-column>
      </el-table>
    </el-card>
  </div>
</template>
<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessageBox } from 'element-plus'
import http from '@/api/http'
import type { ApiResponse } from '@/types/common'
import { formatMoney } from '@/utils/format'
import { formatFeeRate } from '@/utils/clientTrade'
const labels = { DRAFT:'待计提', OPEN:'已计提 · 未到期末', READY:'待扣收', PAID:'已结算', MISSING:'缺少快照' }
type Account = {accountId:number; accountNo:string; productName:string; annualRate:number; months:number; effectiveFrom:string}
type Bill = {accountId:number; accountNo:string; start:string; end:string; state:keyof typeof labels; cash:number; total:number | null; rate:number; days:{day:string; base:number|null; accrued:number|null; saved:boolean;sourceMode?:string;ruleRevision?:number;runId?:number}[]}
const endpoint = '/api/operation/advice-billing'
const accounts = ref<Account[]>([]), bill = ref<Bill>(), keyword = ref(''), busy = ref(false), error = ref('')
const previousEnd = () => new Date(new Date().getFullYear(), new Date().getMonth(), 0, 12).toLocaleDateString('sv-SE')
const day = ref(previousEnd())
async function search() {
  if (busy.value) return
  busy.value = true; bill.value = undefined; error.value = ''
  try { accounts.value = (await http.get<unknown,ApiResponse<Account[]>>(endpoint,{params:{keyword:keyword.value}})).data }
  catch (e) { accounts.value = []; error.value = (e as Error).message }
  finally { busy.value = false }
}
function reset() { keyword.value = ''; day.value = previousEnd(); search() }
async function requestBill(action:'preview'|'accrue'|'collect',accountId:number) {
  if (busy.value) return
  if (action === 'preview') bill.value = undefined
  busy.value = true; error.value = ''
  try { bill.value = (await http.post<unknown,ApiResponse<Bill>>(`${endpoint}/${action}`,{accountId,day:day.value,expectedFee:bill.value?.total})).data }
  catch (e) { error.value = (e as Error).message }
  finally { busy.value = false }
}
async function collect() {
  const current = bill.value
  if (!current || current.state !== 'READY' || current.total == null) return
  const ok = await ElMessageBox.confirm(`将从 ${current.accountNo} 扣收 ${current.start} 至 ${current.end} 的投顾服务费 ${formatMoney(current.total)} 元。`, '复核服务费', {confirmButtonText:'确认扣收',cancelButtonText:'取消'}).then(()=>true).catch(()=>false)
  if (ok && current === bill.value) await requestBill('collect',current.accountId)
}
onMounted(search)
</script>
<style scoped>
.billing {display:grid;grid-template-columns:minmax(0,1fr);gap:var(--zh-gap,16px)}
.billing :deep(.el-card) {border-radius:var(--zh-radius,10px)}
.bill-head {display:flex;align-items:center;gap:16px;flex-wrap:wrap;font-variant-numeric:tabular-nums}
.bill-head b {font-size:22px;color:var(--el-color-primary)}
.billing p {font-size:13px;color:var(--el-text-color-secondary);line-height:1.7}
</style>
