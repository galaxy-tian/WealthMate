<template>
  <div class="strategy-list-page" v-loading="loading">
    <el-card class="operation-card strategy-toolbar" shadow="never">
      <div class="strategy-toolbar__title">
        <h2>策略列表</h2>
      </div>
      <div class="strategy-toolbar__actions">
        <el-button @click="$router.push('/operation/handoff')">投研交接</el-button>
        <el-button type="primary" :icon="Plus" @click="$router.push('/operation/strategies/create')">创建策略</el-button>
      </div>
    </el-card>

    <div class="strategy-stats">
      <OperationMetricCard v-for="item in stats" :key="item.title" v-bind="item" />
    </div>

    <el-card class="operation-card" shadow="never">
      <div class="strategy-filter">
        <el-input v-model="query.keyword" clearable placeholder="搜索策略名称 / 代码" @keyup.enter="query.pageNo=1; loadStrategies()" />
        <el-select v-model="query.strategyType" clearable placeholder="策略类型">
          <el-option label="大类资产配置策略" value="ASSET_ALLOCATION" />
          <el-option label="基金中基金策略" value="FOF" />
        </el-select>
        <el-select v-model="query.riskLevel" clearable placeholder="风险等级">
          <el-option v-for="item in riskOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-select v-model="query.status" clearable placeholder="状态">
          <el-option label="草稿" value="DRAFT" />
          <el-option label="已启用" value="ACTIVE" />
          <el-option label="已停用" value="INACTIVE" />
          <el-option label="已归档" value="ARCHIVED" />
        </el-select>
        <el-input v-model="query.creator" clearable placeholder="创建人" @keyup.enter="query.pageNo=1; loadStrategies()" />
        <el-button type="primary" @click="query.pageNo=1; loadStrategies()">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </div>

      <el-table :data="strategies" stripe>
        <el-table-column label="策略代码" prop="strategyCode" width="130" />
        <el-table-column label="策略名称" min-width="220">
          <template #default="{ row }">
            <strong>{{ cleanText(row.strategyName) || '-' }}</strong>
            <p class="muted">{{ cleanText(row.investmentObjective) || cleanText(row.description) || '长期配置管理' }}</p>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="150">
          <template #default="{ row }">{{ strategyTypeText(row.strategyType) }}</template>
        </el-table-column>
        <el-table-column label="风险等级" width="110">
          <template #default="{ row }"><el-tag :type="riskType(row.riskLevel)" effect="light">{{ riskText(row.riskLevel) }}</el-tag></template>
        </el-table-column>
        <el-table-column label="目标收益" width="110">
          <template #default="{ row }">{{ formatPercent(normalizeRatio(row.targetReturn)) }}</template>
        </el-table-column>
        <el-table-column label="成分基金" width="100">
          <template #default="{ row }">{{ row.fundCount || 0 }} 只</template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="strategyStatusType(row.status)" effect="light">{{ strategyStatusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="版本" width="90">
          <template #default="{ row }">第 {{ row.version || 1 }} 版</template>
        </el-table-column>
        <el-table-column label="创建人" width="120">
          <template #default="{ row }">{{ cleanText(row.creatorName) || '-' }}</template>
        </el-table-column>
        <el-table-column label="更新时间" width="150">
          <template #default="{ row }">{{ formatDateTimeMinute(row.updatedAt || row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="320" fixed="right" class-name="strategy-actions-column">
          <template #default="{ row }">
            <div class="table-actions strategy-row-actions">
              <el-button link type="primary" :icon="View" @click="$router.push(`/operation/strategies/${row.strategyId}`)">详情</el-button>
              <el-button link type="primary" :icon="EditPen" @click="$router.push(`/operation/strategies/${row.strategyId}/edit`)">编辑</el-button>
              <el-button link type="primary" :icon="Tickets" @click="$router.push(`/operation/strategies/${row.strategyId}/funds`)">成分基金</el-button>
              <el-button
                link
                :type="row.status === 'ACTIVE' ? 'warning' : 'success'"
                :disabled="row.status === 'ARCHIVED'"
                @click="toggleStatus(row)"
              >
                {{ row.status === 'ACTIVE' ? '停用' : '启用' }}
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
      <EmptyState v-if="!loading && strategies.length === 0" description="暂无策略数据" />

      <div class="strategy-pagination">
        <el-pagination
          v-model:current-page="query.pageNo"
          v-model:page-size="query.pageSize"
          layout="total, sizes, prev, pager, next"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          @current-change="loadStrategies"
          @size-change="loadStrategies"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { EditPen, Plus, RefreshRight, Tickets, View } from '@element-plus/icons-vue'
