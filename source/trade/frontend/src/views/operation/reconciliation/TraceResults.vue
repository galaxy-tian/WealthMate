<template>
  <div v-if="searched" class="trace-results" v-loading="loading">
    <el-table :data="rows" stripe row-key="id" empty-text="未找到匹配记录">
      <el-table-column prop="id" label="ID" width="92" />
      <el-table-column prop="no" :label="isTrade ? '交易单号' : '交割单号'" min-width="178" />
      <el-table-column prop="account" label="财富账号" min-width="120" />
      <el-table-column prop="description" :label="isTrade ? '组合产品' : '关联交易单'" min-width="160" />
      <el-table-column label="操作" width="102">
        <template #default="{row}"><el-button link type="primary" @click="emit('select',row.id)">查看追踪</el-button></template>
      </el-table-column>
    </el-table>
    <el-pagination v-if="total > size" :total="total" :page-size="size" :current-page="page"
      layout="total, prev, pager, next" @current-change="search" />
  </div>
</template>

<script setup lang="ts">
import { computed, onScopeDispose, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { getOperationDeliveryOrders, getOperationTradeOrders } from '@/api/operationTrade'

type Criteria = {tradeOrderIdText:string; orderNo:string; businessKey:string} | {deliveryOrderIdText:string; deliveryNo:string}
const props = defineProps<{criteria:Criteria; includeTestData:boolean}>()
const emit = defineEmits<{select:[id:number]}>()
const isTrade = computed(() => 'orderNo' in props.criteria)
const rows = ref<{id:number; no?:string; account?:string; description?:string}[]>([])
const loading = ref(false), searched = ref(false), total = ref(0), page = ref(1)
const size = 10
let generation = 0
watch([() => props.criteria, () => props.includeTestData], () => { ++generation; searched.value=false; rows.value=[]; total.value=0 }, { deep:true })
onScopeDispose(() => { ++generation })
async function search(pageNo = 1) {
  const c = props.criteria
  if (!Object.values(c).some(v => v.trim())) return ElMessage.warning('请填写至少一项追踪条件')
  const request = ++generation
  loading.value = searched.value = true
  rows.value = []
  page.value = pageNo
  const params = {pageNo, pageSize:size, includeTestData:props.includeTestData}
  try {
    if ('orderNo' in c) {
      const {data} = await getOperationTradeOrders({...params, orderIdText:c.tradeOrderIdText.trim(),
        orderNo:c.orderNo.trim(), businessKey:c.businessKey.trim()})
      if (request !== generation) return
      total.value = data.total
      rows.value = data.records.map(r => ({id:r.orderId, no:r.orderNo, account:r.accountNo, description:r.productName}))
    } else {
      const {data} = await getOperationDeliveryOrders({...params, deliveryIdText:c.deliveryOrderIdText.trim(), deliveryNo:c.deliveryNo.trim()})
      if (request !== generation) return
      total.value = data.total
      rows.value = data.records.map(r => ({id:r.deliveryId!, no:r.deliveryNo, account:r.accountNo, description:r.orderNo}))
    }
    if (total.value === 1 && rows.value.length === 1) emit('select',rows.value[0].id)
  } finally { if (request === generation) loading.value = false }
}
defineExpose({search})
</script>

<style scoped>
.trace-results { margin-top: 20px; }
.el-pagination { justify-content: flex-end; margin-top: 12px; }
</style>
