<template>
  <div class="client-flow-page trade-confirm" v-loading="loading">
    <div class="flow-title-row">
      <div><h1>组合{{ action }}确认</h1><p><template v-if="info?.schedule?.tradeDate">预计按 {{ info.schedule.tradeDate }} 的基金净值计价。</template>核对账户、{{ buy ? '买入金额' : '赎回份额' }}与费用后提交委托。</p></div>
      <el-button @click="router.push(buy ? '/portfolios' : '/client/positions')">{{ buy ? '投顾组合' : '我的持仓' }}</el-button>
    </div>
    <el-card v-if="receipt" shadow="never" class="flow-card">
      <el-result icon="success" :title="`委托${receipt.statusLabel || '已受理'}`" :sub-title="`${receipt.productName} · ${receipt.orderNo}`">
        <template #extra>
          <p>请求号 {{ receipt.clientRequestId }}</p>
          <el-button type="primary" @click="router.push(`/client/orders/${receipt.orderId}`)">查看委托详情</el-button>
          <el-button @click="router.push('/client/orders')">委托查询</el-button>
        </template>
      </el-result>
    </el-card>
    <el-card v-else-if="pending" shadow="never" class="flow-card">
      <h2>{{ busy ? '正在核对委托' : '上次提交的结果待核实' }}</h2>
      <p>{{ pending.name }} · {{ pending.quantity }} {{ buy ? '元' : '份' }} · 账户 {{ pending.accountId }}</p>
      <p>请求号 {{ pending.clientRequestId }}</p>
      <p>请先查询处理结果。若未找到，可按原请求号重试，不要重新下单。</p>
      <el-button type="primary" :disabled="busy" @click="send(true)">查询处理结果</el-button>
      <el-button :disabled="busy" @click="send(false)">重试原申请</el-button>
    </el-card>
    <el-empty v-else-if="!loading && !accountId" :description="issue || '当前组合暂无可用的财富账户'">
      <el-button v-if="buy && productId && !issue" type="primary" @click="go('open-account')">去开户</el-button>
      <el-button v-else @click="init">重新加载</el-button>
    </el-empty>
    <div v-else-if="accountId" class="confirm-grid">
      <div class="panels">
        <el-card class="flow-card" shadow="never">
          <div class="product-line"><h2>{{ account?.productName }}</h2><ProductRiskBadge :value="account?.riskLevel" />
            <el-button link type="primary" @click="router.push(`/portfolios/${productId}`)">查看组合详情</el-button>
          </div>
          <div class="inputs">
            <div><label for="trade-entry">{{ buy ? '买入金额' : '赎回份额' }}</label>
              <el-input v-model="quantity" id="trade-entry" size="large" inputmode="decimal" :placeholder="buy ? '请输入买入金额' : '请输入赎回份额'" @keyup.enter="preview">
                <template #append>{{ buy ? '元' : '份' }}</template>
              </el-input>
              <p v-if="quantity && invalid" class="error">{{ invalid }}</p>
              <p v-else-if="info && buy">{{ info.appendPurchase ? '最低追加' : '首购起点' }} {{ money(info.appendPurchase ? info.minAppendAmount : info.minBuyAmount) }}</p>
              <p v-else-if="info">最低赎回金额 {{ money(info.minRedeemAmount) }}</p>
            </div>
            <div><label>财富账户</label>
              <el-select v-model="accountId" size="large" aria-label="财富账户">
                <el-option v-for="a in accounts" :key="a.accountId" :label="`${a.productName} · ${a.accountId}`" :value="a.accountId" />
              </el-select>
              <p v-if="info">{{ info.accountNo }} <template v-if="buy">· 可用 {{ money(info.availableCash) }}</template></p>
            </div>
          </div>
          <div v-if="info && !buy" class="capacity">
            <div>持有份额<b>{{ units(info.holdingShare) }}</b></div><div>在途份额<b>{{ units(info.pendingShare) }}</b></div>
            <div>可赎份额<b>{{ units(info.availableShare) }}</b></div>
            <el-button link type="primary" :disabled="!info.availableShare" @click="quantity = String(info.availableShare)">全部可赎</el-button>
          </div>
          <el-button type="primary" plain :loading="previewing" :disabled="!!invalid" @click="preview">预览{{ action }}</el-button>
          <span v-if="issue" class="error" role="alert"> {{ issue }}</span>
        </el-card>
        <el-card v-if="info" class="flow-card" shadow="never">
          <template #header>交易条件</template>
          <div v-if="!buy" class="warning">
            仅限本人存量持仓退出，实际到账按交易日净值和确认份额计算。
            <div v-for="note in (quote || info)?.notices" :key="note">{{ note }}</div>
          </div>
          <div v-if="buy" class="checks">
            <el-tag v-for="item in checks" :key="item.name" :type="item.ok ? 'success' : 'warning'">{{ item.name }} · {{ item.ok ? '已完成' : '待补办' }}</el-tag>
          </div>
        </el-card>
        <el-card class="flow-card" shadow="never">
          <template #header>基金{{ buy ? '分配' : '卖出' }}明细</template>
          <el-table :data="quote?.allocations || []" empty-text="预览后可查看各基金的预计交易明细">
            <el-table-column label="成分基金" min-width="160"><template #default="{row}">{{ row.fundName }}<div class="code">{{ row.fundCode }}</div></template></el-table-column>
            <el-table-column label="预计金额（元）" min-width="128" align="right"><template #default="{row}">{{ formatMoney(row.amount) }}</template></el-table-column>
            <el-table-column label="预计基金份额" min-width="128" align="right"><template #default="{row}">{{ units(row.shares) }}</template></el-table-column>
            <el-table-column v-if="Object.keys(quote?.componentRates || {}).length" label="预计费用（元）" min-width="115" align="right"><template #default="{row}">{{ formatMoney(quote?.componentFees?.[row.fundId]) }}</template></el-table-column>
          </el-table>
          <p>各基金份额按各自净值计算，不可直接相加作为组合份额。</p>
        </el-card>
      </div>
      <el-card class="flow-card summary" shadow="never">
        <template #header>{{ action }}摘要</template>
        <div v-if="!buy" class="line">参考净值<b>{{ info?.referenceNav == null ? '—' : formatMoney(info.referenceNav) }}</b></div>
        <div v-if="!buy" class="line">净值日期<b>{{ info?.navDate || '—' }}</b></div>
        <div class="line">{{ buy ? '买入本金' : '估算金额' }}<b>{{ money(quote?.amount) }}</b></div>
        <div class="line">{{ buy ? '申购' : '赎回' }}费率<b>{{ formatFeeRate(info?.feeRate) }}</b></div>
        <div class="line">预计费用<b>{{ money(quote?.estimatedFee) }}</b></div>
        <div class="line total">{{ buy ? '预计占用' : '预计净到账' }}<b>{{ money(buy ? quote?.estimatedTotalDebit : quote?.estimatedConfirmAmount) }}</b></div>
        <template v-if="info?.schedule">
          <div class="line">受理截点（北京时间）<b>{{ info.schedule.cutoff }}</b></div>
          <div class="line">预计交易日<b>{{ info.schedule.tradeDate }}</b></div>
          <div class="line">预计确认日<b>{{ info.schedule.confirmDate || '待补充日历' }}</b></div>
          <p>{{ info.schedule.reason }}。以实际提交时间为准。</p>
        </template>
        <p>{{ info?.estimatedProcessTime }}</p>
        <p v-if="quote && Object.keys(quote.componentRates || {}).length">{{ quote.feeDescription }}</p>
        <p v-for="note in buy ? quote?.notices : []" :key="note">{{ note }}</p>
        <div v-if="quote?.blockingReasons?.length" class="warning" role="alert">
          <div v-for="reason in quote.blockingReasons" :key="reason">{{ reason }}</div>
          <el-button v-if="buy && !quote.suitabilityPassed" link type="primary" @click="go('risk-assessment')">风险测评</el-button>
          <el-button v-if="buy && !quote.suitabilityPassed" link type="primary" @click="go('suitability')">适当性检查</el-button>
          <el-button v-if="buy && (!quote.agreementsSigned || !quote.identityVerified)" link type="primary" @click="go('agreement-sign')">身份验证与协议签署</el-button>
        </div>
        <p class="warning">{{ buy ? '受理后冻结本金并扣取申购费。市场有风险，组合收益不保证。' : '申请后占用可赎份额，交割前不增加可用现金。估算金额不代表实际到账。' }}</p>
        <el-checkbox v-model="agreed" :disabled="!quote?.allowSubmit">我已核对交易信息并知悉风险</el-checkbox>
        <el-button class="submit" size="large" type="primary" :disabled="!canSubmit" @click="confirm">确认{{ action }}</el-button>
      </el-card>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { isAxiosError } from 'axios'
