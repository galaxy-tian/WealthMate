<template>
  <div class="editor" v-loading="busy">
    <div v-if="unavailable">
      <PageBack @click="back(0)" />
      <el-empty description="无法读取这张草稿，请返回后重新选择计划。" />
    </div>
    <template v-else>
    <el-card shadow="never" class="operation-card">
      <template #header><div class="page-back-heading"><PageBack @click="back()" /><strong>{{ id ? '修订计划 · '+taskNo : '新建组合调仓计划' }}</strong></div></template>
      <el-alert v-if="rejectReason" :title="'上次驳回：'+rejectReason" type="warning" :closable="false" />
      <el-form label-position="top" @submit.prevent>
        <div class="pair">
          <el-form-item label="组合产品" required>
            <el-input v-if="id" :model-value="productName" disabled />
            <el-select v-else v-model="productId" filterable remote :remote-method="search" placeholder="搜索已上架产品名称或代码" @change="choose">
              <el-option v-for="p in products" :key="p.productId" :value="p.productId" :label="`${p.productCode} · ${p.productName}`" />
            </el-select>
          </el-form-item>
          <el-form-item label="关联策略"><el-input :model-value="strategy || '选择产品后自动带入'" disabled /></el-form-item>
        </div>
        <el-form-item label="任务名称" required><el-input v-model.trim="taskName" maxlength="128" placeholder="填写本次调仓任务名称" /></el-form-item>
        <el-form-item label="调仓原因" required><el-input v-model.trim="reason" type="textarea" maxlength="500" show-word-limit placeholder="请说明调整原因与风险考虑" /></el-form-item>
      </el-form>
      <el-alert v-if="!id" type="info" :closable="false" title="保存时复制产品标准持仓和有效策略的目标权重。可在草稿详情中编辑计划，不会修改产品或策略。" />
    </el-card>
    <el-card v-if="id" shadow="never" class="operation-card">
      <template #header><div class="operation-card-header"><strong>目标持仓</strong><el-button @click="rows.push({})">添加基金</el-button></div></template>
      <el-table :data="rows" empty-text="调仓明细为空，请添加基金">
        <el-table-column label="成分基金" min-width="270"><template #default="{row}">
          <el-select v-model="row.fundId" filterable remote :remote-method="findFunds" placeholder="搜索基金代码或名称">
            <el-option v-for="(label,key) in funds" :key="key" :value="Number(key)" :label="label" />
          </el-select>
        </template></el-table-column>
        <el-table-column label="原权重" width="120" align="right"><template #default="{row}">{{ formatDecimal((before[row.fundId] || 0)*100) }}%</template></el-table-column>
        <el-table-column label="目标权重（%）" width="190" align="right"><template #default="{row}"><el-input-number v-model="row.percent" :controls="false" :precision="4" :min="0" :max="100" /></template></el-table-column>
        <el-table-column label="操作" width="85" align="right"><template #default="{$index}"><el-button link type="danger" @click="rows.splice($index,1)">移除</el-button></template></el-table-column>
      </el-table>
      <p>目标权重合计 <strong>{{ formatDecimal(total/10000) }}%</strong></p>
    </el-card>
    <div class="actions"><el-button v-if="id" @click="check(true)">校验权重</el-button><el-button type="primary" :loading="busy" @click="save">保存草稿</el-button></div>
    </template>
  </div>
