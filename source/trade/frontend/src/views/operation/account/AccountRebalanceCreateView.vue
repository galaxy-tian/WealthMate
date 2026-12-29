<template>
  <div class="account-editor" v-loading="loading">
    <el-card shadow="never" class="operation-card">
      <template #header><div class="page-back-heading"><PageBack @click="$router.push('/operation/account-rebalance')" /><strong>指定账户调仓</strong></div></template>
      <el-form inline @submit.prevent>
        <el-form-item label="财富账号"><el-input v-model.trim="keyword" placeholder="输入财富账号或片段" clearable @input="clear" @keyup.enter="search" /></el-form-item>
        <el-form-item><el-button type="primary" @click="search">查询持仓</el-button></el-form-item>
        <el-form-item label="调仓原因"><el-input v-model.trim="reason" maxlength="300" placeholder="填写调仓原因" /></el-form-item>
      </el-form>
      <template v-if="matches.length">
        <p>匹配 {{ matchCount }} 个账户，请核对客户和产品后选择。</p>
        <el-table :data="matches" row-key="wealthAccountId" stripe>
          <el-table-column label="财富账号" prop="accountNo" />
          <el-table-column label="客户" prop="customerName" />
          <el-table-column label="组合产品" prop="productName" />
          <el-table-column label="操作" width="120"><template #default="{row}">
            <el-button link type="primary" @click="load(row.wealthAccountId)">选择账户</el-button>
          </template></el-table-column>
        </el-table>
        <el-pagination v-if="matchCount > 10" :total="matchCount" :current-page="matchPage" :page-size="10" layout="prev,pager,next" @current-change="findAccounts" />
      </template>
      <el-empty v-else-if="!account" :description="notice" :image-size="72" />
      <el-descriptions v-else border :column="3">
        <el-descriptions-item label="财富账号">{{account.accountNo}}</el-descriptions-item>
        <el-descriptions-item label="客户">{{account.customerName}}</el-descriptions-item>
        <el-descriptions-item label="组合产品">{{account.productName}}</el-descriptions-item>
        <el-descriptions-item label="总资产">{{cash(account.totalAsset)}}</el-descriptions-item>
        <el-descriptions-item label="可用资金">{{cash(account.availableCash)}}</el-descriptions-item>
        <el-descriptions-item label="最大偏离">{{points(deviation.maxDeviation)}} 个百分点 · {{deviation.riskStatus==='WARNING'?'需关注':'正常'}}</el-descriptions-item>
      </el-descriptions>
    </el-card>
    <el-card v-if="account" shadow="never" class="operation-card">
      <template #header><strong>偏离分析与单户建议</strong></template>
      <el-alert title="买入填金额（元），卖出填份额（份）。只能缩减建议，填 0 表示跳过。每次生成均为独立新方案，须重新审批。" type="info" :closable="false" />
      <el-table :data="rows" stripe>
        <el-table-column label="基金" min-width="146">
          <template #default="{ row }">
            <div>{{ row.fundName }}</div>
            <small v-if="row.fundCode" class="operation-muted">{{ row.fundCode }}</small>
          </template>
        </el-table-column>
        <el-table-column label="标准 / 实际" min-width="238" align="right" class-name="weight-pair"><template #default="{row}">{{points(row.standardWeight)}}% / {{points(row.currentWeight)}}%</template></el-table-column>
        <el-table-column label="偏离（百分点）" width="135" align="right"><template #default="{row}">{{points(row.weightDeviation)}}</template></el-table-column>
        <el-table-column label="状态" width="110"><template #default="{row}">{{labels[row.deviationStatus]}}</template></el-table-column>
        <el-table-column label="建议方向" width="96"><template #default="{row}">{{labels[row.adjustmentDirection]}}</template></el-table-column>
        <el-table-column label="建议金额（元）" width="145" align="right"><template #default="{row}">{{cash(row.adjustmentAmount)}}</template></el-table-column>
        <el-table-column label="执行数量" width="208" fixed="right" align="right"><template #default="{row}">
          <template v-if="row.adjustmentDirection!=='HOLD'"><el-input-number v-model="row.quantity" :controls="false" :precision="row.adjustmentDirection==='SELL'?6:2" :min="0" style="width:144px" /> {{row.adjustmentDirection==='SELL'?'份':'元'}}</template><span v-else>—</span>
        </template></el-table-column>
      </el-table>
      <p v-if="account.status!=='ACTIVE'">非有效账户只能查看偏离，不能发起调仓。</p>
      <div class="actions"><el-button type="primary" :loading="creating" :disabled="account.status!=='ACTIVE'" @click="create">生成方案并送审</el-button></div>
    </el-card>
  </div>
