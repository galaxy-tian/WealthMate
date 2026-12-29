<template>
  <section class="drift">
    <div class="title"><strong>持仓偏离 · {{ rows[0]?.accountNo }}</strong>
      <el-tag v-if="rows.length" :type="alert ? 'warning' : 'success'">{{ alert?'偏离超限':'阈值内' }}</el-tag>
    </div>
    <slot />
    <p v-if="rows.length">最大绝对偏离 {{ money(Math.abs(rows[0].deviation)) }} 个百分点 · 预警阈值 {{ money(rows[0].threshold) }} 个百分点</p>
    <el-table :data="rows" empty-text="暂无有效目标权重或账户资产" size="small">
      <el-table-column label="基金" min-width="148"><template #default="{row}">{{ row.fundName }}<br/>{{ row.fundCode }}</template></el-table-column>
      <el-table-column label="市值（元）" align="right" min-width="104"><template #default="{row}">{{ money(row.marketValue) }}</template></el-table-column>
      <el-table-column label="目标 / 实际" align="right" min-width="135"><template #default="{row}">{{ money(row.target) }}% / {{ money(row.actual) }}%</template></el-table-column>
      <el-table-column label="偏离（百分点）" align="right" min-width="115"><template #default="{row}"><span :class="{warn:Math.abs(row.deviation)>=row.threshold}">{{ row.deviation>0?'+':'' }}{{ money(row.deviation) }}</span></template></el-table-column>
    </el-table>
    <el-button v-if="link && alert" class="create" @click="$router.push({path:'/operation/account-rebalance/create',query:{accountId:rows[0].accountId}})">进入账户调仓</el-button>
  </section>
</template>
<script setup lang="ts">
import { computed } from 'vue'
import type { Drift } from '@/types/funding'
import { formatMoney as money } from '@/utils/format'
const props=defineProps<{rows:Drift[];link?:boolean}>()
const alert=computed(()=>props.rows.length>0 && Math.abs(props.rows[0].deviation)>=props.rows[0].threshold)
</script>
<style scoped>
.title{display:flex;align-items:center;gap:12px;flex-wrap:wrap}p{color:#566c84;margin:8px 0;font-size:13px;line-height:1.7}.warn{color:#a35c04;font-weight:600}.create{margin-top:16px}
</style>
