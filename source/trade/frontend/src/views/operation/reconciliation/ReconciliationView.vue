<template>
  <div class="operation-page reconciliation-page" v-loading="loading">
    <el-card class="operation-card reconciliation-header" shadow="never">
      <div class="reconciliation-header__main">
        <div>
          <h1>对账与账务追踪</h1>
        </div>
        <div class="reconciliation-header__actions">
          <SourceTag source="/api/operation/reconciliation" />
          <el-switch
            v-model="includeTestData"
            active-text="显示测试数据"
            inactive-text="隐藏测试数据"
            @change="loadAll"
          />
        </div>
      </div>
    </el-card>

    <div v-show="activeTab !== 'coverage'" class="reconciliation-metrics">
      <OperationMetricCard v-for="item in summaryCards" :key="item.title" v-bind="item" compact />
    </div>

    <el-tabs v-model="activeTab" class="reconciliation-tabs" @tab-click="onLedgerTabClick">
      <el-tab-pane label="异常列表" name="issues">
        <SearchPanel align-actions :model="issueFilters" :loading="loadingIssues" @search="issueFilters.pageNo=1; loadIssues()" @reset="resetIssueFilters">
          <template #extra><SourceTag source="/api/operation/reconciliation/issues" /></template>
          <div class="operation-filter-grid reconciliation-filter-grid">
            <el-form-item label="异常编号">
              <el-input v-model="issueFilters.issueCode" clearable placeholder="例如 ERR-062" />
            </el-form-item>
            <el-form-item label="异常类型">
              <el-select v-model="issueFilters.issueType" clearable placeholder="全部">
                <el-option label="历史业务关联冲突" value="HISTORICAL_LINKAGE_CONFLICT" />
                <el-option label="持仓不一致" value="POSITION_MISMATCH" />
                <el-option label="费用证据不足" value="FEE_EVIDENCE_UNPROVEN" />
                <el-option label="现金影响证据不足" value="CASH_EVIDENCE_UNPROVEN" />
              </el-select>
            </el-form-item>
            <el-form-item label="风险等级">
              <el-select v-model="issueFilters.riskLevel" clearable placeholder="全部">
                <el-option label="重大风险（P0）" value="P0" />
                <el-option label="高风险（P1）" value="P1" />
                <el-option label="一般风险（P2）" value="P2" />
              </el-select>
            </el-form-item>
            <el-form-item label="当前状态">
              <el-select v-model="issueFilters.status" clearable placeholder="全部">
                <el-option label="待处理" value="OPEN" />
                <el-option label="已解决" value="RESOLVED" />
                <el-option label="已关闭" value="CLOSED" />
                <el-option label="复核中" value="UNDER_REVIEW" />
                <el-option label="已阻断" value="BLOCKED" />
                <el-option label="等待人工证据" value="PENDING_MANUAL_EVIDENCE" />
              </el-select>
            </el-form-item>
            <el-form-item label="账户内部编号">
              <el-input v-model="issueFilters.wealthAccountIdText" clearable placeholder="财富账户内部编号" />
            </el-form-item>
            <el-form-item label="交易单内部编号">
              <el-input v-model="issueFilters.sourceTradeOrderIdText" clearable placeholder="原交易单内部编号" />
            </el-form-item>
            <el-form-item label="交割单内部编号">
              <el-input v-model="issueFilters.sourceDeliveryOrderIdText" clearable placeholder="原交割单内部编号" />
            </el-form-item>
            <el-form-item label="发现时间" class="date-range">
              <div class="issue-time-controls">
                <el-radio-group v-model="discoveryMode" aria-label="发现时间范围" @change="clearIssueTime">
                  <el-radio-button value="day">单日</el-radio-button>
                  <el-radio-button value="range">时间段</el-radio-button>
                </el-radio-group>
                <el-date-picker
                  v-if="discoveryMode === 'day'"
                  v-model="issueDay"
                  type="date"
                  placeholder="选择日期（全天）"
                  value-format="YYYY-MM-DD"
                  clearable
                />
                <el-date-picker
                  v-else
                  v-model="issueDateRange"
                  type="datetimerange"
                  start-placeholder="开始时间"
                  end-placeholder="结束时间"
                  value-format="YYYY-MM-DDTHH:mm:ss"
                  :default-time="rangeDefaultTimes"
                  clearable
                />
              </div>
            </el-form-item>
          </div>
          <template #actions>
            <div class="operation-filter-actions">
              <el-button type="primary" :icon="Search" @click="issueFilters.pageNo=1; loadIssues()">查询</el-button>
              <el-button :icon="RefreshRight" @click="resetIssueFilters">重置</el-button>
            </div>
          </template>
        </SearchPanel>

        <DataTable
          v-model:page-no="issueFilters.pageNo"
          v-model:page-size="issueFilters.pageSize"
          :rows="issues"
          :total="issueTotal"
          row-key="issueCode"
          empty-text="没有符合筛选条件的对账异常"
          :loading="loadingIssues"
          @update:page-no="loadIssues"
          @update:page-size="loadIssues"
        >
          <template #header>
            <div class="operation-card-header">
              <div>
                <div class="operation-card-title">对账异常</div>
                <div class="operation-card-subtitle" aria-live="polite">
                  {{ loadingIssues ? '正在查询…' : `本次发现时间：${appliedIssueTime}` }}
                </div>
              </div>
              <SourceTag source="/api/operation/reconciliation/issues" />
            </div>
          </template>
          <el-table-column label="异常编号" prop="issueCode" width="136" />
          <el-table-column label="异常标题" min-width="190" show-overflow-tooltip>
            <template #default="{ row }">{{ toChineseBusinessText(row.title) }}</template>
          </el-table-column>
          <el-table-column label="异常类型" width="150">
            <template #default="{ row }">{{ issueTypeText(row.issueType) }}</template>
          </el-table-column>
          <el-table-column label="风险等级" width="140">
            <template #default="{ row }">
              <el-tag :type="riskTagType(row.riskLevel)" effect="dark">{{ riskText(row.riskLevel) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="当前状态" width="140">
            <template #default="{ row }">{{ issueStatusText(row.status) }}</template>
          </el-table-column>
          <el-table-column label="财富账户" width="120">
            <template #default="{ row }">{{ row.accountNo || row.wealthAccountId || '-' }}</template>
          </el-table-column>
          <el-table-column label="原交易单" width="110">
            <template #default="{ row }">
              <el-button v-if="row.orderNo" link type="primary" @click="openTradeTrace(row.sourceTradeOrderId)">
                {{ row.orderNo || row.sourceTradeOrderId }}
              </el-button>
              <span v-else>-</span>
            </template>
          </el-table-column>
          <el-table-column label="原交割单" width="110">
            <template #default="{ row }">
              <el-button v-if="row.deliveryNo" link type="primary" @click="openSettlementTrace(row.sourceDeliveryOrderId)">
                {{ row.deliveryNo || row.sourceDeliveryOrderId }}
              </el-button>
              <span v-else>-</span>
            </template>
          </el-table-column>
          <el-table-column label="阻断原因" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">{{ blockingReasonText(row.blockingReasons) }}</template>
          </el-table-column>
          <el-table-column label="自动修复" width="110">
            <template #default="{ row }">
              <el-tag :type="autoRepairAllowed(row) ? 'success' : 'danger'">
                {{ autoRepairAllowed(row) ? '允许' : '禁止' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="发现时间" width="150">
            <template #default="{ row }">{{ formatDateTimeMinute(row.discoveredAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="250" fixed="right">
            <template #default="{ row }">
              <div class="table-actions reconciliation-table-actions">
                <el-button link type="primary" @click="openIssue(row.issueCode)">查看详情</el-button>
                <el-button v-if="row.orderNo" link type="primary" @click="openTradeTrace(row.sourceTradeOrderId)">追踪交易</el-button>
                <el-button v-if="row.deliveryNo" link type="primary" @click="openSettlementTrace(row.sourceDeliveryOrderId)">追踪交割</el-button>
              </div>
            </template>
          </el-table-column>
        </DataTable>
      </el-tab-pane>

      <el-tab-pane label="交易追踪" name="trade">
        <el-card class="operation-card" shadow="never">
          <template #header>
            <div class="operation-card-header">
              <div>
                <div class="operation-card-title">交易账务追踪</div>
              </div>
              <SourceTag source="/api/operation/trades/*/ledger-trace" />
            </div>
          </template>
          <el-form class="operation-filter-grid reconciliation-filter-grid trace-query" label-position="top" @submit.prevent>
            <el-form-item label="交易单内部编号">
              <el-input v-model="tradeTraceQuery.tradeOrderIdText" clearable placeholder="交易单内部编号" />
            </el-form-item>
            <el-form-item label="交易单号">
              <el-input v-model="tradeTraceQuery.orderNo" clearable placeholder="交易单号" />
            </el-form-item>
            <el-form-item label="业务键">
              <el-input v-model="tradeTraceQuery.businessKey" clearable placeholder="技术业务键" />
            </el-form-item>
            <div class="reconciliation-inline-actions">
              <el-button type="primary" :icon="Search" @click="tradeTraceQueryResults?.search()">查询追踪</el-button>
            </div>
          </el-form>
          <TraceResults ref="tradeTraceQueryResults" :criteria="tradeTraceQuery" :include-test-data="includeTestData"
            @select="openTradeTrace" />
        </el-card>
      </el-tab-pane>

      <el-tab-pane label="交割追踪" name="settlement">
        <el-card class="operation-card" shadow="never">
          <template #header>
            <div class="operation-card-header">
              <div>
                <div class="operation-card-title">交割账务追踪</div>
              </div>
              <SourceTag source="/api/operation/settlements/*/ledger-trace" />
            </div>
          </template>
          <el-form class="operation-filter-grid reconciliation-filter-grid trace-query" label-position="top" @submit.prevent>
            <el-form-item label="交割单内部编号">
              <el-input v-model="settlementTraceQuery.deliveryOrderIdText" clearable placeholder="交割单内部编号" />
            </el-form-item>
            <el-form-item label="交割单号">
              <el-input v-model="settlementTraceQuery.deliveryNo" clearable placeholder="交割单号" />
            </el-form-item>
            <div class="reconciliation-inline-actions">
              <el-button type="primary" :icon="Search" @click="settlementTraceQueryResults?.search()">查询追踪</el-button>
            </div>
          </el-form>
          <TraceResults ref="settlementTraceQueryResults" :criteria="settlementTraceQuery" :include-test-data="includeTestData"
            @select="openSettlementTrace" />
        </el-card>
      </el-tab-pane>

      <el-tab-pane label="持仓时间线" name="timeline">
        <el-tag v-if="linkedIssue" class="issue-scope" closable @close="resetTimelineFilters">
          关联异常：{{ linkedIssue.issueCode }} · {{ linkedIssue.accountNo || linkedIssue.wealthAccountId }}
        </el-tag>
        <SearchPanel align-actions :model="timelineFilters" :loading="loadingTimeline" @search="searchTimeline()" @reset="resetTimelineFilters">
          <template #extra><SourceTag source="/api/operation/positions/change-logs" /></template>
          <div class="operation-filter-grid reconciliation-filter-grid">
            <el-form-item label="账户内部编号">
              <el-input v-model="timelineFilters.wealthAccountIdText" autocomplete="off" clearable placeholder="财富账户内部编号" />
            </el-form-item>
            <el-form-item label="基金内部编号">
              <el-input v-model="timelineFilters.fundIdText" autocomplete="off" clearable placeholder="基金内部编号" />
            </el-form-item>
            <el-form-item label="来源类型">
              <el-select v-model="timelineFilters.sourceType" clearable placeholder="全部">
                <el-option label="买入交割" value="BUY_SETTLEMENT" />
                <el-option label="赎回交割" value="REDEEM_SETTLEMENT" />
                <el-option label="组合调仓买入" value="REBALANCE_BUY" />
                <el-option label="组合调仓赎回" value="REBALANCE_REDEEM" />
                <el-option label="差错补单" value="ERROR_RETRY" />
              </el-select>
            </el-form-item>
            <el-form-item label="交易单内部编号">
              <el-input v-model="timelineFilters.tradeOrderIdText" autocomplete="off" clearable placeholder="交易单内部编号" />
            </el-form-item>
            <el-form-item label="交割单内部编号">
              <el-input v-model="timelineFilters.deliveryOrderIdText" autocomplete="off" clearable placeholder="交割单内部编号" />
            </el-form-item>
            <el-form-item label="发生时间" class="time-range">
              <el-date-picker
                v-model="timelineDateRange"
                type="datetimerange"
                start-placeholder="开始时间"
                end-placeholder="结束时间"
                value-format="YYYY-MM-DDTHH:mm:ss"
                clearable
              />
            </el-form-item>
          </div>
          <template #actions>
            <div class="operation-filter-actions">
              <el-button type="primary" :icon="Search" @click="searchTimeline()">查询</el-button>
              <el-button :icon="RefreshRight" @click="resetTimelineFilters">重置</el-button>
            </div>
          </template>
        </SearchPanel>

        <DataTable
          v-model:page-no="timelineFilters.pageNo"
          v-model:page-size="timelineFilters.pageSize"
          :rows="timelineRows"
          :total="timelineTotal"
          row-key="id"
          :loading="loadingTimeline"
          @update:page-no="loadTimeline"
          @update:page-size="loadTimeline"
        >
          <template #header>
            <div class="operation-card-header">
              <div>
                <div class="operation-card-title">持仓变更时间线</div>
              </div>
              <SourceTag source="/api/operation/positions/change-logs" />
            </div>
          </template>
          <el-table-column label="发生时间" width="150">
            <template #default="{ row }">{{ formatDateTimeMinute(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="变更类型" width="140">
            <template #default="{ row }">{{ positionChangeTypeText(row.changeType) }}</template>
          </el-table-column>
          <el-table-column label="账户" prop="wealthAccountId" width="95" />
          <el-table-column label="基金" prop="fundId" width="90" />
          <el-table-column align="right" label="变更前份额（份）" width="130">
            <template #default="{ row }">{{ formatMoney(row.beforeQuantity) }}</template>
          </el-table-column>
          <el-table-column align="right" label="变更份额（份）" width="130">
            <template #default="{ row }">{{ formatMoney(row.changeQuantity) }}</template>
          </el-table-column>
          <el-table-column align="right" label="变更后份额（份）" width="130">
            <template #default="{ row }">{{ formatMoney(row.afterQuantity) }}</template>
          </el-table-column>
          <el-table-column label="单位净值" width="110">
            <template #default="{ row }">{{ formatMoney(row.unitNav) }}</template>
          </el-table-column>
          <el-table-column align="right" label="变更金额（元）" width="120">
            <template #default="{ row }">{{ formatMoney(row.changeAmount) }}</template>
          </el-table-column>
          <el-table-column label="来源交易" width="110">
            <template #default="{ row }">
              <el-button v-if="row.tradeOrderId" link type="primary" @click="openTradeTrace(row.tradeOrderId)">{{ row.tradeOrderId }}</el-button>
              <span v-else>-</span>
            </template>
          </el-table-column>
          <el-table-column label="来源交割" width="110">
            <template #default="{ row }">
              <el-button v-if="row.deliveryOrderId" link type="primary" @click="openSettlementTrace(row.deliveryOrderId)">{{ row.deliveryOrderId }}</el-button>
              <span v-else>-</span>
            </template>
          </el-table-column>
          <el-table-column label="冲正标记" width="105">
            <template #default="{ row }">{{ row.isReversal ? '是' : '否' }}</template>
          </el-table-column>
          <el-table-column label="原变更记录" width="110">
            <template #default="{ row }">{{ row.reversalOfLogId || '-' }}</template>
          </el-table-column>
        </DataTable>
      </el-tab-pane>
      <el-tab-pane label="完整率复算" name="coverage">
        <TraceCoveragePanel :include-test-data="includeTestData" />
      </el-tab-pane>
    </el-tabs>

    <el-drawer v-model="issueDrawerVisible" title="对账异常详情" size="min(820px, 96vw)" @closed="handleIssueDrawerClosed">
      <div v-if="selectedIssue" class="reconciliation-drawer">
        <el-alert
          v-if="describeEvidence(selectedIssue).pending"
          type="error"
          show-icon
          :closable="false"
          title="本次复核尚未完成，请先核对待补凭证。"
          :description="describeEvidence(selectedIssue).missing"
        />
        <el-card shadow="never" class="operation-card">
          <template #header>
            <div class="operation-card-header">
              <div>
                <div class="operation-card-title">{{ selectedIssue.issueCode }}</div>
                <div class="operation-card-subtitle">{{ toChineseBusinessText(selectedIssue.title) }}</div>
              </div>
              <el-tag :type="riskTagType(selectedIssue.riskLevel)" effect="dark">{{ riskText(selectedIssue.riskLevel) }}</el-tag>
            </div>
          </template>
          <div class="operation-detail-grid reconciliation-detail-grid">
            <div class="operation-detail-item"><span>当前状态</span><strong>{{ issueStatusText(selectedIssue.status) }}</strong></div>
            <div class="operation-detail-item"><span>异常类型</span><strong>{{ issueTypeText(selectedIssue.issueType) }}</strong></div>
            <div class="operation-detail-item"><span>自动修复</span><strong>{{ autoRepairAllowed(selectedIssue) ? '允许自动修复' : '禁止自动修复' }}</strong></div>
            <div class="operation-detail-item"><span>证据等级</span><strong>{{ evidenceLevelText(selectedIssue.evidenceLevel) }}</strong></div>
            <div class="operation-detail-item"><span>发现时间</span><strong>{{ formatDateTimeMinute(selectedIssue.discoveredAt) }}</strong></div>
            <div class="operation-detail-item"><span>最近复核</span><strong>{{ formatDateTimeMinute(selectedIssue.lastReviewedAt) }}</strong></div>
            <div class="operation-detail-item"><span>财富账户</span><strong>{{ selectedIssue.accountNo || selectedIssue.wealthAccountId || '-' }}</strong></div>
            <div class="operation-detail-item"><span>关联来源</span><strong>{{ relatedSourceText(selectedIssue) }}</strong></div>
          </div>
        </el-card>

        <el-card shadow="never" class="operation-card">
          <template #header>
            <div class="operation-card-title">阻断原因</div>
          </template>
          <p>{{ selectedIssue.description || selectedIssue.title }}</p>
          <div class="reconciliation-reason-list">
            <el-tag v-for="reason in blockingReasonList(selectedIssue.blockingReasons)" :key="reason" type="danger" effect="light">
              {{ reason }}
            </el-tag>
          </div>
        </el-card>

        <el-card shadow="never" class="operation-card">
          <template #header>
            <div class="operation-card-title">证据摘要</div>
          </template>
          <div class="reconciliation-evidence-grid">
            <div><span>已找到的凭证</span><strong>{{ describeEvidence(selectedIssue).found }}</strong></div>
            <div><span>待补凭证</span><strong>{{ describeEvidence(selectedIssue).missing }}</strong></div>
            <div><span>涉及基金</span><strong>{{ evidenceSummary(selectedIssue).funds }}</strong></div>
            <div><span>疑似份额</span><strong>{{ evidenceSummary(selectedIssue).shares }}</strong></div>
            <div><span>费用结论</span><strong>{{ evidenceSummary(selectedIssue).fees }}</strong></div>
            <div><span>现金结论</span><strong>{{ describeEvidence(selectedIssue).cash }}</strong></div>
            <div><span>自动修复</span><strong>{{ autoRepairAllowed(selectedIssue) ? '允许自动修复' : '禁止自动修复' }}</strong></div>
            <div><span>复核人</span><strong>{{ describeEvidence(selectedIssue).reviewer }}</strong></div>
            <div><span>复核意见</span><strong>{{ selectedIssue.resolutionNote || '暂未登记' }}</strong></div>
          </div>
        </el-card>

        <div class="operation-actions reconciliation-actions">
          <el-button v-if="selectedIssue.orderNo" :icon="Connection" @click="openTradeTrace(selectedIssue.sourceTradeOrderId)">追踪交易</el-button>
          <el-button v-if="selectedIssue.deliveryNo" :icon="Connection" @click="openSettlementTrace(selectedIssue.sourceDeliveryOrderId)">追踪交割</el-button>
          <el-button v-if="selectedIssue.wealthAccountId" :icon="Clock" @click="openTimelineForIssue(selectedIssue)">查看时间线</el-button>
        </div>
      </div>
    </el-drawer>

    <el-drawer v-model="traceDrawerVisible" :title="traceDrawerTitle" size="min(940px, 96vw)" @close="traceRequest++">
      <div v-if="traceData" class="reconciliation-drawer">
        <div class="operation-card-header">
          <strong>{{ traceData.accountNo }} · {{ traceData.deliveryOrder?.deliveryNo || traceData.tradeOrder?.orderNo }}</strong>
          <el-button v-if="traceData.deliveryOrder && traceData.tradeOrder" type="primary" link @click="openTradeTrace(traceData.tradeOrder.id)">查看原交易 {{ traceData.tradeOrder.orderNo }}</el-button>
        </div>
        <el-alert
          v-for="message in traceData.consistencyMessages || []"
          :key="message"
          :type="message.includes('链路完整') ? 'success' : 'warning'"
          show-icon
          :closable="false"
          :title="toChineseBusinessText(message, '链路一致性存在待复核提示。')"
        />

        <el-card shadow="never" class="operation-card">
          <template #header>
            <div class="operation-card-title">链路完整性</div>
          </template>
          <el-table :data="traceData.chainNodes || []" stripe>
            <el-table-column label="环节" min-width="140">
              <template #default="{ row }">{{ toChineseBusinessText(row.nodeName, '账务环节') }}</template>
            </el-table-column>
            <el-table-column label="状态" width="140">
              <template #default="{ row }">
                <el-tag :type="chainStatusType(row.status)">{{ toChineseBusinessText(row.statusText || row.status, statusText(row.status)) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="提示" min-width="220" show-overflow-tooltip>
              <template #default="{ row }">{{ toChineseBusinessText(row.message, '链路节点已记录。') }}</template>
            </el-table-column>
          </el-table>
        </el-card>

        <el-card shadow="never" class="operation-card">
          <template #header>
            <div class="operation-card-title">{{ traceType === 'settlement' ? '交割基本信息' : '交易基本信息' }}</div>
          </template>
          <div v-if="traceType === 'settlement' && traceData.deliveryOrder" class="operation-detail-grid reconciliation-detail-grid">
            <div class="operation-detail-item"><span>交割单号</span><strong>{{ traceData.deliveryOrder.deliveryNo || '-' }}</strong></div>
            <div class="operation-detail-item"><span>关联交易</span><strong>{{ traceData.tradeOrder?.orderNo || traceData.deliveryOrder.orderId || '-' }}</strong></div>
            <div class="operation-detail-item"><span>财富账户</span><strong>{{ traceData.accountNo || traceData.deliveryOrder.wealthAccountId || '-' }}</strong></div>
            <div class="operation-detail-item"><span>交割状态</span><strong>{{ statusText(traceData.deliveryOrder.result) }}</strong></div>
            <div class="operation-detail-item"><span>确认金额</span><strong>{{ formatMoney(traceData.deliveryOrder.confirmedAmount) }}</strong></div>
            <div class="operation-detail-item"><span>确认份额</span><strong>{{ formatMoney(traceData.deliveryOrder.confirmedShare) }}</strong></div>
            <div class="operation-detail-item"><span>交易方向</span><strong>{{ rebalanceDirectionText(traceData.deliveryOrder.direction) }}</strong></div>
            <div class="operation-detail-item"><span>确认时间</span><strong>{{ formatDateTimeMinute(traceData.deliveryOrder.confirmedAt) }}</strong></div>
          </div>
          <div v-else-if="traceData.tradeOrder" class="operation-detail-grid reconciliation-detail-grid">
            <div class="operation-detail-item"><span>交易单号</span><strong>{{ traceData.tradeOrder.orderNo || '-' }}</strong></div>
            <div class="operation-detail-item"><span>交易类型</span><strong>{{ orderTypeText(traceData.tradeOrder.orderType) }}</strong></div>
            <div class="operation-detail-item"><span>来源类型</span><strong>{{ sourceTypeText(traceData.tradeOrder.sourceType) }}</strong></div>
            <div class="operation-detail-item"><span>财富账户</span><strong>{{ traceData.accountNo || traceData.tradeOrder.wealthAccountId || '-' }}</strong></div>
            <div class="operation-detail-item"><span>当前状态</span><strong>{{ statusText(traceData.tradeOrder.status) }}</strong></div>
            <div class="operation-detail-item"><span>组合产品</span><strong>{{ traceData.tradeOrder.productId || '-' }}</strong></div>
            <div class="operation-detail-item"><span>提交时间</span><strong>{{ formatDateTimeMinute(traceData.tradeOrder.submittedAt || traceData.tradeOrder.createdAt) }}</strong></div>
            <div class="operation-detail-item"><span>链路来源</span><strong>结构化账务追踪</strong></div>
          </div>
        </el-card>

        <el-card shadow="never" class="operation-card">
          <template #header>
            <div class="operation-card-title">交割单</div>
          </template>
          <el-table :data="traceData.deliveries || []" stripe>
            <el-table-column label="交割单号" min-width="150">
              <template #default="{ row }">
                <el-button v-if="traceType === 'trade'" link type="primary" @click="openSettlementTrace(row.id)">{{ row.deliveryNo }}</el-button>
                <span v-else>{{ row.deliveryNo }}</span>
              </template>
            </el-table-column>
            <el-table-column label="基金" prop="fundId" width="90" />
            <el-table-column label="方向" width="90">
              <template #default="{ row }">{{ rebalanceDirectionText(row.direction) }}</template>
            </el-table-column>
            <el-table-column label="状态" width="110">
              <template #default="{ row }">{{ statusText(row.result) }}</template>
            </el-table-column>
            <el-table-column align="right" label="确认金额（元）" width="130">
              <template #default="{ row }">{{ formatMoney(row.confirmedAmount) }}</template>
            </el-table-column>
            <el-table-column align="right" label="确认份额（份）" width="130">
              <template #default="{ row }">{{ formatMoney(row.confirmedShare) }}</template>
            </el-table-column>
          </el-table>
        </el-card>

        <el-card shadow="never" class="operation-card">
          <template #header>
            <div class="operation-card-title">持仓变更</div>
          </template>
          <el-table :data="traceData.positionChanges || []" stripe>
            <el-table-column label="发生时间" min-width="158">
              <template #default="{ row }">{{ formatDateTimeMinute(row.createdAt) }}</template>
            </el-table-column>
            <el-table-column label="变更类型" min-width="140">
              <template #default="{ row }">{{ positionChangeTypeText(row.changeType) }}</template>
            </el-table-column>
            <el-table-column label="基金" prop="fundId" min-width="72" />
            <el-table-column align="right" label="变更前份额（份）" min-width="138">
              <template #default="{ row }">{{ formatMoney(row.beforeQuantity) }}</template>
            </el-table-column>
            <el-table-column align="right" label="变更份额（份）" min-width="138">
              <template #default="{ row }">{{ formatMoney(row.changeQuantity) }}</template>
            </el-table-column>
            <el-table-column align="right" label="变更后份额（份）" min-width="138">
              <template #default="{ row }">{{ formatMoney(row.afterQuantity) }}</template>
            </el-table-column>
          </el-table>
        </el-card>

        <el-card shadow="never" class="operation-card">
          <template #header>
            <div class="operation-card-title">资金流水和费用</div>
          </template>
          <el-table :data="traceData.transactionFlows || []" stripe>
            <el-table-column label="流水号" prop="flowNo" min-width="150" show-overflow-tooltip />
            <el-table-column align="right" label="变更前可用（元）" width="140"><template #default="{ row }">{{ row.beforeAmount == null ? '—' : formatMoney(row.beforeAmount) }}</template></el-table-column>
            <el-table-column align="right" label="变更后可用（元）" width="140"><template #default="{ row }">{{ row.afterAmount == null ? '—' : formatMoney(row.afterAmount) }}</template></el-table-column>
            <el-table-column label="流水类型" width="130">
              <template #default="{ row }">{{ flowTypeText(row.flowType) }}</template>
            </el-table-column>
            <el-table-column align="right" label="金额（元）" width="120">
              <template #default="{ row }">{{ formatMoney(row.amount) }}</template>
            </el-table-column>
            <el-table-column label="状态" width="110">
              <template #default="{ row }">{{ statusText(row.status) }}</template>
            </el-table-column>
            <el-table-column label="发生时间" width="150">
              <template #default="{ row }">{{ formatDateTimeMinute(row.flowTime) }}</template>
            </el-table-column>
          </el-table>
          <el-divider />
          <el-table :data="traceData.fees || []" stripe>
            <el-table-column label="费用编号" prop="feeNo" min-width="150" show-overflow-tooltip />
            <el-table-column label="对应流水" min-width="140">
              <template #default="{ row }">{{ flowNumbers.get(row.transactionFlowId) || '—' }}</template>
            </el-table-column>
            <el-table-column label="费用类型" width="140">
              <template #default="{ row }">{{ feeTypeText(row.feeType) }}</template>
            </el-table-column>
            <el-table-column align="right" label="费用金额（元）" width="120">
              <template #default="{ row }">{{ formatMoney(row.feeAmount) }}</template>
            </el-table-column>
            <el-table-column label="状态" width="110">
              <template #default="{ row }">{{ statusText(row.status) }}</template>
            </el-table-column>
          </el-table>
        </el-card>

        <el-card shadow="never" class="operation-card">
          <template #header>
            <div class="operation-card-title">差错记录与补单</div>
          </template>
          <RetryHistory v-for="entry in errorHistory" :key="entry.key" :summary="entry.summary" :record="entry.record" show-origin />
          <p v-if="!errorHistory.length && !unverifiedRetries.length" class="operation-muted">暂无差错记录</p>
          <RetryHistory v-if="unverifiedRetries.length" :unverified-orders="unverifiedRetries" />
        </el-card>

        <el-card shadow="never" class="operation-card">
          <template #header>
            <div class="operation-card-title">账户资产快照</div>
          </template>
          <el-table :data="traceData.assetSnapshots || []" stripe>
            <el-table-column label="资产日期" prop="assetDate" width="120" />
            <el-table-column align="right" label="总资产（元）" width="130">
              <template #default="{ row }">{{ formatMoney(row.totalAsset) }}</template>
            </el-table-column>
            <el-table-column align="right" label="可用资金（元）" width="130">
              <template #default="{ row }">{{ formatMoney(row.availableAmount) }}</template>
            </el-table-column>
            <el-table-column align="right" label="冻结资金（元）" width="130">
              <template #default="{ row }">{{ formatMoney(row.frozenAmount) }}</template>
            </el-table-column>
            <el-table-column align="right" label="持仓市值（元）" width="130">
              <template #default="{ row }">{{ formatMoney(row.marketValue) }}</template>
            </el-table-column>
          </el-table>
        </el-card>

        <el-collapse v-if="includeTestData || traceData.tradeOrder?.businessKey" class="reconciliation-tech-collapse">
          <el-collapse-item title="技术追踪信息" name="tech">
            <div class="reconciliation-tech-grid">
              <div><span>交易业务键</span><strong>{{ traceData.tradeOrder?.businessKey || '-' }}</strong></div>
              <div><span>交割单内部编号</span><strong>{{ traceData.deliveryOrder?.id || '-' }}</strong></div>
              <div><span>交易单内部编号</span><strong>{{ traceData.tradeOrder?.id || '-' }}</strong></div>
            </div>
          </el-collapse-item>
        </el-collapse>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import OperationMetricCard from '@/components/operation/OperationMetricCard.vue'
import TraceCoveragePanel from './TraceCoveragePanel.vue'
import { parseDetail, describeEvidence, coverageText } from './evidence'
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import TraceResults from './TraceResults.vue'
import { Clock, Connection, RefreshRight, Search } from '@element-plus/icons-vue'
import RetryHistory from '../trade/RetryHistory.vue'
import { groupRetryHistory } from '../trade/retry'
import SourceTag from '@/components/common/SourceTag.vue'
import SearchPanel from '@/components/form/SearchPanel.vue'
import DataTable from '@/components/table/DataTable.vue'
import {
  getPositionChangeLogs,
  getReconciliationIssue,
  getReconciliationIssues,
  getReconciliationSummary,
  getSettlementLedgerTrace,
  getTradeLedgerTrace,
} from '@/api/reconciliation'
import {
  feeTypeText,
  flowTypeText,
  formatDateTimeMinute,
  formatMoney,
  orderTypeText,
  rebalanceDirectionText,
  statusText,
  toChineseBusinessText,
} from '@/utils/format'
import type {
  LedgerTrace,
  PositionChangeLog,
  ReconciliationIssue,
  ReconciliationSummary,
} from '@/types/reconciliation'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const loadingIssues = ref(false)
const loadingTimeline = ref(false)
const includeTestData = ref(false)
const activeTab = ref('issues')
const summary = ref<ReconciliationSummary | null>(null)
const issues = ref<ReconciliationIssue[]>([])
const issueTotal = ref(0)
const discoveryMode = ref<'day' | 'range'>('day')
const issueDay = ref<string | null>(null)
const issueDateRange = ref<[string, string] | null>(null)
const rangeDefaultTimes: [Date, Date] = [new Date(2000, 0, 1), new Date(2000, 0, 1, 23, 59, 59)]
const appliedIssueTime = ref('不限')
const timelineDateRange = ref<[string, string] | []>([])
const issueDrawerVisible = ref(false)
const selectedIssue = ref<ReconciliationIssue | null>(null)
const traceDrawerVisible = ref(false)
const traceType = ref<'trade' | 'settlement'>('trade')
const traceData = ref<LedgerTrace | null>(null)
const flowNumbers = computed(() => new Map(traceData.value?.transactionFlows?.map(flow => [flow.id, flow.flowNo])))
const errorHistory = computed(() => groupRetryHistory(traceData.value?.errorRecords, traceData.value?.retrySummaries))
const unverifiedRetries = computed(() => {
  const trace = traceData.value
  const visibleIds = new Set(trace?.retrySummaries?.flatMap(s => s.blockedReason ? [] : s.attempts.map(a => a.orderId)))
  return trace?.retryOrders?.filter(r => r.id && !visibleIds.has(r.id)) || []
})
const timelineRows = ref<PositionChangeLog[]>([])
const timelineTotal = ref(0)

const issueFilters = reactive({
  issueCode: '',
  issueType: '',
  riskLevel: '',
  status: '',
  wealthAccountIdText: '',
  sourceTradeOrderIdText: '',
  sourceDeliveryOrderIdText: '',
  pageNo: 1,
  pageSize: 20,
})

const tradeTraceQueryResults = ref<InstanceType<typeof TraceResults>>()
const tradeTraceQuery = reactive({
  tradeOrderIdText: '',
  orderNo: '',
  businessKey: '',
})

const settlementTraceQueryResults = ref<InstanceType<typeof TraceResults>>()
const settlementTraceQuery = reactive({
  deliveryOrderIdText: '',
  deliveryNo: '',
})

const timelineFilters = reactive({
  wealthAccountIdText: '',
  fundIdText: '',
  sourceType: '',
  tradeOrderIdText: '',
  deliveryOrderIdText: '',
  pageNo: 1,
  pageSize: 20,
})

const summaryCards = computed(() => {
  const data = summary.value
  return [
    { title: '未处理异常', icon: 'bell', value: data?.openIssueCount ?? '-', valueClass: 'operation-danger' },
    { title: '重大风险', icon: 'warning', value: data?.p0IssueCount ?? '-', valueClass: 'operation-danger' },
    { title: '高风险', icon: 'shield', value: data?.p1IssueCount ?? '-', valueClass: 'operation-warning' },
    { title: '一般风险', icon: 'chart', value: data?.p2IssueCount ?? '-', valueClass: '' },
    { title: '等待人工证据', icon: 'clock', value: data?.pendingManualEvidenceCount ?? '-', valueClass: 'operation-warning' },
    { title: '已阻断异常', icon: 'list', value: data?.blockedIssueCount ?? '-', valueClass: 'operation-danger' },
    { title: '新交易追踪完整率', icon: 'done', value: data ? coverageText(data) : '-', detail: `${data?.newTraceCompleteCount ?? '-'} / ${data?.newTraceTotalCount ?? '-'}`, valueClass: data?.newTraceTotalCount && data.newTraceCompleteCount === data.newTraceTotalCount ? 'operation-success' : '' },
    { title: '历史缺失流水', icon: 'calendar', value: data?.historicalMissingFlowCount ?? '-', valueClass: 'operation-warning' },
    { title: '历史缺失费用', icon: 'coins', value: data?.historicalMissingFeeCount ?? '-', valueClass: 'operation-warning' },
  ]
})

const traceDrawerTitle = computed(() => (traceType.value === 'settlement' ? '交割账务追踪' : '交易账务追踪'))

async function loadSummary() {
  const request = ++summaryRequest
  const res = await getReconciliationSummary({ includeTestData: includeTestData.value })
  if (request === summaryRequest) summary.value = res.data || null
}

let summaryRequest = 0
let timelineRequest = 0
let issueRequest = 0
let detailRequest = 0
let traceRequest = 0
function clearIssueTime() {
  issueDay.value = null
  issueDateRange.value = null
}

function issueTimeBounds() {
  if (discoveryMode.value === 'range') return issueDateRange.value || []
  // The backend accepts local date-times. Do not convert a calendar day through UTC.
  return issueDay.value ? [`${issueDay.value}T00:00:00`, `${issueDay.value}T23:59:59`] : []
}

async function loadIssues() {
  const request = ++issueRequest
  issues.value = []
  loadingIssues.value = true
  try {
    const [discoveredFrom, discoveredTo] = issueTimeBounds()
    const res = await getReconciliationIssues({
      issueCode: issueFilters.issueCode || undefined,
      issueType: issueFilters.issueType || undefined,
      riskLevel: issueFilters.riskLevel || undefined,
      status: issueFilters.status || undefined,
      wealthAccountIdText: issueFilters.wealthAccountIdText.trim() || undefined,
      sourceTradeOrderIdText: issueFilters.sourceTradeOrderIdText.trim() || undefined,
      sourceDeliveryOrderIdText: issueFilters.sourceDeliveryOrderIdText.trim() || undefined,
      discoveredFrom,
      discoveredTo,
      includeTestData: includeTestData.value,
      pageNo: issueFilters.pageNo,
      pageSize: issueFilters.pageSize,
    })
    if (request !== issueRequest) return
    issues.value = res.data?.records || []
    issueTotal.value = res.data?.total || 0
    const crossMonth = discoveredFrom?.slice(0, 7) !== discoveredTo?.slice(0, 7)
    appliedIssueTime.value = discoveredFrom && discoveredTo
      ? `${discoveredFrom.replace('T', ' ')} 至 ${discoveredTo.replace('T', ' ')}${crossMonth ? '（跨月）' : ''}`
      : '不限'
  } finally {
    if (request === issueRequest) loadingIssues.value = false
  }
}

// 从异常详情定位时单独保存精确编号，不回填普通搜索框；直接进入时间线只使用手工条件。
const linkedIssue = ref<ReconciliationIssue | null>(null)
function onLedgerTabClick(tab: { paneName?: string | number }) {
  if (tab.paneName === 'timeline' && linkedIssue.value) resetTimelineFilters()
}
function searchTimeline() {
  linkedIssue.value = null
  timelineFilters.pageNo = 1
  return loadTimeline()
}
async function loadTimeline() {
  const request = ++timelineRequest
  timelineRows.value = []
  const exact = linkedIssue.value
  loadingTimeline.value = true
  try {
    const [createdFrom, createdTo] = timelineDateRange.value || []
    const res = await getPositionChangeLogs({
      wealthAccountId: exact?.wealthAccountId,
      wealthAccountIdText: exact ? undefined : timelineFilters.wealthAccountIdText.trim() || undefined,
      fundIdText: timelineFilters.fundIdText.trim() || undefined,
      sourceType: timelineFilters.sourceType || undefined,
      tradeOrderId: exact?.sourceTradeOrderId,
      tradeOrderIdText: exact ? undefined : timelineFilters.tradeOrderIdText.trim() || undefined,
      deliveryOrderId: exact?.sourceDeliveryOrderId,
      deliveryOrderIdText: exact ? undefined : timelineFilters.deliveryOrderIdText.trim() || undefined,
      createdFrom,
      createdTo,
      includeTestData: includeTestData.value,
      pageNo: timelineFilters.pageNo,
      pageSize: timelineFilters.pageSize,
    })
    if (request !== timelineRequest) return
    timelineRows.value = res.data?.records || []
    timelineTotal.value = res.data?.total || 0
  } finally {
    if (request === timelineRequest) loadingTimeline.value = false
  }
}

async function loadAll() {
  loading.value = true
  try {
    await Promise.all([loadSummary(), loadIssues(), loadTimeline()])
  } finally {
    loading.value = false
  }
}

function resetIssueFilters() {
  issueFilters.issueCode = ''
  issueFilters.issueType = ''
  issueFilters.riskLevel = ''
  issueFilters.status = ''
  issueFilters.wealthAccountIdText = ''
  issueFilters.sourceTradeOrderIdText = ''
  issueFilters.sourceDeliveryOrderIdText = ''
  issueFilters.pageNo = 1
  discoveryMode.value = 'day'
  clearIssueTime()
  loadIssues()
}

function clearTimelineSearch() {
  linkedIssue.value = null
  timelineFilters.wealthAccountIdText = ''
  timelineFilters.fundIdText = ''
  timelineFilters.sourceType = ''
  timelineFilters.tradeOrderIdText = ''
  timelineFilters.deliveryOrderIdText = ''
  timelineFilters.pageNo = 1
  timelineDateRange.value = []
}

function resetTimelineFilters() {
  clearTimelineSearch()
  loadTimeline()
}

function openIssue(issueCode?: string) {
  if (!issueCode) return
  return router.push({ name: 'operation-reconciliation-issue-detail', params: { issueCode } })
}

async function handleIssueDrawerClosed() {
  if (route.name === 'operation-reconciliation-issue-detail') {
    await router.replace({ name: 'operation-reconciliation' })
  }
}

async function openTradeTrace(orderId?: number) {
  if (!orderId) return
  const request = ++traceRequest
  traceData.value = null
  traceType.value = 'trade'
  const res = await getTradeLedgerTrace(orderId, { includeTestData: includeTestData.value })
  if (request !== traceRequest) return
  traceData.value = res.data || null
  traceDrawerVisible.value = true
}

async function openSettlementTrace(deliveryOrderId?: number) {
  if (!deliveryOrderId) return
  const request = ++traceRequest
  traceData.value = null
  traceType.value = 'settlement'
  const res = await getSettlementLedgerTrace(deliveryOrderId, { includeTestData: includeTestData.value })
  if (request !== traceRequest) return
  traceData.value = res.data || null
  traceDrawerVisible.value = true
}

function openTimelineForIssue(issue: ReconciliationIssue) {
  issueDrawerVisible.value = false
  clearTimelineSearch()
  linkedIssue.value = issue
  activeTab.value = 'timeline'
  loadTimeline()
}

function autoRepairAllowed(issue: ReconciliationIssue | null) {
  return parseDetail(issue).auto_repair_allowed === true
}

function issueTypeText(value?: string) {
  const map: Record<string, string> = {
    HISTORICAL_LINKAGE_CONFLICT: '历史业务关联冲突',
    CASH_EVIDENCE_UNPROVEN: '现金影响证据不足',
    FEE_EVIDENCE_UNPROVEN: '费用证据不足',
    POSITION_MISMATCH: '持仓不一致',
  }
  return value ? map[value] || '对账异常' : '-'
}

function issueStatusText(value?: string) {
  const map: Record<string, string> = {
    OPEN: '待处理',
    UNDER_REVIEW: '复核中',
    BLOCKED: '已阻断',
    PENDING_MANUAL_EVIDENCE: '等待人工证据',
    PENDING_APPROVAL: '等待审批',
    RESOLVED: '已解决',
    CLOSED: '已关闭',
  }
  return value ? map[value] || '待确认' : '-'
}

function riskText(value?: string) {
  const map: Record<string, string> = {
    P0: '重大风险（P0）',
    P1: '高风险（P1）',
    P2: '一般风险（P2）',
  }
  return value ? map[value] || '未评级' : '-'
}

function riskTagType(value?: string) {
  if (value === 'P0') return 'danger'
  if (value === 'P1') return 'warning'
  return 'info'
}

function evidenceLevelText(value?: string) {
  const map: Record<string, string> = {
    PARTIAL: '部分证据',
    DIRECT: '直接证据',
    STRONG_COMPOSITE: '强组合证据',
    WEAK_COMPOSITE: '弱组合证据',
    UNPROVEN: '尚未证实',
  }
  return value ? map[value] || '待补证' : '-'
}

function blockingReasonList(value?: string) {
  if (!value) return ['暂无阻断原因']
  return value.split(',').map((item) => {
    const trimmed = item.trim()
    const map: Record<string, string> = {
      HISTORICAL_LINKAGE_CONFLICT: '历史业务关联冲突',
      CASH_EVIDENCE_UNPROVEN: '现金影响证据不足',
      POSITION_MISMATCH: '缺少相应持仓变更日志',
      FEE_EVIDENCE_UNPROVEN: '费用证据不足',
    }
    return map[trimmed] || '待人工复核'
  })
}

function blockingReasonText(value?: string) {
  return blockingReasonList(value).join('；')
}

function evidenceSummary(issue: ReconciliationIssue) {
  const detail = parseDetail(issue)
  const suspected = Array.isArray(detail.suspected_excess_shares) ? detail.suspected_excess_shares as Array<Record<string, unknown>> : []
  const fees = Array.isArray(detail.record_only_fees) ? detail.record_only_fees : []
  const funds = suspected.map((item) => `基金 ${item.fund_id}`).join('、') || '-'
  const shares = suspected.map((item) => `${formatMoney(Number(item.share))} 份`).join('、') || '-'
  return {
    funds,
    shares,
    fees: fees.length ? `仅记录费用：${fees.join('、')}` : '暂无费用异常结论',
  }
}

function relatedSourceText(issue: ReconciliationIssue) {
  const parts = [
    issue.sourceTradeOrderId ? `交易 ${issue.orderNo || issue.sourceTradeOrderId}` : '',
    issue.sourceDeliveryOrderId ? `交割 ${issue.deliveryNo || issue.sourceDeliveryOrderId}` : '',
  ].filter(Boolean)
  return parts.join(' / ') || '-'
}

function sourceTypeText(value?: string | null) {
  const map: Record<string, string> = {
    CLIENT_BUY: '客户买入',
    CLIENT_REDEEM: '客户赎回',
    BUY_CONFIRM: '买入确认',
    REDEEM_CONFIRM: '赎回确认',
    TRANSIT: '卖出转在途', CASH_ARRIVE: '卖出款到账', STAGE_HOLD: '调仓冻结', STAGE_RELEASE: '调仓解冻',
    ERROR_RETRY: '差错补单',
    ACCOUNT_REBALANCE: '账户调仓',
    STRATEGY_REBALANCE: '策略再平衡',
  }
  return value ? map[String(value).toUpperCase()] || '业务来源' : '-'
}

function positionChangeTypeText(value?: string | null) {
  const map: Record<string, string> = {
    BUY_SETTLEMENT: '买入交割',
    REDEEM_SETTLEMENT: '赎回交割',
    REBALANCE_BUY: '组合调仓买入',
    REBALANCE_REDEEM: '组合调仓赎回',
    ERROR_RETRY: '差错补单',
    REVERSAL: '冲正',
    MANUAL_ADJUSTMENT: '人工调整',
  }
  return value ? map[String(value).toUpperCase()] || '持仓变更' : '-'
}

function chainStatusType(value?: string) {
  if (value === 'COMPLETE') return 'success'
  if (value === 'MISSING') return 'danger'
  if (value === 'HISTORICAL_UNTRACEABLE') return 'warning'
  return 'info'
}

watch(includeTestData, () => {
  ++traceRequest
  ++detailRequest
  traceData.value = null
  selectedIssue.value = null
  traceDrawerVisible.value = false
  issueDrawerVisible.value = false
  issueFilters.pageNo = 1
  clearTimelineSearch()
}, { flush: 'sync' })

// A direct link, an in-place click and browser history all use the same detail request.
watch(() => route.params.issueCode, async (param) => {
  const code = Array.isArray(param) ? param[0] : param
  const request = ++detailRequest
  if (!code) {
    issueDrawerVisible.value = false
    return
  }
  selectedIssue.value = null
  const res = await getReconciliationIssue(code, { includeTestData: includeTestData.value }).catch(() => null)
  if (request !== detailRequest || route.params.issueCode !== code) return
  if (!res?.data) {
    // The API client reports the error. Keep the current list usable for another attempt.
    await router.replace({ name: 'operation-reconciliation' })
    return
  }
  selectedIssue.value = res.data
  issueDrawerVisible.value = true
}, { immediate: true })

onMounted(async () => {
  await loadAll()
  const deliveryId = Array.isArray(route.query.deliveryId) ? route.query.deliveryId[0] : route.query.deliveryId
  const tradeId = Array.isArray(route.query.tradeId) ? route.query.tradeId[0] : route.query.tradeId
  if (deliveryId) {
    activeTab.value = 'settlement'
    settlementTraceQuery.deliveryOrderIdText = String(deliveryId)
    await openSettlementTrace(Number(deliveryId))
  } else if (tradeId) {
    activeTab.value = 'trade'
    tradeTraceQuery.tradeOrderIdText = String(tradeId)
    await openTradeTrace(Number(tradeId))
  }
})
</script>

<style scoped>
.reconciliation-header__main {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.reconciliation-header h1 {
  margin: 0;
  color: #0f1f3a;
  font-size: 22px;
  letter-spacing: 0;
}

.issue-scope { margin-bottom: 12px; }

.reconciliation-header__actions,
.reconciliation-inline-actions,
.reconciliation-table-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: nowrap;
  white-space: nowrap;
}

.reconciliation-metrics {
  display: grid;
  grid-template-columns: repeat(9, minmax(0, 1fr));
  gap: 12px;
}

.reconciliation-tabs {
  min-width: 0;
}

.reconciliation-filter-grid {
  align-items: end;
}

.trace-query { margin-bottom: 16px; }
.trace-query :deep(.el-form-item) { margin-bottom: 0; }
.reconciliation-filter-grid .date-range { grid-column: 1 / -2; }
.reconciliation-filter-grid .time-range { grid-column: span 2; }
@container (max-width: 900px) {
  .reconciliation-filter-grid .date-range,
  .reconciliation-filter-grid .time-range { grid-column: 1 / -1; }
}

.issue-time-controls {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
  width: 100%;
}

.issue-time-controls :deep(.el-date-editor.el-date-editor--date) { max-width: 220px; }
.issue-time-controls :deep(.el-date-editor--datetimerange) { max-width: 450px; }

.reconciliation-filter-grid :deep(.el-date-editor) {
  width: 100%;
}

.reconciliation-drawer {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.reconciliation-detail-grid {
  grid-template-columns: repeat(3, minmax(0, 1fr));
  overflow-wrap: anywhere;
}

.reconciliation-reason-list {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
}

.reconciliation-evidence-grid,
.reconciliation-tech-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.reconciliation-evidence-grid div,
.reconciliation-tech-grid div {
  padding: 12px;
  border: 1px solid #edf2f8;
  border-radius: 8px;
  background: #fff;
}

.reconciliation-evidence-grid span,
.reconciliation-tech-grid span {
  display: block;
  color: #718096;
  font-size: 12px;
}

.reconciliation-evidence-grid strong,
.reconciliation-tech-grid strong {
  display: block;
  margin-top: 8px;
  color: #13223b;
  font-size: 14px;
  word-break: break-word;
}

.reconciliation-actions {
  justify-content: flex-start;
}

.reconciliation-tech-collapse {
  border-top: 1px solid #edf2f8;
  border-bottom: 1px solid #edf2f8;
}

@media (max-width: 1690px) {
  .reconciliation-metrics {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 900px) {
  .reconciliation-header__main {
    align-items: flex-start;
    flex-direction: column;
  }

  .reconciliation-metrics,
  .reconciliation-detail-grid,
  .reconciliation-evidence-grid,
  .reconciliation-tech-grid {
    grid-template-columns: 1fr;
  }

  .reconciliation-header__actions {
    flex-wrap: wrap;
  }
}
</style>
