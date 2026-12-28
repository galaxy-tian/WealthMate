<template>
  <el-card class="operation-card coverage" shadow="never" v-loading="loading">
    <div class="operation-card-title">按财富账户复算</div>
    <el-form class="operation-query-bar" label-position="top" @submit.prevent="load(1)">
      <el-form-item label="财富账号">
        <el-autocomplete v-model="accountNo" clearable placeholder="输入财富账号或片段" :trigger-on-focus="false"
          :fetch-suggestions="suggestAccounts" :debounce="200" @input="clearResult" @select="clearResult" />
      </el-form-item>
      <el-form-item><el-button type="primary" native-type="submit" :disabled="!accountNo || loading">复算</el-button></el-form-item>
    </el-form>
    <el-alert v-if="error" type="warning" :title="error" :closable="false" />
    <template v-if="result">
      <div class="result-line">
        <strong>{{ result.accountNo }}</strong>
        <span>完整 {{ result.newTraceCompleteCount }} 条 / 纳入 {{ result.newTraceTotalCount }} 条</span>
        <strong>{{ coverageText(result) }}</strong>
        <span>历史缺失流水 {{ result.historicalMissingFlowCount }} 条</span>
        <span>历史缺失费用 {{ result.historicalMissingFeeCount }} 条</span>
      </div>
      <p v-if="!result.newTraceTotalCount">分母为 0，接口默认值 {{ formatDecimal(result.newTraceCompleteRate) }}% 不代表实际覆盖率。</p>
      <template v-else>
        <el-table :data="result.records" row-key="flowNo" stripe>
          <el-table-column prop="flowNo" label="流水号" min-width="142" fixed />
          <el-table-column label="追踪字段" min-width="136">
            <template #default="{ row }"><span v-if="row.missing" class="operation-warning">缺{{ row.missing }}</span><el-tag v-else type="success">完整</el-tag></template>
          </el-table-column>
          <el-table-column label="流水类型" min-width="140"><template #default="{ row }">{{ flowTypeText(row.flowType) }}</template></el-table-column>
          <el-table-column label="交易单" min-width="128"><template #default="{ row }">{{ row.orderNo || row.tradeOrderId || '—' }}</template></el-table-column>
          <el-table-column label="交割单" min-width="128"><template #default="{ row }">{{ row.deliveryNo || row.deliveryOrderId || '—' }}</template></el-table-column>
          <el-table-column label="业务键" min-width="155" prop="businessKey" show-overflow-tooltip />
          <el-table-column label="来源类型" min-width="130" show-overflow-tooltip><template #default="{ row }">{{ toChineseBusinessText(row.sourceType) }}</template></el-table-column>
          <el-table-column label="幂等键" min-width="155" prop="idempotencyKey" show-overflow-tooltip />
        </el-table>
        <el-pagination :current-page="result.pageNo" :page-size="result.pageSize" :total="result.newTraceTotalCount"
          layout="total, prev, pager, next" @current-change="load" />
      </template>
    </template>
  </el-card>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import { getWealthAccounts } from '@/api/account'
import { getTraceCoverage } from '@/api/reconciliation'
import { formatDecimal, flowTypeText, toChineseBusinessText } from '@/utils/format'
import type { TraceCoverage } from '@/types/reconciliation'
import { coverageText } from './evidence'

const props = defineProps<{ includeTestData: boolean }>()
const accountNo = ref('')
const result = ref<TraceCoverage>()
const loading = ref(false)
const error = ref('')
let request = 0
async function suggestAccounts(text: string, done: (items: {value: string}[]) => void) {
  const keyword = text.trim()
  const mode = props.includeTestData
  if (!keyword) return done([])
  try {
    const response = await getWealthAccounts({keyword, includeTestData: mode, pageNo: 1, pageSize: 20})
    if (accountNo.value.trim() !== keyword || mode !== props.includeTestData) return
    done(response.data.records.flatMap(r => r.accountNo ? [{value: r.accountNo}] : []))
  } catch {
    done([])
  }
}
function clearResult() {
  ++request
  result.value = undefined
  loading.value = false
  error.value = ''
}
watch(() => props.includeTestData, clearResult)
async function load(pageNo: number) {
  if (!accountNo.value.trim()) return
  const current = ++request
  loading.value = true
  error.value = ''
  try {
    const response = await getTraceCoverage({accountNo: accountNo.value.trim(), pageNo, pageSize: 5, includeTestData: props.includeTestData})
    if (request === current) result.value = response.data
  } catch (e) {
    if (current === request) {
      result.value = undefined
      error.value = e instanceof Error ? e.message : '请求失败，请核对财富账号后重试'
    }
  } finally {
    if (current === request) loading.value = false
  }
}
</script>

<style scoped>
.coverage p, .coverage small { color: var(--el-text-color-secondary); font-size: 13px; line-height: 1.7; }
.result-line { display: flex; flex-wrap: wrap; align-items: center; gap: 12px 24px; padding: 16px; background: var(--el-color-primary-light-9); border-radius: 10px; }
.result-line strong { color: var(--el-color-primary); font-size: 18px; }
.coverage .el-pagination { justify-content: flex-end; margin-top: 16px; }
</style>
