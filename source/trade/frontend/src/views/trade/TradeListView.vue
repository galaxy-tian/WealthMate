<template>
  <div class="client-flow-page">
    <div class="flow-title-row">
      <div>
        <h1>交易记录</h1>
        <p>统一查看交易单、资金流水和交割进度。</p>
      </div>
      <SourceTag source="/api/trade-orders + /api/transaction-flows" />
    </div>

    <el-tabs v-model="activeTab" class="trade-tabs">
      <el-tab-pane label="订单列表" name="orders" />
      <el-tab-pane label="交易流水" name="flows" />
    </el-tabs>

    <SearchPanel :model="filters" :loading="loading" @search="loadData" @reset="resetFilters">
      <el-row :gutter="14">
        <el-col :xl="6" :lg="8" :md="12" :sm="24">
          <el-form-item label="交易类型">
            <el-select v-model="filters.orderType" placeholder="全部类型" clearable>
              <el-option label="买入" value="BUY" />
              <el-option label="赎回" value="REDEEM" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :xl="6" :lg="8" :md="12" :sm="24">
          <el-form-item label="订单状态">
            <el-select v-model="filters.status" placeholder="全部状态" clearable>
              <el-option label="已提交" value="SUBMITTED" />
              <el-option label="已确认" value="CONFIRMED" />
              <el-option label="失败" value="FAILED" />
              <el-option label="已取消" value="CANCELED" />
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>
    </SearchPanel>

    <el-card class="flow-card" shadow="never">
      <div class="order-stats">
        <div v-for="item in orderStats" :key="item.label">
          <span>{{ item.label }}</span>
          <strong :class="item.class">{{ item.value }}</strong>
        </div>
      </div>
    </el-card>

    <DataTable
      v-if="activeTab === 'orders'"
      v-model:page-no="filters.pageNo"
      v-model:page-size="filters.pageSize"
      :rows="orders"
      :total="total"
      :loading="loading"
      row-key="orderId"
      @update:page-no="loadData"
      @update:page-size="loadData"
    >
      <el-table-column label="订单信息" min-width="220">
        <template #default="{ row }">
          <strong>{{ cleanText(row.productName) || `订单 ${row.orderNo}` }}</strong>
          <p class="flow-muted">{{ row.orderNo || '-' }}</p>
        </template>
      </el-table-column>
      <el-table-column label="类型" width="120">
        <template #default="{ row }"><el-tag :type="row.orderType === 'BUY' ? 'primary' : 'success'" effect="light">{{ orderTypeText(row.orderType) }}</el-tag></template>
      </el-table-column>
      <el-table-column label="状态" width="120">
        <template #default="{ row }"><StatusTag :value="row.status" /></template>
      </el-table-column>
      <el-table-column label="下单时间" width="180">
        <template #default="{ row }">{{ formatDateTime(row.submittedAt || row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">查看详情</el-button>
        </template>
      </el-table-column>
    </DataTable>

    <DataTable
      v-else
      v-model:page-no="flowFilters.pageNo"
      v-model:page-size="flowFilters.pageSize"
      :rows="flows"
      :total="flowTotal"
      :loading="loading"
      row-key="id"
      @update:page-no="loadFlows"
      @update:page-size="loadFlows"
    >
      <el-table-column label="交易时间" min-width="170">
        <template #default="{ row }">{{ formatDateTime(row.flowTime) }}</template>
      </el-table-column>
      <el-table-column label="类型" width="140">
        <template #default="{ row }">{{ flowTypeText(row.flowType) }}</template>
      </el-table-column>
      <el-table-column label="金额" width="160">
        <template #default="{ row }"><strong :class="toNumber(row.amount) >= 0 ? 'return-up' : 'return-down'">{{ formatMoney(row.amount) }} 元</strong></template>
      </el-table-column>
      <el-table-column label="状态" width="120">
        <template #default="{ row }"><StatusTag :value="row.status" /></template>
      </el-table-column>
      <el-table-column label="流水号" prop="flowNo" min-width="210" show-overflow-tooltip />
      <el-table-column label="备注" prop="remark" min-width="180" show-overflow-tooltip />
    </DataTable>

    <el-drawer v-model="drawerVisible" title="订单详情" size="420px">
      <div v-if="selectedOrder" class="drawer-detail">
        <h2>{{ cleanText(selectedOrder.productName) || selectedOrder.orderNo }}</h2>
        <StatusTag :value="selectedOrder.status" />
        <div class="summary-row"><span>订单编号</span><strong>{{ selectedOrder.orderNo || '-' }}</strong></div>
        <div class="summary-row"><span>订单类型</span><strong>{{ orderTypeText(selectedOrder.orderType) }}</strong></div>
        <div class="summary-row"><span>下单时间</span><strong>{{ formatDateTime(selectedOrder.submittedAt || selectedOrder.createdAt) }}</strong></div>
        <el-button class="drawer-button" type="primary" @click="$router.push(`/client/trades/${selectedOrder.orderId}`)">打开完整详情</el-button>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { currentAccounts } from '@/api/currentClient'
