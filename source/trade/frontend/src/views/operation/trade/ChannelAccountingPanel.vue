<template>
  <section class="accounting" aria-label="交割与账户资金">
    <div class="headline">
      <strong>{{ title }}</strong>
      <span v-if="single && single.shares != null && single.confirmed != null">
        申请 {{ formatMoney(single.shares) }} 份 · 确认 {{ formatMoney(single.confirmed) }} 份
      </span>
    </div>
    <p v-if="detail.settlement?.netProceeds != null" class="calculation">
      成交 {{ formatMoney(detail.settlement.saleAmount) }} 元 − 实扣费用 {{ formatMoney(detail.actualFee) }} 元
      = <b>{{ detail.funding ? '应收净额' : '净到账' }} {{ formatMoney(detail.settlement.netProceeds) }} 元</b>
    </p>
    <p v-else-if="detail.orderStatus === 'FAILED'">成交 0.00 元，未产生交割扣费。</p>
    <template v-if="detail.state === 'WAIT_NAV'">
      <p v-for="gap in detail.navGaps" :key="gap.fundCode" class="warning">
        基金 {{ gap.fundCode }} 在交易日 {{ detail.tradeDate }} 缺少净值，{{ navHistory(gap.latestDate) }}。
      </p>
      <p v-if="!detail.navGaps?.length">交易日 {{ detail.tradeDate }} 的净值待重新核对。</p>
      <p>回报净值不能替代统一行情。核对通过前保留原回报，暂不交割入账。</p>
    </template>
    <p v-for="error in detail.settlement?.exceptions" :key="error.errorNo" class="warning">
      基金 {{ error.fundCode }} · 未成交 {{ isSale(error.direction) && error.failedShare != null ? `${formatMoney(error.failedShare)} 份` : `${formatMoney(error.failedAmount)} 元` }}
      已转入差错 {{ error.errorNo }}{{ error.status === 'OPEN' ? '（待处理）' : '' }}
    </p>
    <p v-if="detail.funding" class="calculation">本单累计到账 {{ formatMoney(detail.funding.paid) }} 元 · 剩余在途 {{ formatMoney(detail.funding.remaining) }} 元
      <el-button link type="primary" @click="$router.push({path:'/operation/funding',query:{keyword:detail.orderNo}})">核对到账</el-button></p>
    <dl>
      <div v-if="detail.settlement?.netProceeds == null">
        <dt>本单实扣费用（元）</dt><dd>{{ detail.actualFee == null ? '—' : formatMoney(detail.actualFee) }}</dd>
      </div>
      <div><dt>{{ detail.accountNo }} 当前可用资金（元）</dt><dd>{{ formatMoney(detail.availableCash) }}</dd></div>
      <div><dt>账户当前总资产（元）</dt><dd>{{ formatMoney(detail.totalAsset) }}</dd></div>
    </dl>
  </section>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import type { ChannelDetail } from '@/utils/tradeChannel'
import { formatMoney } from '@/utils/format'

const props = defineProps<{detail: ChannelDetail}>()
const isSale = (side: string) => ['SELL', 'REDEEM'].includes(side)
const single = computed(() => {
  const { items, settlement } = props.detail
  if (items.length !== 1 || !isSale(items[0].direction)) return
  const line = settlement?.lines.find(line => line.deliveryNo === items[0].deliveryNo)
  return {shares: items[0].shares, confirmed: line?.shares}
})
const title = computed(() => {
  const {state, orderStatus} = props.detail
  if (state === 'WAIT_NAV') return '等待统一净值 · 尚未入账'
  if (state === 'CANCELLED') return '指令已撤销'
  if (orderStatus === 'FAILED') return '失败回报已登记'
  if (orderStatus === 'PARTIAL_CONFIRMED') return '部分成交已入账'
  if (orderStatus === 'CONFIRMED') return state === 'MANUAL' ? '人工交割已入账' : '成交已入账'
  return '等待交割确认'
})
function navHistory(date?: string | null) {
  if (!date) return '该基金暂无统一净值记录'
  return date < props.detail.tradeDate ? `该基金统一净值仅到 ${date}` : `该基金最新统一净值日期为 ${date}`
}
</script>

<style scoped>
.accounting { border:1px solid var(--zh-line); border-radius:var(--zh-radius); padding:16px 16px; color:var(--zh-text); font-size:14px; line-height:1.65; }
.headline { display:flex; flex-wrap:wrap; justify-content:space-between; gap:4px 16px; }
.headline strong { font-size:15px; }
.headline span, dt { color:var(--zh-muted); }
p { margin:8px 0 0; }
.calculation b { color:var(--el-color-primary); white-space:nowrap; }
.warning { color:#97520b; overflow-wrap:anywhere; }
dl { display:flex; flex-wrap:wrap; gap:12px 20px; margin:12px 0 0; padding-top:12px; border-top:1px solid var(--zh-line); }
dl div { flex:1 1 auto; }
dt { font-size:12px; }
dd { margin:2px 0 0; font-size:19px; font-weight:650; line-height:1.3; }
</style>