import ProductRiskBadge from '@/components/product/ProductRiskBadge.vue'
import { getClientPositions } from '@/api/clientC2'
import { getPortfolioHoldings } from '@/api/portfolio'
import { findTradeResult, previewClientPurchase, previewClientRedemption, submitClientPurchase, submitClientRedemption } from '@/api/trade'
import { useUserStore } from '@/stores/user'
import { formatMoney } from '@/utils/format'
import { formatFeeRate, inputError, requestId, units, type ClientTradeMode } from '@/utils/clientTrade'
import type { ClientTradePreviewResponse, ClientTradeSubmitResponse } from '@/types/trade'
import type { ClientPositionListItem } from '@/types/clientC2'

const props = defineProps<{ mode: ClientTradeMode }>()
const route = useRoute(), router = useRouter(), user = useUserStore()
const buy = props.mode === 'PURCHASE'
const action = buy ? '买入' : '赎回'
const loading = ref(false), previewing = ref(false), busy = ref(false), agreed = ref(false)
const issue = ref(''), quantity = ref('')
const accounts = ref<ClientPositionListItem[]>([])
const accountId = ref<number>(), productId = ref<number>()
const account = computed(() => accounts.value.find(a => a.accountId === accountId.value))
const quote = ref<ClientTradePreviewResponse>(), info = ref<ClientTradePreviewResponse>()
const receipt = ref<ClientTradeSubmitResponse>()
type Submission = { ruleRevision?: number; accountId: number; productId: number; quantity: number; name: string; clientRequestId: string }
const pending = ref<Submission>()
const storageKey = computed(() => `zh.trade.${user.userId}.${props.mode}`)
const invalid = computed(() => inputError(props.mode, quantity.value))
const canSubmit = computed(() => !invalid.value && quote.value?.allowSubmit && agreed.value && !busy.value && !pending.value && !previewing.value)
const checks = computed(() => [
  { name: '身份验证', ok: info.value?.identityVerified }, { name: '有效测评与适当性', ok: info.value?.suitabilityPassed }, { name: '必签协议', ok: info.value?.agreementsSigned },
])
const money = (n?: number) => n == null ? '—' : `${formatMoney(n)} 元`
const go = (name: string) => router.push({ path: `/client/${name}`, query: { productId: productId.value } })
let generation = 0, revision = 0
function invalidate() {
  revision++
  quote.value = undefined
  previewing.value = agreed.value = false
  issue.value = ''
}
watch(quantity, invalidate, { flush: 'sync' })
watch(accountId, () => {
  info.value = undefined
  invalidate()
  if (accountId.value) void preview(true)
}, { flush: 'sync' })
async function init() {
  const current = ++generation
  loading.value = true
  busy.value = false
  receipt.value = pending.value = undefined
  accountId.value = undefined
  accounts.value = []
  quantity.value = ''
  invalidate()
  try {
    if (!user.userId) throw new Error('请先登录')
    const saved = sessionStorage.getItem(storageKey.value)
    if (saved) { pending.value = JSON.parse(saved); return }
    const product = Number(route.query.productId), id = Number(route.query.accountId), fund = Number(route.query.fundId)
    if (['productId','accountId','fundId'].some(k => k in route.query && !/^[1-9]\d*$/.test(String(route.query[k])))) throw new Error('组合或账户参数无效')
    productId.value = product || undefined
    const positions: ClientPositionListItem[] = []
    for (let pageNo = 1; ; pageNo++) {
      const { data } = await getClientPositions({ pageNo, pageSize: 100 })
      if (generation !== current) return
      positions.push(...data.records)
      if (!data.records.length || positions.length >= data.total) break
    }
    let options = positions.filter(p => (!product || p.productId === product) && (!id || p.accountId === id))
    if (fund) {
      const matching = []
      for (const item of options) {
        const { data } = await getPortfolioHoldings(item.productId)
        if (generation !== current) return
        if (data.some(h => Number(h.fundId) === fund)) matching.push(item)
      }
      options = matching
    }
    if (id && !options.length) throw new Error('未找到匹配的本人账户和组合')
    if (!product && !id && !fund) throw new Error('请先选择需要交易的组合')
    if (fund && !options.length) throw new Error('没有包含该基金的已开户组合，请先选择投顾组合')
    accounts.value = options
    if (options.length) accountId.value = options[0].accountId
  } catch (e) {
    if (generation === current) issue.value = (e as Error).message
  } finally { if (current === generation) loading.value = false }
}
async function preview(initial: boolean | Event = false) {
  if (!account.value || (initial !== true && invalid.value)) return
  invalidate()
  const current = revision
  productId.value = account.value.productId
  const value = initial === true ? 0 : Number(quantity.value)
  previewing.value = true
  try {
    const { data } = buy ? await previewClientPurchase({ productId: productId.value, accountId: accountId.value, amount: value })
      : await previewClientRedemption({ positionId: account.value.accountId, shares: value })
    if (revision !== current) return
    info.value = data
    if (initial !== true) quote.value = data
  } catch (e) { if (revision === current) issue.value = (e as Error).message }
  finally { if (revision === current) previewing.value = false }
}
function confirm() {
  if (!canSubmit.value || !account.value || !quote.value) return
  pending.value = { productId: account.value.productId, accountId: account.value.accountId, name: account.value.productName,
    quantity: Number(quantity.value), ruleRevision: quote.value.ruleRevision, clientRequestId: requestId() }
  sessionStorage.setItem(storageKey.value, JSON.stringify(pending.value))
  void send(false)
}
async function send(lookup: boolean) {
  if (busy.value || !pending.value) return
  const current = generation, key = storageKey.value
  const { productId, accountId, quantity, clientRequestId, ruleRevision } = pending.value
  busy.value = true
  try {
    const { data } = lookup ? await findTradeResult(props.mode, clientRequestId)
      : buy ? await submitClientPurchase({ productId, accountId, amount: quantity, clientRequestId, ruleRevision })
        : await submitClientRedemption({ positionId: accountId, shares: quantity, clientRequestId, ruleRevision })
    if (!data?.orderId || current !== generation) return
    receipt.value = data
    sessionStorage.removeItem(key)
    pending.value = undefined
  } catch (e) {
    // A lost reply is not a rejection. Never allocate another id for an uncertain outcome.
    if (current === generation && !lookup && !isAxiosError(e)) {
      sessionStorage.removeItem(key)
      pending.value = undefined
      const message = (e as Error).message
      if (!account.value) await init()
      else invalidate()
      issue.value = message
    }
  } finally { if (current === generation) busy.value = false }
}
watch([() => route.fullPath, () => user.userId], init, { immediate: true })
onBeforeUnmount(() => { generation++; revision++ })
</script>

