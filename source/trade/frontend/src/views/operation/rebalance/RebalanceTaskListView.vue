<template>
  <div class="task-page" v-loading="loading" data-testid="rebalance-task-list-page">
    <div class="metric-grid">
      <OperationMetricCard v-for="item in stats" :key="item.title" v-bind="item" />
    </div>

    <el-card class="operation-card" shadow="never">
      <template #header>
        <div class="operation-card-header"><div class="operation-card-title">组合调仓计划</div>
          <el-button type="primary" @click="$router.push({path:'/operation/rebalance/new',query:{...query}})">新建计划</el-button>
        </div>
      </template>
      <div class="filter-row">
        <el-input v-model="query.keyword" clearable placeholder="任务编号 / 名称 / 产品 / 策略" style="width: 260px" @keyup.enter="search" />
        <el-select v-model="query.taskStatus" clearable placeholder="状态" style="width: 160px">
          <el-option label="草稿" value="DRAFT" />
          <el-option label="已提交" value="SUBMITTED" />
          <el-option label="审批中" value="UNDER_REVIEW" />
          <el-option label="审批通过" value="APPROVED" />
          <el-option label="已生成交易单" value="ORDER_GENERATED" />
          <el-option label="执行中" value="EXECUTING" />
          <el-option label="已驳回" value="REJECTED" />
          <el-option label="已取消" value="CANCELLED" />
          <el-option label="已完成" value="COMPLETED" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
      </div>

      <el-table :data="tasks" stripe>
        <el-table-column label="任务编号" prop="taskNo" min-width="160" />
        <el-table-column label="任务名称" prop="taskName" min-width="180" show-overflow-tooltip />
        <el-table-column label="策略名称" min-width="180"><template #default="{ row }">{{ cleanText(row.strategyName) || '-' }}</template></el-table-column>
        <el-table-column label="触发来源" width="130"><template #default="{ row }">{{ rebalanceModeText(row.sourceType) }}</template></el-table-column>
        <el-table-column label="触发原因" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">{{ rebalanceReasonText(row.triggerReason) }}</template>
        </el-table-column>
        <el-table-column label="预计买入" width="130"><template #default="{ row }">¥{{ formatMoney(row.estimatedBuyAmount) }}</template></el-table-column>
        <el-table-column label="预计卖出" width="130"><template #default="{ row }">¥{{ formatMoney(row.estimatedSellAmount) }}</template></el-table-column>
        <el-table-column label="预计费用" width="110"><template #default="{ row }">¥{{ formatMoney(row.estimatedFee) }}</template></el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="rebalanceTaskStatusType(row.taskStatus || row.status)">{{ rebalanceTaskStatusText(row.taskStatus || row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="160"><template #default="{ row }">{{ formatDateTimeMinute(row.createdAt) }}</template></el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="$router.push({path:`/operation/rebalance/${row.taskId}`,query:{...query}})">详情</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination v-model:current-page="query.pageNo" :total="total" :page-size="query.pageSize" layout="total, prev, pager, next" @current-change="loadTasks" />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import { computed, onMounted, reactive, ref } from 'vue'
import { getStrategyRebalanceTasks } from '@/api/strategyRebalanceMonitor'
import type { RebalanceTask } from '@/types/rebalanceMonitor'
import { cleanText, formatDateTimeMinute, formatMoney, rebalanceModeText, rebalanceReasonText, rebalanceTaskStatusText, rebalanceTaskStatusType } from '@/utils/format'

import { useRoute } from 'vue-router'
const route = useRoute()
const loading = ref(false)
const tasks = ref<RebalanceTask[]>([])
const total = ref(0)
const query = reactive({ pageNo: Number(route.query.pageNo) || 1, pageSize: 20, keyword: String(route.query.keyword || ''), taskStatus: String(route.query.taskStatus || '') })
function search() { query.pageNo = 1; loadTasks() }

const stats = computed(() => {
  const list = tasks.value
  return [
    { title: '任务总数', icon: 'list', value: total.value },
    { title: '本页审批中', icon: 'clock', value: list.filter((item) => ['SUBMITTED', 'UNDER_REVIEW', 'PENDING_APPROVAL'].includes(String(item.taskStatus || item.status))).length },
    { title: '本页执行中', icon: 'play', value: list.filter((item) => ['ORDER_GENERATED', 'EXECUTING'].includes(String(item.taskStatus || item.status))).length },
    { title: '本页已完成', icon: 'done', value: list.filter((item) => String(item.taskStatus || item.status) === 'COMPLETED').length },
  ]
})

onMounted(loadTasks)

let listVersion = 0
async function loadTasks() {
  const version = ++listVersion
  loading.value = true
  try {
    const res = await getStrategyRebalanceTasks({ ...query })
    if (version !== listVersion) return
    tasks.value = res.data.records || []
    total.value = res.data.total || 0
  } catch {
    if (version === listVersion) { tasks.value = []; total.value = 0 }
  } finally {
    if (version === listVersion) loading.value = false
  }
}
</script>

<style scoped>
.task-page {
  display: grid;
  gap: 16px;
  min-width: 0;
  grid-template-columns: minmax(0, 1fr);
}

.metric-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.filter-row {
  display: flex;
  gap: 12px;
  margin-bottom: 12px;
  flex-wrap: wrap;
}
@media (max-width: 920px) {
  .metric-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
</style>
