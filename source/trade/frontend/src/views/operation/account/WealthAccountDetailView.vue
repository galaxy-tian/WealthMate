<template>
  <div class="operation-page" v-loading="loading">
    <div class="page-back-heading">
      <PageBack @click="$router.push({path:'/operation/wealth-accounts',query:$route.query})" />
      <h1 class="record-heading">财富账户详情：{{ account?.accountNo || '-' }}</h1>
    </div>

    <el-empty v-if="!loading && !account" description="未找到可查看的财富账户" />
    <template v-if="account">
    <el-descriptions :column="4" border>
      <el-descriptions-item label="客户姓名">{{ account?.customerName || '-' }}</el-descriptions-item>
      <el-descriptions-item label="客户编号">{{ account?.customerNo || '-' }}</el-descriptions-item>
      <el-descriptions-item label="账户状态">{{ account?.status === 'ACTIVE' ? '有效' : '暂停' }}</el-descriptions-item>
      <el-descriptions-item label="组合产品">{{ account?.productName || '-' }}</el-descriptions-item>
      <el-descriptions-item label="总资产">{{ money(account?.totalAsset) }}</el-descriptions-item>
      <el-descriptions-item label="可用资金">{{ money(account?.availableCash) }}</el-descriptions-item>
      <el-descriptions-item label="冻结资金">{{ money(account.frozenAmount) }}</el-descriptions-item>
      <el-descriptions-item label="开户时间">{{ account.createdAt?.replace('T', ' ') || '-' }}</el-descriptions-item>
    </el-descriptions>

    <el-alert v-if="record?.postings === null" type="warning" :closable="false" title="申购资金与退费暂时无法读取，请刷新账户重试。" />
    <PurchasePostings v-else :rows="record?.postings || []" />

    <section class="panel">
      <div class="section-title">当前持仓</div>
      <el-table :data="holdings" border>
        <el-table-column prop="fundCode" label="基金代码" width="120" />
        <el-table-column prop="fundName" label="基金名称" min-width="180" />
        <el-table-column label="份额" width="130" align="right">
          <template #default="{ row }">{{ number(row.shareAmount) }}</template>
        </el-table-column>
        <el-table-column label="市值" width="140" align="right">
          <template #default="{ row }">{{ money(row.marketValue) }}</template>
        </el-table-column>
      </el-table>
    </section>

    <section class="panel">
      <div class="section-title">持仓偏离分析</div>
      <el-alert :title="`最大偏离 ${percent(deviation?.maxDeviation)}，风险状态：${deviation?.riskStatus === 'WARNING' ? '需关注' : '正常'}`" type="info" show-icon />
      <el-table :data="deviation?.deviations || []" border class="sub-table">
        <el-table-column label="基金" min-width="170">
          <template #default="{ row }">
            <div>{{ row.fundName }}</div>
            <small v-if="row.fundCode" class="operation-muted">{{ row.fundCode }}</small>
          </template>
        </el-table-column>
        <el-table-column label="标准权重" width="110"><template #default="{ row }">{{ percent(row.standardWeight) }}</template></el-table-column>
        <el-table-column label="当前权重" width="110"><template #default="{ row }">{{ percent(row.currentWeight) }}</template></el-table-column>
        <el-table-column label="偏离（百分点）" width="136"><template #default="{ row }">{{ formatDecimal(Number(row.weightDeviation)*100) }}</template></el-table-column>
        <el-table-column label="偏离状态" width="120"><template #default="{ row }">{{ deviationText(row.deviationStatus) }}</template></el-table-column>
        <el-table-column label="建议方向" width="110"><template #default="{ row }">{{ directionText(row.adjustmentDirection) }}</template></el-table-column>
        <el-table-column label="建议金额" width="130" align="right"><template #default="{ row }">{{ money(row.adjustmentAmount) }}</template></el-table-column>
      </el-table>
    </section>

    <div class="actions">
      <el-button type="primary" :disabled="account?.status!=='ACTIVE'" @click="$router.push(`/operation/account-rebalance/create?accountId=${accountId}`)">发起账户调仓</el-button>
    </div>
    </template>
  </div>
</template>

<script setup lang="ts">
import PageBack from '@/components/common/PageBack.vue'
import { formatDecimal, formatMoney, formatYuan } from '@/utils/format'
import { computed } from 'vue'
import { useRecordDetail } from '../rebalance/useRecordDetail'
import PurchasePostings from './PurchasePostings.vue'
import { getPurchasePostings, analyzeWealthAccountDeviation, getWealthAccountDetail, getWealthAccountHoldings } from '@/api/accountRebalance'

const { id: accountId, record, loading } = useRecordDetail(async id => {
  const [account, holdings, deviation, postings] = await Promise.all([
    getWealthAccountDetail(id), getWealthAccountHoldings(id), analyzeWealthAccountDeviation(id),
    getPurchasePostings(id).then(res => res.data).catch(() => null),
  ])
  return { postings, account: account.data, holdings: holdings.data, deviation: deviation.data }
})
const account = computed(() => record.value?.account)
const holdings = computed(() => record.value?.holdings || [])
const deviation = computed(() => record.value?.deviation)

function money(value?: number | string | null) {
  if (value === null || value === undefined || value === '') return '-'
  return formatYuan(value)
}

function number(value?: number | string | null) {
  if (value === null || value === undefined || value === '') return '-'
  return formatMoney(value)
}

function percent(value?: number | string | null) {
  if (value === null || value === undefined || value === '') return '-'
  return `${formatDecimal(Number(value) * 100)}%`
}

function deviationText(value?: string) {
  return { OVERWEIGHT: '超配', UNDERWEIGHT: '低配', MISSING: '缺失', EXTRA: '额外持仓', MATCHED: '基本匹配', RESTRICTED: '交易受限' }[String(value || '')] || '-'
}

function directionText(value?: string) {
  return { BUY: '买入', SELL: '卖出', HOLD: '保持' }[String(value || '')] || '-'
}

</script>

<style scoped>
.operation-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.panel {
  background: #fff;
  border: 1px solid #e6edf5;
  border-radius: 10px;
  padding: 16px;
}

.section-title {
  font-size: 16px;
  font-weight: 700;
  margin-bottom: 12px;
}

.sub-table {
  margin-top: 12px;
}

.actions {
  display: flex;
  justify-content: flex-end;
}
</style>
