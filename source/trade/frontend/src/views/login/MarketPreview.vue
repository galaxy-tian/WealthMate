<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'

type Quote = { name:string; code:string; point:number; rate:number; series:number[]; prices:number[] }
const quotes = ref<Quote[]>([])
const date = ref('')
const active = ref(0)
const cursor = ref<number>()
onMounted(async () => {
  // 与独立研究页共用一份行情，行情不可用时仍可登录。
  const source = '/market.js'
  const snapshot = await import(/* @vite-ignore */ source).catch(() => null)
  if (snapshot) {
    quotes.value = snapshot.indexes
    date.value = snapshot.asOf
  }
})
const current = computed(() => quotes.value[active.value])
const peak = computed(() => Math.ceil(Math.max(...current.value.series.map(Math.abs)) * 5) / 5)
const x = (i:number) => 600 * i / (current.value.series.length - 1)
const y = (v:number) => 106 - 106 * v / peak.value
const points = computed(() => current.value.series.map((v,i) => x(i) + ',' + y(v)).join(' '))
const axes = ['09:30','10:30','11:30 / 13:00','14:00','15:00']
const price = (v:number) => v.toLocaleString('en-US', { minimumFractionDigits:2, maximumFractionDigits:2 })
const pct = (v:number) => (v>0?'+':'') + v.toFixed(2) + '%'
function inspect(event:PointerEvent) {
  const box = (event.currentTarget as HTMLElement).getBoundingClientRect()
  cursor.value = Math.round(Math.max(0,Math.min(1,(event.clientX-box.left)/box.width)) * (current.value.series.length-1))
}
function time(i:number) {
  const minute = (i > 120 ? 660 : 570) + i
  return String(Math.floor(minute / 60)).padStart(2,'0') + ':' + String(minute % 60).padStart(2,'0')
}
</script>

<template>
  <section v-if="current" class="market" aria-label="模拟指数行情">
    <div class="headline"><h2>市场行情</h2><span>模拟数据　{{ date }}</span></div>
    <div class="quotes">
      <button v-for="(q,i) in quotes" :key="q.code" :aria-pressed="active === i" @click="active=i;cursor=undefined">
        {{ q.name }}
        <strong>{{ price(q.point) }}</strong>
        <span :class="q.rate > 0 ? 'rise' : 'fall'">{{ pct(q.rate) }}</span>
      </button>
    </div>
    <div class="chart-title">{{ current.name }}<span>{{ current.code }}</span><span>分时涨跌幅</span></div>
    <div class="chart" @pointermove="inspect" @pointerleave="cursor=undefined">
      <div v-for="n in [2,1,0,-1,-2]" :key="n" class="gridline" :class="{ base:n===0 }" :style="{top:(2-n)*25+'%'}">
        <span>{{ pct(peak * n / 2) }}</span>
      </div>
      <svg viewBox="0 0 600 212" preserveAspectRatio="none" role="img" :aria-label="current.name+'分时走势'">
        <defs>
          <linearGradient id="market-shade" x1="0" x2="0" y1="0" y2="1">
            <stop stop-color="#643ebe" stop-opacity=".14"/>
            <stop offset="1" stop-color="#643ebe" stop-opacity=".01"/>
          </linearGradient>
        </defs>
        <polygon :points="'0,212 '+points+' 600,212'" fill="url(#market-shade)"/>
        <polyline :points="points" fill="none" stroke="#5534b0" stroke-width="1.8" stroke-linejoin="round" vector-effect="non-scaling-stroke"/>
      </svg>
      <div v-if="cursor!==undefined" class="guide" :style="{left:x(cursor)/6+'%'}">
        <i :style="{top:y(current.series[cursor])/2.12+'%'}"></i>
        <output :class="{left:cursor>120}">{{ time(cursor) }}　{{ price(current.prices[cursor]) }}　{{ pct(current.series[cursor]) }}</output>
      </div>
      <div class="axis"><span v-for="label in axes" :key="label">{{ label }}</span></div>
    </div>
  </section>
</template>

<style scoped>
.market { min-width:0; color:var(--ink); font-size:14px; font-variant-numeric:tabular-nums }
.headline,.chart-title { display:flex; align-items:baseline; gap:12px }
.headline { justify-content:space-between }
h2 { font-weight:600; font-size:24px; line-height:34px; margin:0 }
.headline span,.chart-title span { color:var(--muted); font-size:13px }
.quotes { display:flex; justify-content:space-between; gap:8px; margin:24px 0 26px; border-bottom:1px solid var(--wm-line) }
.quotes button { color:inherit; background:none; border:0; text-align:left; padding:0 0 16px; cursor:pointer; font:inherit }
.quotes button[aria-pressed=true] { color:var(--fp); box-shadow:0 2px var(--fp); font-weight:600 }
.quotes button:hover { color:var(--fp) }
.quotes strong { display:block; font-size:clamp(20px,1.7vw,27px); line-height:1.5; margin:3px 0 1px; font-weight:600 }
.quotes span { font-size:14px; font-weight:400 }
.rise { color:#cc343a }
.fall { color:#008366 }
.chart-title { font-size:15px; font-weight:600 }
.chart-title span { font-weight:400 }
.chart-title span:last-child { margin-left:auto }
.chart { height:clamp(170px,24vh,235px); margin:26px 0 30px 62px; position:relative; cursor:crosshair; font-size:12px; color:var(--muted) }
.chart svg { width:100%; height:100%; position:relative; overflow:visible }
.gridline { position:absolute; width:100%; border-top:1px solid #edf0f6 }
.base { border-top:1px dashed #bdc5d4 }
.gridline span { position:absolute; right:calc(100% + 12px); transform:translateY(-55%) }
.axis { display:flex; justify-content:space-between; position:absolute; top:calc(100% + 9px); width:100%; text-align:center }
.axis span:first-child { text-align:left }
.axis span:last-child { text-align:right }
.guide { position:absolute; inset:0 auto; border-left:1px dashed #9583c9; pointer-events:none }
.guide i { position:absolute; width:7px; height:7px; border-radius:50%; background:var(--fp); transform:translate(-4px,-50%) }
output { position:absolute; top:6px; left:6px; background:#fff; border:1px solid var(--wm-line); white-space:nowrap; padding:5px 9px; color:var(--ink) }
output.left { left:auto; right:6px }
@media(max-width:600px) {
  h2 { font-size:20px }
  .market { font-size:13px }
  .quotes strong { font-size:clamp(13px,3.8vw,19px) }
  .quotes span,.headline span { font-size:12px }
  .chart { height:150px; margin-left:52px; font-size:11px }
  .axis { display:flex; justify-content:space-between }
  .axis span:nth-child(even) { display:none }
  .guide output { font-size:10px; padding:4px }
}
</style>
