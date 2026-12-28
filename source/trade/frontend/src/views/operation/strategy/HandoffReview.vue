<script setup lang="ts">
import { computed } from 'vue'
import { formatDecimal, riskText } from '@/utils/format'
import type { Packet, Fund } from './handoff'
const props = defineProps<{packet: Packet; funds: Record<string, Fund>}>()
const signal = computed(() => props.packet.body.signal)
const rows = computed(() => props.packet.body.basket.items.map(item => ({
  ...item, ...props.funds[item.code], grade: signal.value?.grades.find(g => g.code === item.code),
})))
const risk = computed(() => Math.max(...rows.value.map(r => r.risk)))
const percent = (value: number) => formatDecimal(value / 10000) + '%'
const assetNames: Record<string, string> = { EQUITY: '权益', FIXED_INCOME: '固收', COMMODITY: '商品', OVERSEAS: '海外', OTHER: '混合及其他' }
</script>
<template>
  <section class="sheet">
    <div class="line">
      <div><h3>{{ packet.body.basket.name }}</h3><small>{{ packet.body.release }}　·　版本 {{ packet.digest.slice(0, 12) }}</small></div>
      <div class="line"><el-tag effect="plain">{{ rows.length }} 只基金</el-tag><el-tag type="info">最高成分风险：{{ riskText(risk) }}</el-tag></div>
    </div>
    <div v-if="signal" class="signal">
      <strong>{{ signal.factor.name }} · v{{ signal.factor.version }}</strong>
      <span>{{ signal.direction === 'HIGH' ? '高值优先' : '低值优先' }}</span>
      <span>观测日 {{ signal.asOf }}</span>
      <span>回测区间 {{ signal.start }} 至 {{ signal.end }}</span>
    </div>
    <div class="scroll">
      <table>
        <thead><tr><th>基金代码</th><th>基金名称</th><th>资产类别</th><th>风险</th><th>原权重</th>
          <template v-if="signal"><th>因子值{{ signal.factor.unit ? `（${signal.factor.unit}）` : '' }}</th><th>组内评分</th><th>目标权重</th></template>
        </tr></thead>
        <tbody><tr v-for="row in rows" :key="row.code">
          <td>{{ row.code }}</td><td>{{ row.name || '本机缺少该基金' }}</td><td>{{ assetNames[row.asset] || '—' }}</td><td>{{ riskText(row.risk) }}</td><td>{{ percent(row.ppm) }}</td>
          <template v-if="row.grade"><td :title="row.grade.value">{{ formatDecimal(row.grade.value) }}</td><td>{{ formatDecimal(row.grade.score) }}</td>
            <td><strong>{{ percent(row.grade.ppm) }}</strong></td></template>
        </tr></tbody>
      </table>
    </div>
    <el-alert v-if="signal && rows.some(r => (r.grade?.ppm || 0) > 200000)" type="warning" :closable="false" title="部分单只基金目标权重高于 20%，提交前请复核集中度。" />
  </section>
</template>
<style scoped>
.sheet { display:grid; min-width:0; gap:16px; color:var(--el-text-color-primary); }
.line,.signal { display:flex; align-items:center; gap:12px; flex-wrap:wrap; justify-content:space-between; }
h3 { font-size:17px; margin:0 0 8px; font-weight:600; }
p,small { color:var(--el-text-color-regular); margin:0; font-size:13px; line-height:1.6; }
.signal { justify-content:flex-start; gap:12px 24px; font-size:14px; background:var(--el-color-primary-light-9); padding:12px 16px; border-radius:6px; }
.scroll { overflow:auto; max-height:440px; }
table { width:100%; text-align:right; border-spacing:0; white-space:nowrap; font-size:14px; font-variant-numeric:tabular-nums; }
th,td { padding:12px 16px; border-bottom:1px solid var(--el-border-color-lighter); }
th { color:var(--el-text-color-regular); font-weight:500; background:var(--el-fill-color-light); position:sticky; top:0; }
th:nth-child(-n+3),td:nth-child(-n+3) { text-align:left; }
td strong { color:var(--el-color-primary); }
tr:hover { background:var(--el-fill-color-lighter); }
</style>