import EmptyState from '@/components/common/EmptyState.vue'
import { getStrategies, updateStrategyStatus } from '@/api/strategy'
import type { Strategy, StrategyQuery } from '@/types/operation'
import { cleanText, filterDisplayRecords, formatDateTimeMinute, formatPercent, normalizeRatio, riskText, riskType, strategyStatusText, strategyStatusType, strategyTypeText } from '@/utils/format'

const loading = ref(false)
const strategies = ref<Strategy[]>([])
const total = ref(0)

const query = reactive<StrategyQuery>({
  pageNo: 1,
  pageSize: 10,
  keyword: '',
  strategyType: '',
  riskLevel: '',
  status: '',
  creator: '',
})

const riskOptions = [
  { label: '低风险', value: 'LOW' },
  { label: '中低风险', value: 'MEDIUM_LOW' },
  { label: '中风险', value: 'MEDIUM' },
  { label: '中高风险', value: 'MEDIUM_HIGH' },
  { label: '高风险', value: 'HIGH' },
]

const stats = computed(() => {
  const records = strategies.value
  return [
    { title: '当前页策略', icon: 'list', value: records.length },
    { title: '已启用', icon: 'done', value: records.filter((item) => item.status === 'ACTIVE').length },
    { title: '大类资产配置', icon: 'pie', value: records.filter((item) => item.strategyType === 'ASSET_ALLOCATION').length },
    { title: '基金中基金', icon: 'bars', value: records.filter((item) => item.strategyType === 'FOF').length },
  ]
})

function buildParams() {
  return Object.fromEntries(
    Object.entries(query).filter(([, value]) => value !== '' && value !== null && value !== undefined),
  ) as StrategyQuery
}

async function loadStrategies() {
  loading.value = true
  try {
    const res = await getStrategies(buildParams())
    strategies.value = filterDisplayRecords(res.data?.records || [], ['strategyCode', 'strategyName', 'description'])
    total.value = res.data?.total || strategies.value.length
  } finally {
    loading.value = false
  }
}

function resetQuery() {
  query.pageNo = 1
  query.pageSize = 10
  query.keyword = ''
  query.strategyType = ''
  query.riskLevel = ''
  query.status = ''
  query.creator = ''
  loadStrategies()
}

async function toggleStatus(row: Strategy) {
  const nextStatus = row.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE'
  await updateStrategyStatus(row.strategyId, nextStatus, '运营端策略状态调整')
  ElMessage.success(nextStatus === 'ACTIVE' ? '策略已启用' : '策略已停用')
  await loadStrategies()
}

onMounted(loadStrategies)
</script>

<style scoped>
.strategy-list-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.strategy-toolbar :deep(.el-card__body),
.strategy-toolbar__actions,
.strategy-filter {
  display: flex;
  align-items: center;
  gap: 12px;
}

.strategy-toolbar :deep(.el-card__body) {
  justify-content: space-between;
}

.strategy-toolbar__title h2 {
  margin: 0;
  color: #10243e;
  font-size: 22px;
}

.muted {
  margin: 4px 0 0;
  color: #64748b;
  font-size: 12px;
}

.strategy-stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.strategy-filter {
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.strategy-filter .el-input,
.strategy-filter .el-select {
  width: auto;
  flex: 1 1 132px;
}

.strategy-filter :deep(.el-input:first-child) { flex-basis: 224px; }
.strategy-filter :deep(.el-button + .el-button) { margin-left: 0; }

.strategy-pagination {
  display: flex;
  overflow-x: auto;
  justify-content: safe flex-end;
  margin-top: 16px;
}

.strategy-row-actions {
  gap: 12px;
}

@media (max-width: 1080px) {
  .strategy-stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .strategy-toolbar :deep(.el-card__body) {
    align-items: stretch;
    flex-direction: column;
  }
}
</style>
