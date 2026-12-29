<template>
  <el-card shadow="never" class="operation-card" data-testid="account-screening">
    <template #header>
      <div class="screening-header">
        <strong class="operation-card-title">批量制单 · 当前持仓核对</strong>
        <span>可调资产 ¥{{ formatMoney(screening.matchedAsset) }}</span>
      </div>
    </template>
    <div class="standard">调仓前标准持仓：{{ screening.standardFunds.join('、') || '未配置' }}</div>
    <div v-if="screening.businessDay" class="standard">{{ screening.businessDay }} · 按各户实际持仓和可用现金试算，预留费用，扣除冻结和在途款。展开查看逐笔金额。</div>
    <el-alert v-if="screening.blockedReason" type="warning" show-icon :closable="false" :title="screening.blockedReason" />
    <el-tabs v-model="tab">
      <el-tab-pane :label="`入选账户（${screening.matched.length}）`" name="matched" />
      <el-tab-pane :label="`排除账户（${screening.excluded.length}）`" name="excluded" />
    </el-tabs>
    <el-table :data="screening[tab]" stripe max-height="340" :empty-text="tab === 'matched' ? '暂无入选账户' : '暂无排除账户'">
      <el-table-column v-if="tab === 'matched'" type="expand">
        <template #default="{ row }">
          <el-table :data="row.plannedTrades" size="small">
            <el-table-column label="成分基金" prop="fund" min-width="200" />
            <el-table-column label="当前市值（元）" align="right"><template #default="{row:leg}">{{ formatMoney(leg.current) }}</template></el-table-column>
            <el-table-column label="目标市值（元）" align="right"><template #default="{row:leg}">{{ formatMoney(leg.target) }}</template></el-table-column>
            <el-table-column label="方向" align="center" width="80"><template #default="{row:leg}">{{ rebalanceDirectionText(leg.side) }}</template></el-table-column>
            <el-table-column label="委托金额（元）" align="right"><template #default="{row:leg}">{{ formatMoney(leg.amount) }}</template></el-table-column>
            <el-table-column label="预计费用（元）" align="right"><template #default="{row:leg}">{{ formatMoney(leg.fee) }}</template></el-table-column>
          </el-table>
        </template>
      </el-table-column>
      <el-table-column label="财富账号" width="186">
        <template #default="{ row }">
          <el-button link type="primary" title="查看单户持仓偏离分析" @click="openAccount(row)">{{ row.accountNo }}</el-button>
        </template>
      </el-table-column>
      <el-table-column label="客户" prop="customerName" min-width="94" />
      <el-table-column v-if="tab === 'matched'" label="可调资产（元）" align="right" min-width="140">
        <template #default="{ row }">{{ formatMoney(row.allocatable) }}</template>
      </el-table-column>
      <el-table-column label="实际持仓" min-width="230">
        <template #default="{ row }">{{ row.heldFunds?.join('、') || '无正份额持仓' }}</template>
      </el-table-column>
      <el-table-column v-if="tab === 'excluded'" label="排除原因" min-width="206" prop="exclusionReason" />
      <el-table-column label="操作" width="114" fixed="right">
        <template #default="{ row }"><el-button link type="primary" @click="openAccount(row)">单户偏离分析</el-button></template>
      </el-table-column>
    </el-table>
  </el-card>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import type { AccountScreening, RebalanceTaskAccount } from '@/types/operation'
import { formatMoney, rebalanceDirectionText } from '@/utils/format'

const props = defineProps<{ screening: AccountScreening }>()
const router = useRouter()
const tab = ref<'matched' | 'excluded'>(props.screening.matched.length ? 'matched' : 'excluded')
function openAccount(row: RebalanceTaskAccount) {
  router.push(`/operation/wealth-accounts/${row.wealthAccountId}`)
}
</script>

<style scoped>
.screening-header { display: flex; flex-wrap: wrap; justify-content: space-between; gap: 8px; }
.standard { line-height: 1.7; }
</style>
