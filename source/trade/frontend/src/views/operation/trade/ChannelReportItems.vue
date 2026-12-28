<template>
  <el-table :data="items" size="small" :class="estimated ? 'report-preview' : 'receipt-items'">
    <el-table-column label="交割单 / 基金" min-width="124"><template #default="{row}">{{ row.deliveryNo }}<div>{{ row.fundCode }} · {{ ['SELL','REDEEM'].includes(row.direction)?'卖出':'买入' }}</div></template></el-table-column>
    <el-table-column label="回报结果" min-width="100"><template #default="{row}">{{ labels[row.result] }}<div v-if="row.reason">{{ failureReasonText(row.reason) }}</div></template></el-table-column>
    <el-table-column label="净值" align="right" min-width="96"><template #default="{row}">{{ formatDecimal(row.nav) }}</template></el-table-column>
    <el-table-column label="金额（元）" align="right" min-width="104"><template #default="{row}">{{ formatMoney(row.confirmedAmount) }}</template></el-table-column>
    <el-table-column label="确认份额" align="right" min-width="108"><template #default="{row}">{{ formatMoney(row.confirmedShare) }}</template></el-table-column>
    <el-table-column v-if="fees" :label="estimated ? '预计费用（元）' : '费用（元）'" align="right" min-width="112">
      <template #default="{row}">{{ fees[row.deliveryNo] == null ? '—' : formatMoney(fees[row.deliveryNo]) }}</template>
    </el-table-column>
  </el-table>
</template>
<script setup lang="ts">
import type { ChannelFees, ChannelLeg } from '@/utils/tradeChannel'
import { formatDecimal, failureReasonText, formatMoney } from '@/utils/format'
defineProps<{items: ChannelLeg[]; fees?: ChannelFees; estimated?: boolean}>()
const labels: Record<string,string> = {SUCCESS:'全部成交',PARTIAL_SUCCESS:'部分成交',FAILED:'失败'}
</script>
