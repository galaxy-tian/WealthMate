<template>
  <div class="operation-page" v-loading="loading">
    <el-row :gutter="14" class="operation-row">
      <el-col v-for="card in metricCards" :key="card.title" :xl="4" :lg="8" :md="8" :sm="12" :xs="24">
        <OperationMetricCard v-bind="card" />
      </el-col>
    </el-row>

    <SearchPanel
      :model="filters"
      label-width="104px"
      :loading="loading"
      @search="filters.pageNo=1;loadTasks()"
      @reset="resetFilters"
    >
      <template #extra><SourceTag source="/api/rebalance-tasks" /></template>
      <div class="rebalance-approval-filter-grid">
        <el-form-item label="组合产品">
          <el-input v-model="filters.productIdText" placeholder="产品内部编号" clearable />
        </el-form-item>
        <el-form-item label="策略名称">
          <el-input v-model="filters.strategyName" placeholder="按策略名称筛选" clearable />
        </el-form-item>
        <el-form-item label="任务编号">
          <el-input v-model="filters.taskNo" clearable placeholder="请输入任务编号" />
        </el-form-item>
        <el-form-item label="审批状态">
          <el-select v-model="filters.approvalStatus" clearable placeholder="全部">
            <el-option v-for="item in approvalStatusOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="执行状态">
          <el-select v-model="filters.executionStatus" clearable placeholder="全部">
            <el-option v-for="item in executionStatusOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
      </div>
      <template #actions>
        <div class="operation-filter-actions">
          <el-button :icon="RefreshRight" @click="resetFilters">重置</el-button>
          <el-button type="primary" :icon="Search" @click="filters.pageNo=1;loadTasks()">查询</el-button>
          <el-button
            :disabled="!selectedRows.length || !selectedRows.every(isApprovalStatus) || !can(PERMISSIONS.REBALANCE_APPROVE)"
            :title="approvalActionTitle(PERMISSIONS.REBALANCE_APPROVE)"
            @click="openBatchApproval('APPROVE')"
          >
            批量审批
          </el-button>
          <el-button
            type="danger"
            plain
            :disabled="!selectedRows.length || !selectedRows.every(isApprovalStatus) || !can(PERMISSIONS.REBALANCE_REJECT)"
            :title="approvalActionTitle(PERMISSIONS.REBALANCE_REJECT)"
            @click="openBatchApproval('REJECT')"
          >
            批量驳回
          </el-button>
        </div>
      </template>
    </SearchPanel>

    <DataTable
      v-model:page-no="filters.pageNo"
      v-model:page-size="filters.pageSize"
      :rows="tasks"
      :total="total"
      row-key="taskId"
      :loading="loading"
      @selection-change="selectedRows = $event"
      @update:page-no="loadTasks"
      @update:page-size="loadTasks"
    >
      <template #header>
        <div class="operation-card-header">
          <div>
            <div class="operation-card-title">调仓任务列表</div>
          </div>
          <div class="operation-actions">
            <el-button :loading="exporting" :disabled="loading || !total" @click="exportTasks">{{ selectedRows.length ? '导出所选' : '导出筛选结果' }}</el-button>
          </div>
        </div>
      </template>
      <el-table-column type="selection" width="44" />
      <el-table-column label="任务编号" prop="taskNo" min-width="170" show-overflow-tooltip />
      <el-table-column label="组合产品" min-width="170">
        <template #default="{ row }">
          <strong>{{ rebalanceProductNameText(row) }}</strong>
          <p class="operation-muted">{{ rebalanceProductMetaText(row) }}</p>
        </template>
      </el-table-column>
      <el-table-column label="触发原因" min-width="190" show-overflow-tooltip>
        <template #default="{ row }">{{ rebalanceReasonText(row.triggerReason) }}</template>
      </el-table-column>
      <el-table-column label="风险等级" width="112">
        <template #default="{ row }">
          <el-tag :type="riskTag(row)" effect="light">{{ riskText(row) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="任务时间" width="132">
        <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="审批状态" width="120">
        <template #default="{ row }">
          <el-tag :type="approvalStatusTag(row)" effect="light">{{ approvalStatusText(row) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="执行状态" width="140">
        <template #default="{ row }">
          <el-tag :type="executionStatusTag(row)" effect="light">{{ executionStatusText(row) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <div class="table-actions">
            <el-button link type="primary" @click="openDetail(row)">查看</el-button>
            <el-button v-if="approvalStatusCode(row)==='APPROVED'" link type="primary"
              @click="router.push('/operation/rebalance/'+row.taskId)">
              {{ ['WAIT_GENERATE','WAIT_CONFIRM','CONFIRMED'].includes(executionStatusCode(row)) ? '核对制单' : '查看执行' }}
            </el-button>
            <el-button
              link
              type="primary"
              :disabled="!isApprovalStatus(row) || !can(PERMISSIONS.REBALANCE_APPROVE)"
              :title="approvalActionTitle(PERMISSIONS.REBALANCE_APPROVE, row)"
              @click="openApprovalDialog(row, 'APPROVE')"
            >
              审批
            </el-button>
            <el-button
              link
              type="danger"
              :disabled="!isApprovalStatus(row) || !can(PERMISSIONS.REBALANCE_REJECT)"
              :title="approvalActionTitle(PERMISSIONS.REBALANCE_REJECT, row)"
              @click="openApprovalDialog(row, 'REJECT')"
            >
              驳回
            </el-button>
          </div>
        </template>
      </el-table-column>
    </DataTable>

    <el-drawer
      v-model="detailDrawerVisible"
      class="rebalance-detail-drawer"
      size="78%"
      destroy-on-close
    >
      <template #header>
        <div class="drawer-title">
          <div>
            <div class="operation-card-title">调仓任务详情</div>
            <div class="operation-card-subtitle">
              {{ selectedTask ? `${selectedTask.taskNo || '-'} · ${rebalanceProductNameText(selectedTask)}` : '调仓任务详情' }}
            </div>
          </div>
          <div v-if="selectedTask" class="drawer-title__tags">
            <el-tag :type="approvalStatusTag(selectedTask)" effect="light">{{ approvalStatusText(selectedTask) }}</el-tag>
            <el-tag :type="executionStatusTag(selectedTask)" effect="light">{{ executionStatusText(selectedTask) }}</el-tag>
          </div>
        </div>
      </template>

      <div class="drawer-body" v-loading="detailLoading">
        <el-alert v-if="selectedTask && approvalStatusCode(selectedTask)==='APPROVED' && !orderRows.length"
          type="info" :closable="false" title="审批通过后，请先核对账户和金额，手动生成交易单。">
          <el-button link type="primary" @click="router.push('/operation/rebalance/'+selectedTask.taskId)">前往核对制单</el-button>
        </el-alert>
        <EmptyState v-if="!selectedTask" description="暂无调仓任务详情" />
        <template v-else>
          <div class="detail-summary-grid">
            <OperationMetricCard compact icon="list" title="涉及账户" :value="accountRows.length" />
            <OperationMetricCard compact icon="chart" title="预计买入" :value="formatCurrency(selectedTask.estimatedBuyAmount)" />
            <OperationMetricCard compact icon="down" title="预计卖出" :value="formatCurrency(selectedTask.estimatedSellAmount)" />
            <OperationMetricCard compact icon="coins" title="预计费用" :value="formatCurrency(selectedTask.estimatedFee)" />
          </div>

          <el-card class="operation-card drawer-section" shadow="never">
            <template #header><div class="operation-card-title">任务摘要</div></template>
            <el-descriptions class="operation-record" :column="2" :label-width="104" border>
              <el-descriptions-item label="任务号">{{ selectedTask.taskNo || '-' }}</el-descriptions-item>
              <el-descriptions-item label="组合产品">{{ rebalanceProductNameText(selectedTask) }}</el-descriptions-item>
              <el-descriptions-item label="产品编号">{{ selectedTask.productCode || selectedTask.productId || '-' }}</el-descriptions-item>
              <el-descriptions-item label="风险等级">{{ riskText(selectedTask) }}</el-descriptions-item>
              <el-descriptions-item label="审批状态">{{ approvalStatusText(selectedTask) }}</el-descriptions-item>
              <el-descriptions-item label="执行状态">{{ executionStatusText(selectedTask) }}</el-descriptions-item>
              <el-descriptions-item label="任务来源">{{ sourceTypeText(selectedTask.sourceType) }}</el-descriptions-item>
              <el-descriptions-item label="发起人">{{ selectedTask.operatorName || '-' }}</el-descriptions-item>
              <el-descriptions-item label="任务时间">{{ formatDateTimeMinute(selectedTask.createdAt) }}</el-descriptions-item>
              <el-descriptions-item label="总资产">{{ formatCurrency(selectedTask.totalAsset) }}</el-descriptions-item>
              <el-descriptions-item label="客户 / 账户" :span="2">
                <div v-if="accountRows.length" class="summary-accounts">
                  <span v-for="account in accountRows" :key="account.wealthAccountId || account.accountNo">
                    {{ account.customerName || account.customerNo || '客户' }} / {{ account.accountNo || account.wealthAccountId || '账户' }}
                  </span>
                </div>
                <template v-else>—</template>
              </el-descriptions-item>
              <el-descriptions-item label="偏离原因" :span="2">{{ rebalanceReasonText(selectedTask.triggerReason) }}</el-descriptions-item>
            </el-descriptions>
          </el-card>

          <el-card class="operation-card drawer-section" shadow="never">
            <template #header><div class="operation-card-title">账户当前持仓与目标权重</div></template>
            <el-table :data="detailItems" stripe>
              <el-table-column label="基金" min-width="180">
                <template #default="{ row }">
                  <strong>{{ row.fundName || row.fundCode || row.fundId || '-' }}</strong>
                  <p class="operation-muted">{{ row.fundCode || '-' }}</p>
                </template>
              </el-table-column>
              <el-table-column label="当前权重" width="110">
                <template #default="{ row }">{{ formatWeight(row.currentWeight ?? row.oldWeight ?? row.beforeWeight) }}</template>
              </el-table-column>
              <el-table-column label="目标权重" width="110">
                <template #default="{ row }">{{ formatWeight(row.targetWeight ?? row.newWeight ?? row.afterWeight) }}</template>
              </el-table-column>
              <el-table-column label="差额（百分点）" width="135">
                <template #default="{ row }">
                  <strong :class="deviationClass(row)">{{ formatDeviation(row.diffWeight) }}</strong>
                </template>
              </el-table-column>
              <el-table-column label="方向" width="96">
                <template #default="{ row }">
                  <el-tag :type="directionTag(row)" effect="light">{{ directionText(row) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="预计金额" width="130" align="right">
                <template #default="{ row }">{{ formatCurrency(row.adjustmentAmount ?? row.estimateAmount ?? row.amount) }}</template>
              </el-table-column>
              <el-table-column label="偏离原因" min-width="190" show-overflow-tooltip>
                <template #default="{ row }">{{ cleanDetailText(row.reason) || '账户持仓与目标权重存在偏离' }}</template>
              </el-table-column>
            </el-table>
            <EmptyState v-if="detailItems.length === 0" description="暂无调仓明细" />
          </el-card>

          <AccountScreeningPanel v-if="selectedTask.accountScreening" :key="selectedTask.taskId" :screening="selectedTask.accountScreening" />
          <div class="drawer-grid">
            <el-card class="operation-card drawer-section" shadow="never">
              <template #header><div class="operation-card-title">关联账户</div></template>
              <el-table :data="accountRows" stripe>
                <el-table-column label="客户" min-width="110">
                  <template #default="{ row }">{{ row.customerName || row.customerNo || '-' }}</template>
                </el-table-column>
                <el-table-column label="财富账户" min-width="150">
                  <template #default="{ row }">{{ row.accountNo || row.wealthAccountId || '-' }}</template>
                </el-table-column>
                <el-table-column label="状态" width="110">
                  <template #default="{ row }">{{ accountMatchStatusText(row.status) }}</template>
                </el-table-column>
              </el-table>
              <EmptyState v-if="accountRows.length === 0" description="暂无关联账户" />
            </el-card>

            <el-card class="operation-card drawer-section" shadow="never">
              <template #header><div class="operation-card-title">关联账户调仓记录</div></template>
              <el-table :data="accountRebalanceRows" stripe>
                <el-table-column label="调仓编号" min-width="150" prop="rebalanceNo" show-overflow-tooltip />
                <el-table-column label="客户 / 账户" min-width="150">
                  <template #default="{ row }">{{ row.customerName || '-' }} / {{ row.accountNo || '-' }}</template>
                </el-table-column>
                <el-table-column label="最大偏离" width="110">
                  <template #default="{ row }">{{ formatDeviation(row.maxDeviation) }}</template>
                </el-table-column>
                <el-table-column label="状态" width="110">
                  <template #default="{ row }">{{ accountRebalanceStatusText(row.status) }}</template>
                </el-table-column>
                <el-table-column label="操作" width="120" fixed="right">
                  <template #default="{ row }">
                    <el-button link type="primary" @click="goAccountRebalance(row)">继续调仓</el-button>
                  </template>
                </el-table-column>
              </el-table>
              <EmptyState v-if="accountRebalanceRows.length === 0" description="暂无关联账户调仓记录" />
            </el-card>
          </div>

          <el-card class="operation-card drawer-section" shadow="never">
            <template #header><div class="operation-card-title">关联交易订单</div></template>
            <el-table :data="orderRows" stripe>
              <el-table-column label="订单编号" prop="orderNo" min-width="160" show-overflow-tooltip />
              <el-table-column label="客户 / 账户" min-width="170">
                <template #default="{ row }">{{ row.customerName || '-' }} / {{ row.accountNo || '-' }}</template>
              </el-table-column>
              <el-table-column label="订单类型" width="120">
                <template #default="{ row }">{{ orderTypeText(row.orderType) }}</template>
              </el-table-column>
              <el-table-column label="状态" width="120">
                <template #default="{ row }">{{ businessEnumText(row.status, '-') }}</template>
              </el-table-column>
              <el-table-column label="创建时间" width="150">
                <template #default="{ row }">{{ formatDateTimeMinute(row.createdAt) }}</template>
              </el-table-column>
            </el-table>
            <EmptyState v-if="orderRows.length === 0" description="暂无关联交易订单" />
          </el-card>

          <el-card class="operation-card drawer-section" shadow="never">
            <template #header>
              <div class="operation-card-header">
                <div class="operation-card-title">审批日志</div>
                <SourceTag source="/api/rebalance-approvals" />
              </div>
            </template>
            <el-table :data="approvalLogs" stripe>
              <el-table-column label="审批编号" prop="approvalNo" min-width="160" show-overflow-tooltip />
              <el-table-column label="审批角色" width="110">
                <template #default="{ row }">{{ row.approvalRole || '-' }}</template>
              </el-table-column>
              <el-table-column label="审批结果" width="110">
                <template #default="{ row }">{{ approvalResultText(row.approvalResult || row.afterStatus) }}</template>
              </el-table-column>
              <el-table-column label="审批意见" min-width="220" show-overflow-tooltip>
                <template #default="{ row }">{{ row.approvalOpinion || '-' }}</template>
              </el-table-column>
              <el-table-column label="审批人" width="110">
                <template #default="{ row }">{{ row.approverName || '-' }}</template>
              </el-table-column>
              <el-table-column label="审批时间" width="150">
                <template #default="{ row }">{{ formatDateTimeMinute(row.approvalTime || row.createTime) }}</template>
              </el-table-column>
            </el-table>
            <EmptyState v-if="approvalLogs.length === 0" description="暂无审批日志" />
          </el-card>

          <div class="drawer-actions">
            <el-button @click="detailDrawerVisible = false">关闭</el-button>
            <el-button
              type="danger"
              plain
              :disabled="!isApprovalStatus(selectedTask) || !can(PERMISSIONS.REBALANCE_REJECT)"
              :title="approvalActionTitle(PERMISSIONS.REBALANCE_REJECT, selectedTask)"
              @click="openApprovalDialog(selectedTask, 'REJECT')"
            >
              驳回
            </el-button>
            <el-button
              type="primary"
              :disabled="!isApprovalStatus(selectedTask) || !can(PERMISSIONS.REBALANCE_APPROVE)"
              :title="approvalActionTitle(PERMISSIONS.REBALANCE_APPROVE, selectedTask)"
              @click="openApprovalDialog(selectedTask, 'APPROVE')"
            >
              审批
            </el-button>
          </div>
        </template>
      </div>
    </el-drawer>

    <el-dialog v-model="approvalDialogVisible" title="调仓审批确认" width="720px" destroy-on-close
      :close-on-click-modal="!actionLoading" :close-on-press-escape="!actionLoading" :show-close="!actionLoading">
      <div v-if="approvalTargets.length" class="approval-dialog-body">
        <el-alert
          :type="approvalDecision === 'APPROVE' ? 'success' : 'warning'"
          :closable="false"
          show-icon
          :title="approvalTargets.length === 1 ? '请确认审批结论并填写审批意见' : `将对 ${approvalTargets.length} 条待审批任务提交同一审批意见`"
        />
        <el-descriptions :column="2" border>
          <el-descriptions-item label="任务号">{{ approvalTargets[0].taskNo || '-' }}</el-descriptions-item>
          <el-descriptions-item label="组合产品">{{ rebalanceProductNameText(approvalTargets[0]) }}</el-descriptions-item>
          <el-descriptions-item label="审批状态">{{ approvalStatusText(approvalTargets[0]) }}</el-descriptions-item>
          <el-descriptions-item label="执行状态">{{ executionStatusText(approvalTargets[0]) }}</el-descriptions-item>
          <el-descriptions-item label="触发原因" :span="2">{{ rebalanceReasonText(approvalTargets[0].triggerReason) }}</el-descriptions-item>
        </el-descriptions>
        <div v-for="task in approvalTargets" :key="task.taskId">
          <strong>{{ task.taskNo }} · 送审版本 {{ task.revision ? 'V'+task.revision : '未登记，请重新发起' }} · {{task.operatorName}}</strong>
          <el-table :data="task.details" max-height="240" stripe>
            <el-table-column prop="fundName" label="基金" min-width="150" />
            <el-table-column label="原权重"><template #default="{row}">{{formatWeight(row.oldWeight)}}</template></el-table-column>
            <el-table-column label="目标"><template #default="{row}">{{formatWeight(row.newWeight)}}</template></el-table-column>
            <el-table-column label="方向"><template #default="{row}">{{directionText(row)}}</template></el-table-column>
            <el-table-column label="预计金额（元）" width="138" align="right"><template #default="{row}">{{formatCurrency(row.estimateAmount)}}</template></el-table-column>
          </el-table>
        </div>
        <el-form class="approval-form" label-width="88px" :disabled="actionLoading">
          <el-form-item label="审批结论" required>
            <el-radio-group v-model="approvalDecision">
              <el-radio-button label="APPROVE">通过</el-radio-button>
              <el-radio-button label="REJECT">驳回</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="审批意见" required>
            <el-input
              v-model="approvalOpinion"
              type="textarea"
              :rows="4"
              maxlength="200"
              show-word-limit
              placeholder="请输入审批意见或驳回原因"
            />
          </el-form-item>
        </el-form>
      </div>
      <template #footer>
        <el-button :disabled="actionLoading" @click="approvalDialogVisible = false">取消</el-button>
        <el-button
          :type="approvalDecision === 'APPROVE' ? 'primary' : 'danger'"
          :loading="actionLoading"
          @click="submitApproval"
        >
          {{ approvalDecision === 'APPROVE' ? '通过审批' : '确认驳回' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { operationCsv } from '@/utils/operationCsv' 
import { computed, onMounted, onScopeDispose, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { collectPages } from '@/utils/searchPages'
import { Check, Clock, Finished, RefreshRight, Search, Setting, Warning } from '@element-plus/icons-vue'
import EmptyState from '@/components/common/EmptyState.vue'
import AccountScreeningPanel from './AccountScreeningPanel.vue'
import SourceTag from '@/components/common/SourceTag.vue'
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import SearchPanel from '@/components/form/SearchPanel.vue'
import DataTable from '@/components/table/DataTable.vue'
import { PERMISSIONS, NO_PERMISSION_TIP } from '@/constants/permissions'
import { useUserStore } from '@/stores/user'
import {
  approveRebalanceTask,
  getRebalanceApprovalLogs,
  getRebalanceTaskDetail,
  getRebalanceTaskDiff,
  getRebalanceTasks,
  getRebalanceTaskTradeOrders,
  rejectRebalanceTask,
} from '@/api/rebalance'
import {
  formatDecimal,
  businessEnumText,
  cleanText,
  formatDate,
  formatDateTimeMinute,
  formatMoney,
  normalizeRatio,
  orderTypeText,
  rebalanceDirectionText,
  rebalanceProductMetaText,
  rebalanceProductNameText,
  rebalanceReasonText,
  toNumber,
} from '@/utils/format'
import type {
  AccountRebalance,
  RebalanceApprovalLog,
  RebalanceTask,
  RebalanceTaskDetail,
  RebalanceTaskDiff,
  RebalanceTaskItem,
} from '@/types/operation'
import type { TradeOrderListItem } from '@/types/trade'

type ApprovalDecision = 'APPROVE' | 'REJECT'
type TaskState = Pick<RebalanceTask, 'status' | 'taskStatus' | 'approvalStatus' | 'executionStatus'>
type TagType = 'primary' | 'success' | 'warning' | 'danger' | 'info'

const loading = ref(false)
const detailLoading = ref(false)
const actionLoading = ref(false)
const detailDrawerVisible = ref(false)
const approvalDialogVisible = ref(false)
const user = useUserStore()
function can(code: string) {
  return [PERMISSIONS.REBALANCE_APPROVE, PERMISSIONS.REBALANCE_REJECT].some(p=>p===code) &&
    user.roles.some(role => ['ADMIN','SUPER_ADMIN','RISK_OPERATOR','OPERATION_ADMIN'].includes(role.toUpperCase().replace(/^ROLE_/,'')))
}
const router = useRouter()

const tasks = ref<RebalanceTask[]>([])
const total = ref(0)
const selectedRows = ref<RebalanceTask[]>([])
const selectedTask = ref<RebalanceTaskDetail | null>(null)
const taskDiff = ref<RebalanceTaskDiff | null>(null)
const approvalLogs = ref<RebalanceApprovalLog[]>([])
const detailOrders = ref<TradeOrderListItem[]>([])
const approvalTargets = ref<RebalanceTaskDetail[]>([])
let listVersion = 0, drawerVersion = 0, dialogVersion = 0
onScopeDispose(() => { ++listVersion; ++drawerVersion; ++dialogVersion })
const approvalDecision = ref<ApprovalDecision>('APPROVE')
const approvalOpinion = ref('')

const filters = reactive({
  productIdText: '',
  strategyName: '',
  taskNo: String(useRoute().query.taskNo || ''),
  approvalStatus: '',
  executionStatus: '',
  pageNo: 1,
  pageSize: 10,
})

const approvalStatusOptions = [
  { label: '待审批', value: 'PENDING_APPROVAL' },
  { label: '已通过', value: 'APPROVED' },
  { label: '已驳回', value: 'REJECTED' },
  { label: '已取消', value: 'CANCELLED' },
]

const executionStatusOptions = [
  { label: '待确认', value: 'WAIT_CONFIRM' },
  { label: '已确认', value: 'CONFIRMED' },
  { label: '待生成交易', value: 'WAIT_GENERATE' },
  { label: '已生成交易单', value: 'ORDER_GENERATED' },
  { label: '执行中', value: 'RUNNING' },
  { label: '已完成', value: 'COMPLETED' },
  { label: '已终止', value: 'TERMINATED' },
]

const pendingApprovalStatuses = new Set(['SUBMITTED', 'UNDER_REVIEW', 'PENDING_APPROVAL'])
const approvedStatuses = new Set(['APPROVED', 'ORDER_GENERATED', 'CONFIRMED', 'EXECUTING', 'RUNNING', 'COMPLETED'])
const runningStatuses = new Set(['RUNNING', 'EXECUTING'])
const completedStatuses = new Set(['COMPLETED'])
const rejectedStatuses = new Set(['REJECTED'])
const cancelledStatuses = new Set(['CANCELLED', 'CANCELED'])

const metricCards = computed(() => {
  const pending = tasks.value.filter((item) => approvalStatusCode(item) === 'PENDING_APPROVAL').length
  const approved = tasks.value.filter((item) => approvalStatusCode(item) === 'APPROVED').length
  const running = tasks.value.filter((item) => executionStatusCode(item) === 'RUNNING').length
  const completed = tasks.value.filter((item) => executionStatusCode(item) === 'COMPLETED').length
  const rejected = tasks.value.filter((item) => approvalStatusCode(item) === 'REJECTED').length
  const passRate = approved + rejected ? `${Math.round((approved / (approved + rejected)) * 100)}%` : '-'
  return [
    { title: '本页待审批', value: pending, icon: Clock },
    { title: '本页已通过', value: approved, icon: Check, iconColor: '#16a34a' },
    { title: '本页已驳回', value: rejected, icon: Warning, iconColor: '#f97316' },
    { title: '本页执行中', value: running, icon: RefreshRight, iconColor: '#5931b5' },
    { title: '本页已完成', value: completed, icon: Finished, iconColor: '#8b5cf6' },
    { title: '本页审批通过率', value: passRate, icon: Check, iconColor: '#0891b2' },
  ]
})

const accountRows = computed(() => selectedTask.value?.accounts || [])
const accountRebalanceRows = computed<AccountRebalance[]>(() => selectedTask.value?.accountRebalances || [])
const detailItems = computed<RebalanceTaskItem[]>(() => selectedTask.value?.details || taskDiff.value?.details || [])
const orderRows = computed<TradeOrderListItem[]>(() => detailOrders.value.length ? detailOrders.value : selectedTask.value?.orders || [])

const exporting = ref(false)
let appliedQuery: ReturnType<typeof taskQuery> | undefined
function taskQuery() {
  return {
    productIdText: filters.productIdText.trim() || undefined,
    taskNo: filters.taskNo.trim() || undefined,
    strategyName: filters.strategyName.trim() || undefined,
    approvalStatus: filters.approvalStatus || undefined,
    executionStatus: filters.executionStatus || undefined,
  }
}

async function exportTasks() {
  if(!appliedQuery || exporting.value || loading.value) return
  const query=appliedQuery
  const version=listVersion
  exporting.value=true
  try {
    const selected=selectedRows.value.slice()
    const rows=selected.length?selected:await collectPages(pageNo=>getRebalanceTasks({...query,pageNo,pageSize:100}))
    if(version!==listVersion || (!selected.length && rows.length!==total.value) || new Set(rows.map(t=>t.taskId)).size!==rows.length){
      return ElMessage.warning('列表已变化，请重新查询后导出')
    }
    operationCsv('调仓任务',['任务编号','组合产品','产品信息','触发原因','风险等级','任务时间','审批状态','执行状态'],
      rows.map(t=>[t.taskNo,rebalanceProductNameText(t),rebalanceProductMetaText(t),rebalanceReasonText(t.triggerReason),
        riskText(t),formatDateTimeMinute(t.createdAt),approvalStatusText(t),executionStatusText(t)]))
  } finally {
    exporting.value=false
  }
}

function requirePermission(code: string) {
  if (can(code)) return true
  ElMessage.warning(NO_PERMISSION_TIP)
  return false
}

function rawApprovalStatus(task?: TaskState | null) {
  return String(task?.approvalStatus || task?.taskStatus || task?.status || '').toUpperCase()
}

function rawExecutionStatus(task?: TaskState | null) {
  return String(task?.executionStatus || task?.status || task?.taskStatus || '').toUpperCase()
}

function approvalStatusCode(task?: TaskState | null) {
  const status = rawApprovalStatus(task)
  if (pendingApprovalStatuses.has(status)) return 'PENDING_APPROVAL'
  if (approvedStatuses.has(status)) return 'APPROVED'
  if (rejectedStatuses.has(status)) return 'REJECTED'
  if (cancelledStatuses.has(status)) return 'CANCELLED'
  return status || 'UNKNOWN'
}

function approvalStatusText(task?: TaskState | null) {
  const map: Record<string, string> = {
      CREATED: '未提交', PENDING: '未提交', DRAFT: '未提交',
    PENDING_APPROVAL: '待审批',
    APPROVED: '已通过',
    REJECTED: '已驳回',
    CANCELLED: '已取消',
    UNKNOWN: '未知',
  }
  return map[approvalStatusCode(task)] || '未知'
}

function approvalStatusTag(task?: TaskState | null): TagType {
  const status = approvalStatusCode(task)
  if (status === 'APPROVED') return 'success'
  if (status === 'PENDING_APPROVAL') return 'warning'
  if (status === 'REJECTED' || status === 'CANCELLED') return 'danger'
  return 'info'
}

function executionStatusCode(task?: TaskState | null) {
  const status = rawExecutionStatus(task)
  if (runningStatuses.has(status)) return 'RUNNING'
  if (completedStatuses.has(status)) return 'COMPLETED'
  if (status === 'ORDER_GENERATED') return 'ORDER_GENERATED'
  if (status === 'CONFIRMED') return 'CONFIRMED'
  if (status === 'APPROVED') return 'WAIT_GENERATE'
  if (rejectedStatuses.has(status) || cancelledStatuses.has(status) || status === 'TERMINATED') return 'TERMINATED'
  if (pendingApprovalStatuses.has(status) || ['DRAFT', 'PENDING', 'CREATED'].includes(status)) return 'WAIT_CONFIRM'
  return status || 'UNKNOWN'
}

function executionStatusText(task?: TaskState | null) {
  const map: Record<string, string> = {
    WAIT_CONFIRM: '待确认',
    CONFIRMED: '已确认待制单',
    WAIT_GENERATE: '待手动制单',
    ORDER_GENERATED: '已生成交易单',
    RUNNING: '执行中',
    COMPLETED: '已完成',
    TERMINATED: '已终止',
    PARTIAL_COMPLETED: '部分完成',
    FAILED: '执行失败',
    UNKNOWN: '未知',
  }
  return map[executionStatusCode(task)] || '未知'
}

function executionStatusTag(task?: TaskState | null): TagType {
  const status = executionStatusCode(task)
  if (status === 'COMPLETED' || status === 'CONFIRMED') return 'success'
  if (status === 'RUNNING' || status === 'ORDER_GENERATED') return 'primary'
  if (status === 'WAIT_CONFIRM' || status === 'WAIT_GENERATE') return 'warning'
  if (status === 'TERMINATED') return 'danger'
  return 'info'
}

function isApprovalStatus(task?: TaskState | null) {
  return approvalStatusCode(task) === 'PENDING_APPROVAL'
}

function approvalActionTitle(code: string, task?: TaskState | null) {
  if (!can(code)) return NO_PERMISSION_TIP
  if (task && !isApprovalStatus(task)) return '仅待审批调仓任务可操作'
  if (!task && selectedRows.value.length && !selectedRows.value.every(isApprovalStatus)) return '仅待审批调仓任务可批量操作'
  return ''
}

function riskText(row: RebalanceTask) {
  return row.riskLevel ? businessEnumText(row.riskLevel, '未评级') : '未评级'
}

function riskTag(row: RebalanceTask): TagType {
  const text = riskText(row)
  if (text.includes('高')) return 'danger'
  if (text.includes('中')) return 'warning'
  return 'success'
}

function sourceTypeText(value?: string | null) {
  const map: Record<string, string> = {
    ACCOUNT_DEVIATION: '账户偏离分析',
    ACCOUNT_REBALANCE: '账户调仓发起',
    PRODUCT_REBALANCE: '产品主动调仓',
    STRATEGY_REBALANCE: '策略再平衡',
    MANUAL: '人工发起',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

function formatCurrency(value?: number | string | null) {
  const text = formatMoney(value)
  return text === '-' ? '-' : `¥ ${text}`
}

function formatWeight(value?: number | string | null) {
  if (value === null || value === undefined || value === '') return '-'
  return `${formatDecimal(normalizeRatio(value))}%`
}

function formatDeviation(value?: number | string | null) {
  if (value === null || value === undefined || value === '') return '-'
  const normalized = normalizeRatio(value)
  const sign = normalized > 0 ? '+' : ''
  return `${sign}${formatDecimal(normalized)}`
}

function deviationClass(row: RebalanceTaskItem) {
  const value = toNumber(row.diffWeight)
  if (value > 0) return 'operation-danger'
  if (value < 0) return 'operation-success'
  return ''
}

function directionText(row: RebalanceTaskItem) {
  return rebalanceDirectionText(row.adjustmentDirection || row.tradeDirection || row.direction)
}

function directionTag(row: RebalanceTaskItem): TagType {
  const direction = String(row.adjustmentDirection || row.tradeDirection || row.direction || '').toUpperCase()
  if (direction === 'BUY') return 'danger'
  if (direction === 'SELL') return 'success'
  return 'info'
}

function cleanDetailText(value?: string | null) {
  const source = String(value || '').trim()
  if (!source) return ''
  const normalized = source.toUpperCase()
  if (normalized.includes('ACCOUNT HOLDING DEVIATION GENERATED REBALANCE SUGGESTION')) {
    return '账户持仓与目标组合存在偏离，系统已根据目标权重生成调仓建议。'
  }
  return cleanText(source) || ''
}

function accountMatchStatusText(value?: string | null) {
  const map: Record<string, string> = {
    MATCHED: '已匹配',
    CONFIRMED: '已确认',
    TERMINATED: '已终止',
    PENDING: '待处理',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

function accountRebalanceStatusText(value?: string | null) {
  const map: Record<string, string> = {
    CREATED: '已创建',
    ANALYZED: '已完成偏离分析',
    VALIDATED: '校验通过',
    CONFIRMED: '已确认',
    ORDER_GENERATED: '已生成交易单',
    COMPLETED: '已完成',
    REJECTED: '已驳回',
    CANCELLED: '已取消',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

function goAccountRebalance(row: AccountRebalance) {
  if (row.accountRebalanceId) {
    router.push(`/operation/account-rebalance/${row.accountRebalanceId}`)
    return
  }
  if (row.rebalanceNo) {
    router.push({ path: '/operation/account-rebalance', query: { rebalanceNo: row.rebalanceNo } })
  }
}

function approvalResultText(value?: string | null) {
  const map: Record<string, string> = {
    APPROVED: '已通过',
    REJECTED: '已驳回',
    SUBMIT: '已提交',
      CREATED: '未提交', PENDING: '未提交', DRAFT: '未提交',
    PENDING_APPROVAL: '待审批',
  }
  if (!value) return '-'
  return map[String(value).toUpperCase()] || businessEnumText(value, '-')
}

function resetFilters() {
  filters.productIdText = ''
  filters.strategyName = ''
  filters.taskNo = ''
  filters.approvalStatus = ''
  filters.executionStatus = ''
  filters.pageNo = 1
  loadTasks()
}

async function openDetail(row: RebalanceTask) {
  await loadTaskContext(row, true)
}

async function loadTaskContext(row: RebalanceTask, showDrawer: boolean) {
  if (!row.taskId) {
    ElMessage.warning('当前调仓任务缺少任务内部编号，无法打开详情')
    return
  }
  const version = ++drawerVersion
  ++dialogVersion
  selectedTask.value = null
  taskDiff.value = null
  approvalLogs.value = []
  detailOrders.value = []
  detailLoading.value = true
  if (showDrawer) {
    detailDrawerVisible.value = true
  }
  try {
    const [detailRes, diffRes, logRes, orderRes] = await Promise.all([
      getRebalanceTaskDetail(row.taskId),
      getRebalanceTaskDiff(row.taskId).catch(() => null),
      getRebalanceApprovalLogs({ taskId: row.taskId, pageNo: 1, pageSize: 20 }).catch(() => null),
      getRebalanceTaskTradeOrders(row.taskId).catch(() => null),
    ])
    if (version !== drawerVersion) return
    const detail = detailRes.data
    selectedTask.value = detail
    taskDiff.value = diffRes?.data || null
    approvalLogs.value = logRes?.data?.records || []
    detailOrders.value = orderRes?.data || detail.orders || []
  } catch (error) {
    if (version !== drawerVersion) return
    ElMessage.error('调仓任务详情加载失败，请稍后重试')
    if (showDrawer) {
      detailDrawerVisible.value = false
    }
  } finally {
    if (version === drawerVersion) detailLoading.value = false
  }
}

async function openApprovalDialog(row: RebalanceTask, decision: ApprovalDecision) {
  if (!isApprovalStatus(row)) {
    ElMessage.warning('已通过、已驳回、已取消或已终止任务不能再次审批')
    return
  }
  const permission = decision === 'APPROVE' ? PERMISSIONS.REBALANCE_APPROVE : PERMISSIONS.REBALANCE_REJECT
  if (!requirePermission(permission)) return
  await prepareReview([row], decision)
}

async function openBatchApproval(decision: ApprovalDecision) {
  if (!selectedRows.value.length) {
    ElMessage.warning('请先选择待审批调仓任务')
    return
  }
  if (!selectedRows.value.every(isApprovalStatus)) {
    ElMessage.warning('仅待审批调仓任务可批量审批')
    return
  }
  const permission = decision === 'APPROVE' ? PERMISSIONS.REBALANCE_APPROVE : PERMISSIONS.REBALANCE_REJECT
  if (!requirePermission(permission)) return
  await prepareReview(selectedRows.value, decision)
}

async function prepareReview(rows: RebalanceTask[], decision: ApprovalDecision) {
  if (actionLoading.value || approvalDialogVisible.value) return
  const version = ++dialogVersion
  const targets = await Promise.all(rows.map(async row => (await getRebalanceTaskDetail(row.taskId)).data))
  if (version !== dialogVersion) return
  if (targets.some((task, i) => !isApprovalStatus(task) || task.taskId !== rows[i].taskId ||
      !task.revision || (rows[i].revision && rows[i].revision !== task.revision))) {
    ElMessage.warning('任务状态或送审版本已变化，或缺少送审记录。请刷新后核对任务。')
    return
  }
  approvalTargets.value = targets
  approvalDecision.value = decision
  approvalOpinion.value = ''
  approvalDialogVisible.value = true
}

function validateApprovalOpinion() {
  if (!approvalOpinion.value || !approvalOpinion.value.trim()) {
    ElMessage.warning('审批意见或驳回原因不能为空')
    return false
  }
  return true
}

async function submitApproval() {
  if (actionLoading.value || !approvalDialogVisible.value || !approvalTargets.value.length || !validateApprovalOpinion()) return
  if (!approvalTargets.value.every(isApprovalStatus)) {
    ElMessage.warning('仅待审批调仓任务可提交审批结论')
    return
  }
  const permission = approvalDecision.value === 'APPROVE' ? PERMISSIONS.REBALANCE_APPROVE : PERMISSIONS.REBALANCE_REJECT
  if (!requirePermission(permission)) return

  const decision = approvalDecision.value
  const opinion = approvalOpinion.value.trim()
  const payload = { reason: opinion, opinion, approvalOpinion: opinion }
  actionLoading.value = true
  try {
    for (const target of approvalTargets.value) {
      if (decision === 'APPROVE') {
        await approveRebalanceTask(target.taskId, {...payload,revision:target.revision})
      } else {
        await rejectRebalanceTask(target.taskId, {...payload,revision:target.revision})
      }
    }
    ElMessage.success(decision === 'APPROVE' ? '审批通过，请在“核对制单”中手动生成交易单' : '已驳回调仓任务')
    approvalDialogVisible.value = false
    approvalOpinion.value = ''
    selectedRows.value = []
    await loadTasks()
    if (detailDrawerVisible.value && selectedTask.value?.taskId) {
      await loadTaskContext(selectedTask.value, false)
    }
  } finally {
    actionLoading.value = false
  }
}

async function loadTasks() {
  const version = ++listVersion
  ++dialogVersion
  selectedRows.value = []
  loading.value = true
  try {
    const applied=taskQuery()
    const res = await getRebalanceTasks({
      ...applied,
      pageNo: filters.pageNo,
      pageSize: filters.pageSize,
    })
    if (version !== listVersion) return
    appliedQuery=applied
    tasks.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch {
    if (version === listVersion) { tasks.value = []; total.value = 0 }
  } finally {
    if (version === listVersion) loading.value = false
  }
}

onMounted(loadTasks)
</script>

<style scoped>
.rebalance-approval-filter-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(180px, 1fr));
  gap: 16px 20px;
}

.table-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  white-space: nowrap;
}

.drawer-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  width: 100%;
}

.drawer-title__tags,
.drawer-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 12px;
  flex-wrap: wrap;
}

.drawer-body {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-height: 320px;
}

.detail-summary-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.drawer-section {
  margin-top: 0;
}

.drawer-grid {
  display: grid;
  grid-template-columns: minmax(0, 0.9fr) minmax(0, 1.1fr);
  gap: 16px;
}

.summary-accounts {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(min(100%, 230px), 1fr));
  gap: 4px 16px;
}

.approval-dialog-body {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.approval-form {
  margin-top: 2px;
}

@media (max-width: 1280px) {
  .rebalance-approval-filter-grid,
  .detail-summary-grid,
  .drawer-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 760px) {
  .rebalance-approval-filter-grid,
  .detail-summary-grid,
  .drawer-grid {
    grid-template-columns: 1fr;
  }

  .drawer-title {
    align-items: flex-start;
    flex-direction: column;
  }
}
</style>
