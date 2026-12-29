<template>
  <el-button link type="primary" @click="show">日终估值</el-button>
  <el-dialog v-model="visible" title="日终估值" width="min(760px, 94vw)" append-to-body>
    <p>按已确认的基金份额及所选日期净值计算账户市值。缺少成分净值的账户将保留原估值。产品按上一期净值和目标权重计算价格变动，已导入的历史净值不覆盖。已配置投顾费的账户同步计提当日费用，不扣款。</p>
    <p>指令业务日 {{ latest.day || "暂无" }}。估值更新后，业务日随新净值日期向前推进。交割按实际确认日入账。</p>
    <p>最新基金净值 {{ latest.nav || "暂无" }}　最近账户快照 {{ latest.account || "暂无" }}　最近产品净值 {{ latest.product || "暂无" }}</p>
    <div class="valuation-tools">
      <label>净值日期</label>
      <el-date-picker v-model="date" type="date" value-format="YYYY-MM-DD" :clearable="false" />
      <el-button type="primary" :disabled="!date" :loading="busy" @click="run">确认执行</el-button>
    </div>
    <p v-if="result" role="status">批次 {{ result.runId }}　更新账户 {{ result.accounts }} 个、产品 {{ result.products }} 个，市值变动 {{ formatMoney(result.marketChange) }} 元。未变 {{ result.unchanged }} 项，跳过 {{ result.issues.length }} 项。</p>
    <el-table :data="history" max-height="350" empty-text="暂无估值记录">
      <el-table-column type="expand">
        <template #default="{row}"><p class="issues">{{ row.issues || '本次无缺失项' }}</p></template>
      </el-table-column>
      <el-table-column prop="id" label="批次" width="68" />
      <el-table-column prop="date" label="净值日" min-width="115" />
      <el-table-column prop="accounts" label="账户更新" />
      <el-table-column prop="products" label="产品更新" />
      <el-table-column prop="unchanged" label="未变" />
      <el-table-column prop="skipped" label="跳过" />
    </el-table>
    <p>展开批次可查未处理原因。补充当日净值后可重新执行，已计入的市值变化不会重复入账。</p>
  </el-dialog>
</template>
<script setup lang="ts">
import { ref } from 'vue'
import http from '@/api/http'
import { formatMoney } from '@/utils/format'
import type { ApiResponse } from '@/types/common'
type History = { id: number; date: string; issues: string; accounts: number; products: number; unchanged: number; skipped: number }
type Result = {runId: number; marketChange: number; accounts: number; products: number; unchanged: number; issues: string[]}
const visible = ref(false)
const date = ref('')
const busy = ref(false)
const latest=ref<{day?:string;nav?:string;account?:string;product?:string}>({})
const history = ref<History[]>([])
const result = ref<Result>()
const url = '/api/operation/valuation'
async function show() {
  visible.value = true
  result.value = undefined
  await reload(true)
}
async function reload(initial=false) {
  const response = await http.get<unknown, ApiResponse<{businessDay:string; latest: string; latestAccount:string; latestProduct:string; history: History[]}>>(url)
  latest.value={day:response.data.businessDay,nav:response.data.latest,account:response.data.latestAccount,product:response.data.latestProduct}
  history.value = response.data.history
  if (initial) date.value = response.data.latest
}
const emit = defineEmits(['completed'])
async function run() {
  if (busy.value || !date.value) return
  busy.value = true
  result.value = undefined
  try {
    const response = await http.post<unknown, ApiResponse<Result>>(url, {date:date.value}, {timeout:60000})
    result.value = response.data
    emit('completed')
    await reload()
  } finally {
    busy.value = false
  }
}
</script>
<style scoped>
.valuation-tools {display:flex;gap:12px;align-items:center;flex-wrap:wrap;margin:18px 0}
.issues {white-space:pre-line;line-height:1.8;margin:0 20px}
p {line-height:1.6}
</style>