<style scoped>
.trade-confirm .flow-card { border-radius:var(--zh-radius); box-shadow:var(--zh-shadow); border-color:var(--zh-line) }
.confirm-grid { display:grid; grid-template-columns:minmax(0, 1fr) minmax(320px, 31%); gap:var(--zh-gap); align-items:start }
.panels { display:grid; min-width:0; grid-template-columns:minmax(0,1fr); gap:var(--zh-gap) }
.product-line,.checks,.capacity,.line { display:flex; align-items:center; gap:12px; flex-wrap:wrap }
.product-line h2 { font-size:19px; margin:0; color:var(--zh-text) }
.product-line .el-button { margin-left:auto }
.inputs { display:grid; grid-template-columns:repeat(2,minmax(0,1fr)); gap:16px; margin:24px 0 12px }
.inputs label { display:block; font-weight:600; margin-bottom:8px }
.trade-confirm p,.code { font-size:13px; color:var(--zh-muted); line-height:1.7; margin:8px 0; overflow-wrap:anywhere }
.capacity { background:var(--zh-page); border-radius:8px; padding:16px; margin-bottom:16px; justify-content:space-between; font-size:13px; color:var(--zh-muted) }
.capacity b { display:block; font-size:17px; color:var(--zh-text); margin-top:8px }
.line { color:var(--zh-muted); justify-content:space-between; padding:12px 0 }
.line b { color:var(--zh-text); text-align:right; font-variant-numeric:tabular-nums }
.line.total { border-top:1px solid var(--zh-line); margin-top:8px; padding-top:20px }
.line.total b { color:var(--zh-primary); font-size:22px }
.trade-confirm .warning { color:var(--zh-warning); background:#fff8ec; padding:12px; border-radius:8px; font-size:13px; line-height:1.8 }
.trade-confirm .error { color:var(--zh-danger); font-size:13px }
.submit { width:100%; margin:16px 0 0 }
@media(max-width:1080px){.confirm-grid{grid-template-columns:minmax(0,1fr)}}
@media(max-width:640px){.inputs{grid-template-columns:minmax(0,1fr)}}
</style>