</template>
<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { formatDecimal } from '@/utils/format'
import { computed, onScopeDispose, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getPortfolioProducts } from '@/api/portfolio'
import { getFunds } from '@/api/fund'
import { createDraft, getRebalanceTaskDetail, updateDraft } from '@/api/rebalance'
import type { PortfolioProduct } from '@/types/portfolio'
const route = useRoute(), router = useRouter()
const id = computed(() => route.params.id === undefined ? 0 : Number(route.params.id))
const unavailable = ref(false)
let version = 0
onScopeDispose(() => { ++version })
const busy = ref(false), productId = ref<number>(), products = ref<PortfolioProduct[]>([])
const productName = ref(''), strategy = ref(''), taskNo = ref(''), taskName = ref(''), reason = ref(''), rejectReason = ref('')
const rows = ref<{fundId?:number; percent?:number}[]>([])
const funds = ref<Record<number,string>>({}), before = ref<Record<number,number>>({})
const total = computed(() => rows.value.reduce((sum,row)=>sum+Math.round((row.percent || 0)*10000),0))
let sequence = 0
async function search(keyword='') {
  const token = ++sequence
  const {data} = await getPortfolioProducts({keyword,status:'LISTED',pageSize:50})
  if (token === sequence) products.value = data.records.filter(p=>p.status==='LISTED')
}
function choose(value:number) { strategy.value = products.value.find(p=>p.productId===value)?.strategyName || '缺少目标策略' }
async function findFunds(keyword='') {
  const request = version
  const {data}=await getFunds({keyword,pageSize:50})
  if (request !== version) return
  for (const i of data.records) funds.value[i.fundId]=`${i.fundCode} · ${i.fundName}`
}
function back(target=id.value) { router.push({path:'/operation/rebalance'+(target?`/${target}`:''),query:route.query}) }
function check(notify=false) {
  const error = !rows.value.length ? '调仓明细为空' : rows.value.some(i=>!i.fundId) ? '请选择基金' :
    new Set(rows.value.map(i=>i.fundId)).size!==rows.value.length ? '调仓明细存在重复基金' :
    rows.value.some(i=>!i.percent) ? '请填写正权重或移除该行' : total.value!==1000000 ? '权重合计必须为100%' : ''
  if (error) ElMessage.warning(error)
  else if (notify) ElMessage.success('权重校验通过')
  return !error
}
async function save() {
  if (busy.value || unavailable.value) return
  const request = version, taskId = id.value
  if (!taskName.value || !reason.value || !productId.value) return ElMessage.warning('请填写任务名称、产品和调仓原因')
  if (taskId && !check()) return
  busy.value=true
  try {
    const data={taskName:taskName.value,triggerReason:reason.value,productId:productId.value}
    if (!taskId) {
      const created = await createDraft(data)
      if (request === version) back(created.data.taskId)
    } else {
      await updateDraft(taskId,{...data,targets:rows.value.map(i=>({fundId:i.fundId!,weight:Math.round(i.percent!*10000)/1000000}))})
      if (request === version) back(taskId)
    }
  } finally { if (request === version) busy.value=false }
}
watch(() => route.params.id, async value => {
  const request = ++version
  ++sequence
  productName.value = strategy.value = taskNo.value = taskName.value = reason.value = rejectReason.value = ''
  productId.value = undefined
  products.value = []; rows.value = []; funds.value = {}; before.value = {}
  busy.value = unavailable.value = false
  if (value === undefined) return search()
  if (!/^\d+$/.test(String(value)) || !Number.isSafeInteger(id.value) || id.value <= 0) {
    unavailable.value = true
    return
  }
  busy.value=true
  try {
    const {data}=await getRebalanceTaskDetail(id.value)
    if (request !== version) return
    if (data.sourceType==='ACCOUNT_REBALANCE' || !['DRAFT','PENDING','CREATED','REJECTED'].includes(data.taskStatus || data.status || '')) return back()
    productName.value=data.productName||''; productId.value=data.productId; strategy.value=data.strategyName||''
    taskName.value=data.taskName||''; taskNo.value=data.taskNo||''; reason.value=data.triggerReason||''
    rejectReason.value=(data as {rejectReason?:string}).rejectReason||''
    for (const i of data.details || []) {
      if (!i.fundId) continue
      funds.value[i.fundId]=`${i.fundCode} · ${i.fundName}`
      before.value[i.fundId]=Number(i.oldWeight??i.currentWeight??0)
      const percent=Number(i.newWeight??i.targetWeight??0)*100
      if(percent>0) rows.value.push({fundId:i.fundId,percent})
    }
    await findFunds()
  } catch {
    if (request === version) unavailable.value = true
  } finally { if (request === version) busy.value=false }
}, { immediate: true })
</script>
<style scoped>
.editor {display:grid;grid-template-columns:minmax(0,1fr);gap:16px}
.pair {display:grid;grid-template-columns:repeat(auto-fit,minmax(280px,1fr));gap:16px}
.actions {display:flex;justify-content:flex-end}
p {font-size:14px;color:var(--el-text-color-regular)}
</style>