import { computed, onMounted, reactive, ref, watch } from 'vue'
import DataTable from '@/components/table/DataTable.vue'
import SearchPanel from '@/components/form/SearchPanel.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import StatusTag from '@/components/common/StatusTag.vue'
import { getTradeOrders, getTransactionFlows } from '@/api/trade'
import { cleanText, filterDisplayRecords, flowTypeText, formatDateTimeMinute, formatMoney, orderTypeText, toNumber } from '@/utils/format'
import { resolveAccount } from '@/utils/clientFlow'
import type { WealthAccount } from '@/types/client'
import type { TradeOrderListItem, TransactionFlow } from '@/types/trade'

const activeTab = ref('orders')
const loading = ref(false)
const accounts = ref<WealthAccount[]>([])
const selectedAccount = ref<WealthAccount | null>(null)
const orders = ref<TradeOrderListItem[]>([])
const flows = ref<TransactionFlow[]>([])
const total = ref(0)
const flowTotal = ref(0)
const drawerVisible = ref(false)
const selectedOrder = ref<TradeOrderListItem | null>(null)

const filters = reactive({ orderType: '', status: '', pageNo: 1, pageSize: 10 })
const flowFilters = reactive({ pageNo: 1, pageSize: 10 })

const orderStats = computed(() => {
  const all = total.value
  const buy = orders.value.filter((item) => item.orderType === 'BUY').length
  const redeem = orders.value.filter((item) => item.orderType === 'REDEEM').length
  const progressing = orders.value.filter((item) => ['SUBMITTED', 'CREATED'].includes(String(item.status))).length
  const finished = orders.value.filter((item) => ['CONFIRMED', 'SUCCESS'].includes(String(item.status))).length
  const canceled = orders.value.filter((item) => ['CANCELED', 'REJECTED'].includes(String(item.status))).length
  return [
    { label: '全部订单', value: all },
    { label: '买入订单', value: buy, class: 'blue' },
    { label: '赎回订单', value: redeem, class: 'green' },
    { label: '进行中', value: progressing, class: 'orange' },
    { label: '已完成', value: finished },
    { label: '已取消', value: canceled },
  ]
})

const formatDateTime = formatDateTimeMinute

async function loadData() {
  loading.value = true
  try {
    const res = await getTradeOrders({
      wealthAccountId: selectedAccount.value?.wealthAccountId,
      orderType: filters.orderType || undefined,
      status: filters.status || undefined,
      pageNo: 1,
      pageSize: 200,
    })
    const displayRecords = filterDisplayRecords(res.data?.records || [], ['orderNo', 'productName'])
    const start = (filters.pageNo - 1) * filters.pageSize
    orders.value = displayRecords.slice(start, start + filters.pageSize)
    total.value = displayRecords.length
  } finally {
    loading.value = false
  }
}

async function loadFlows() {
  loading.value = true
  try {
    const res = await getTransactionFlows({
      accountId: selectedAccount.value?.wealthAccountId,
      customerId: selectedAccount.value?.customerId,
      pageNo: 1,
      pageSize: 200,
    })
    const displayRecords = filterDisplayRecords(res.data?.records || [], ['flowNo', 'remark'])
    const start = (flowFilters.pageNo - 1) * flowFilters.pageSize
    flows.value = displayRecords.slice(start, start + flowFilters.pageSize)
    flowTotal.value = displayRecords.length
  } finally {
    loading.value = false
  }
}

function resetFilters() {
  filters.orderType = ''
  filters.status = ''
  filters.pageNo = 1
  loadData()
}

function openDetail(row: TradeOrderListItem) {
  selectedOrder.value = row
  drawerVisible.value = true
}

watch(activeTab, (tab) => {
  if (tab === 'flows' && !flows.value.length) loadFlows()
})

async function loadAccounts() {
  const accountRes = await currentAccounts()
  accounts.value = accountRes.data?.records || []
  selectedAccount.value = resolveAccount(accounts.value)
}

onMounted(async () => {
  await loadAccounts()
  await loadData()
})
import {onUnmounted as fpUnmount} from 'vue'
function fpRefetch(){if(!document.hidden&&!document.querySelector('.el-dialog,.el-message-box,.el-loading-mask')&&!['INPUT','TEXTAREA'].includes(document.activeElement?.tagName||''))void loadData()}
window.addEventListener('focus',fpRefetch)
fpUnmount(()=>window.removeEventListener('focus',fpRefetch))
</script>

<style scoped>
.order-stats {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 12px;
}

.order-stats div {
  text-align: center;
}

.order-stats span,
.order-stats strong {
  display: block;
}

.order-stats span {
  color: #64748b;
}

.order-stats strong {
  margin-top: 8px;
  color: #211d32;
  font-size: 26px;
}

.order-stats .blue {
  color: #5931b5;
}

.order-stats .green {
  color: #10b981;
}

.order-stats .orange {
  color: #f97316;
}

.drawer-detail {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.drawer-button {
  margin-top: 20px;
}

@media (max-width: 1180px) {
  .order-stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
