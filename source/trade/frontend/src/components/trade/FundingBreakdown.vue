<template>
  <div class="receivable">
    <div class="metrics">
      <div><span>应收净额（元）</span><b>{{ fmt(summary.net) }}</b></div>
      <div><span>累计到账（元）</span><b>{{ fmt(summary.paid) }}</b></div>
      <div><span>剩余在途（元）</span><b :class="{waiting:summary.remaining > 0}">{{ fmt(summary.remaining) }}</b></div>
      <div><span>账户可用（元）</span><b>{{ fmt(summary.availableCash) }}</b></div>
    </div>
    <p v-if="summary.remaining > 0">在途款计入总资产，暂不可用于买入。预计日期不代表实际到账。</p>
    <article v-for="line in summary.lines" :key="line.deliveryId">
      <div class="heading"><strong>{{ line.deliveryNo }} · {{ line.fundCode }}</strong>
        <el-tag :type="line.remaining > 0 ? 'warning':'success'">{{ line.remaining > 0 ? line.paid > 0 ? '部分到账' : '在途' : '已全部到账' }}</el-tag>
      </div>
      <div>成交 {{ fmt(line.gross) }} − 实扣费用 {{ fmt(line.fee) }} = 应收 {{ fmt(line.net) }} 元</div>
      <div>份额确认 {{ line.confirmedOn }} · 预计到账 {{ line.dueOn || '待补充日历' }} · 该笔剩余 {{ fmt(line.remaining) }} 元</div>
      <div v-for="r in line.receipts" :key="r.voucher" class="entry">{{ r.paidOn }} · {{ r.voucher }} · 到账 {{ fmt(r.amount) }} 元 · 流水 {{ r.flowNo }}</div>
      <slot :line="line" />
    </article>
  </div>
</template>
<script setup lang="ts">
import type { FundingSummary } from '@/types/funding'
import { formatMoney as fmt } from '@/utils/format'
defineProps<{summary:FundingSummary}>()
</script>
<style scoped>
.receivable { font-size:14px; font-variant-numeric:tabular-nums; line-height:1.85; overflow-wrap:anywhere; color:#334863 }
.metrics { display:grid;grid-template-columns:repeat(auto-fit,minmax(136px,1fr));gap:12px;background:#f2f7ff;border-radius:10px;padding:16px 16px }
.metrics span, p { color:#566c84;font-size:13px;margin:8px 0 0 }
.metrics b { display:block;font-size:19px;line-height:1.4;color:#102f55 }
.metrics .waiting { color:#a35c04 }
article { padding-top:16px }
article+article {border-top:1px solid #e1eaf4;margin-top:16px}
.entry { color:#086753; font-size:13px }
.heading {display:flex;gap:12px;align-items:center;flex-wrap:wrap;margin-bottom:4px}
</style>
