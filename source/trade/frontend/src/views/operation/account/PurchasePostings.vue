<template>
  <section v-if="groups.length" class="postings" data-testid="purchase-postings">
    <header>
      <h3>申购资金与退费</h3>
      <span class="muted">最近 10 笔原申购 · 金额单位为元</span>
    </header>
    <article v-for="{ origin, retries, filled, originalNet, net, principalMismatch } in groups" :key="origin.orderId">
      <div class="line">
        <router-link :to="orderLink(origin)">原单 {{ origin.orderNo }}</router-link>
        <el-tag size="small" effect="light">{{ stateName(origin.status) }}</el-tag>
        <span class="muted">仅统计已确认成交和已入账的资金流水</span>
      </div>
      <dl>
        <div><dt>原申购金额</dt><dd>{{ formatMoney(origin.requested) }}</dd></div>
        <div><dt>首次成交</dt><dd>{{ formatMoney(origin.filled) }}</dd></div>
        <div>
          <dt>未成交本金</dt>
          <dd v-if="origin.released > 0">{{ formatMoney(origin.released) }} <small>已释放</small></dd>
          <dd v-else>{{ origin.pending ? '待交割' : '—' }}</dd>
        </div>
        <div>
          <dt>申购费退还</dt>
          <dd v-if="origin.refunded > 0">{{ formatMoney(origin.refunded) }} <small>已退还</small></dd>
          <dd v-else>{{ origin.feeMismatch ? '待核对' : '—' }}</dd>
        </div>
      </dl>
      <div class="line">
        <span>原单已扣 {{ formatMoney(origin.charged) }} 元</span>
        <strong v-if="originalNet != null">原单净收 {{ formatMoney(originalNet) }} 元</strong>
        <span v-if="origin.releaseNos" class="muted">本金释放流水 {{ origin.releaseNos }}</span>
        <span v-if="origin.refundNos" class="muted">退费流水 {{ origin.refundNos }}</span>
      </div>
      <div v-for="retry in retries" :key="retry.orderId" class="line retry">
        <router-link :to="orderLink(retry)">补单 {{ retry.orderNo }}</router-link>
        <template v-if="retry.pending">
          <el-tag type="warning">待交割</el-tag>
          <span v-if="retry.reserved > 0">重新冻结 {{ formatMoney(retry.reserved) }} 元</span>
          <span v-else class="warning">冻结凭证待核对</span>
          <router-link :to="{ path: '/operation/settlements', query: { orderNo: retry.orderNo, orderId: retry.orderId, result: 'PENDING' } }">查看待交割单</router-link>
        </template>
        <template v-else>
          <span>{{ stateName(retry.status) }}</span>
          <span v-if="retry.filled != null">补单成交 {{ formatMoney(retry.filled) }} 元</span>
          <span v-if="retry.released > 0">已释放 {{ formatMoney(retry.released) }} 元</span>
        </template>
        <span v-if="retry.charged > 0">补收 {{ formatMoney(retry.charged) }} 元</span>
        <span v-else-if="retry.pending">尚未补收申购费</span>
        <router-link v-if="retry.errorId" :to="`/operation/trade-errors/${retry.errorId}`">差错 {{ retry.errorNo }}</router-link>
        <span v-if="retry.handleStatus === 'RESOLVED'">已解决</span>
        <span v-else-if="retry.handleStatus === 'RESUBMITTED' && retry.status === 'CONFIRMED'" class="warning">请回差错详情核对并标记解决</span>
      </div>
      <div v-if="retries.length" class="line total">
        <strong>累计成交 {{ formatMoney(filled) }} 元</strong>
        <strong v-if="net != null">累计净收 {{ formatMoney(net) }} 元</strong>
        <span class="muted">含本次申购的原单和全部补单</span>
      </div>
      <p v-if="principalMismatch || net == null" class="warning">{{ principalMismatch ? '本金冻结、释放与成交金额待核对。' : '' }}{{ net == null ? '申购费凭证与流水待核对。' : '' }}</p>
    </article>
  </section>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import type { PurchasePosting } from '@/api/accountRebalance'
import { formatMoney } from '@/utils/format'
import { stateName } from '../trade/orderReview'
import { purchaseGroups } from '../trade/purchaseFees'

const props = defineProps<{ rows: PurchasePosting[] }>()
const route = useRoute()
const groups = computed(() => purchaseGroups(props.rows))
const orderLink = (row: PurchasePosting) => ({ path: `/operation/trades/${row.orderId}`, query: { back: route.fullPath } })
</script>

<style scoped>
.postings { background: var(--zh-surface); border: 1px solid var(--zh-line); border-radius: var(--zh-radius); padding: 16px; color: var(--zh-text); font-size: 14px; font-variant-numeric: tabular-nums; }
header, .line { display: flex; align-items: center; gap: 8px 20px; flex-wrap: wrap; line-height: 22px; overflow-wrap: anywhere; }
header { justify-content: space-between; }
h3 { margin: 0; font-size: 16px; }
article { margin-top: 12px; }
article + article { border-top: 1px solid var(--zh-line); padding-top: 12px; }
dl { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(155px, 100%), 1fr)); gap: 12px; margin: 12px 0; padding: 12px 16px; border-radius: 8px; background: var(--zh-page); }
dd { margin: 4px 0 0; font-size: 19px; font-weight: 600; overflow-wrap: anywhere; }
small { font-size: 13px; color: var(--zh-success); }
dt, .muted { color: var(--zh-muted); font-size: 13px; }
a, a:visited { color: var(--zh-primary); font-weight: 600; text-decoration: none; }
a:hover, a:focus-visible { text-decoration: underline; }
.retry, .total { margin-top: 12px; }
.total { border-top: 1px solid var(--zh-line); padding-top: 12px; }
.warning { color: var(--zh-warning); }
</style>