</template>
<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { formatDecimal, formatMoney } from '@/utils/format'
import {onScopeDispose,ref,watch} from 'vue'
import {useRoute,useRouter} from 'vue-router'
import {ElMessage,ElMessageBox} from 'element-plus'
import {type AccountSuggestion,analyzeWealthAccountDeviation,createAccountRebalance,getWealthAccountDetail,getWealthAccounts} from '@/api/accountRebalance'
const route=useRoute(),router=useRouter()
const loading=ref(false), keyword=ref(''),reason=ref('持仓偏离调整'), notice=ref('请查询财富账户')
const account=ref<any>(),deviation=ref<any>(),rows=ref<any[]>([])
const labels:Record<string,string>={MISSING:'缺失',EXTRA:'额外持仓',OVERWEIGHT:'超配',UNDERWEIGHT:'低配',MATCHED:'基本匹配',BUY:'买入',SELL:'卖出',HOLD:'保持'}
const points=(n:number)=>formatDecimal(Number(n)*100)
const cash=(n:number)=>formatMoney(n)
let serial=0
const creating = ref(false)
onScopeDispose(() => { ++serial })
const matches = ref<{wealthAccountId:number; accountNo:string; customerName:string; productName:string}[]>([])
const matchCount = ref(0), matchPage = ref(1)
function clear(){serial++;matches.value=[];account.value=undefined;deviation.value=undefined;rows.value=[];loading.value=false;notice.value='请查询财富账户'}
function search(){ return findAccounts(1) }
async function findAccounts(page:number){
  clear()
  if(!keyword.value) return
  const key=serial
  loading.value = true
  try {
    const {records,total}=(await getWealthAccounts({accountNo:keyword.value,pageNo:page,pageSize:10})).data
    if(key!==serial) return
    if(!records.length){notice.value='未找到该财富账号';return}
    if(total===1 && records[0].accountNo.toUpperCase()===keyword.value.toUpperCase()) {
      await load(records[0].wealthAccountId)
      return
    }
    matches.value=records
    matchCount.value=total
    matchPage.value=page
  } catch {
    if (key === serial) notice.value = '查询失败，请重试'
  } finally { if(key === serial) loading.value = false }
}
async function load(id:number){
  clear();const key=serial;loading.value=true
  try {
    const [a,d]=await Promise.all([getWealthAccountDetail(id),analyzeWealthAccountDeviation(id)])
    if(key!==serial) return
    account.value=a.data;keyword.value=a.data.accountNo;deviation.value=d.data
    rows.value=d.data.deviations.map((i:any)=>({...i,quantity:i.adjustmentDirection==='SELL'?i.estimatedShare:i.adjustmentAmount}))
  } catch {
    if (key === serial) notice.value = '无法读取账户持仓，请重新查询'
  } finally {if(key===serial)loading.value=false}
}
watch(() => route.query.accountId, id => {
  keyword.value = ''
  reason.value = '持仓偏离调整'
  if (id) load(Number(id))
  else clear()
}, {immediate:true})
async function create(){
  if (!account.value || loading.value || creating.value || account.value.status !== 'ACTIVE') return
  if(!reason.value) return ElMessage.warning('请填写调仓原因')
  const active=rows.value.filter(i=>i.adjustmentDirection!=='HOLD')
  const limits=active.map(i=>({fundId:i.fundId,direction:i.adjustmentDirection,quantity:i.quantity}))
  if (limits.some(i => !Number.isFinite(i.quantity))) return ElMessage.warning('请填写每笔执行数量，跳过请填 0')
  if (!limits.some(i=>i.quantity>0)) return ElMessage.warning('没有需要交易的明细')
  const reductions=limits.filter((entry,index)=>entry.quantity!==Number(entry.direction==='SELL'?active[index].estimatedShare:active[index].adjustmentAmount))
  const key = serial
  const { wealthAccountId: accountId, productId, accountNo } = account.value
  const expectedSuggestions = rows.value.map((row: AccountSuggestion) => ({
    fundId: row.fundId, adjustmentDirection: row.adjustmentDirection, adjustmentAmount: row.adjustmentAmount,
    estimatedShare: row.estimatedShare, currentShare: row.currentShare,
    currentMarketValue: row.currentMarketValue, targetMarketValue: row.targetMarketValue,
  }))
  const message = active.map((row, i) => `${row.fundCode} ${labels[row.adjustmentDirection]} ${limits[i].quantity} ${row.adjustmentDirection === 'SELL' ? '份' : '元'}`).join('；')
  creating.value = true
  try {
    if (!await ElMessageBox.confirm(`${accountNo}：${message}。生成新方案并送审？不会立即下单。`, '核对账户', { autofocus: false }).catch(() => false) || key !== serial) return
    loading.value = true
    const result = await createAccountRebalance({ accountId, productId, rebalanceReason: reason.value, limits: reductions, expectedSuggestions })
    if (key === serial) await router.push(`/operation/account-rebalance/${result.data.accountRebalanceId}`)
  } finally {
    creating.value = false
    if (key === serial) loading.value = false
  }
}
</script>
<style scoped>
.account-editor :deep(.weight-pair .cell) { white-space: nowrap; font-variant-numeric: tabular-nums; }
.account-editor {display:grid;gap:16px;grid-template-columns:minmax(0,1fr)}
.actions {display:flex;justify-content:flex-end;margin-top:16px}
</style>
