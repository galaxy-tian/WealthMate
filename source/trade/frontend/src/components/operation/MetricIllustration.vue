<template>
  <div class="metric-art" aria-hidden="true" :style="{ color: color || tones[kind] || '#7652c5' }">
    <svg viewBox="0 0 64 56" fill="none" focusable="false">
      <defs>
        <linearGradient :id="paintId" x1="0" y1="0" x2="0.8" y2="1">
          <stop stop-color="currentColor" stop-opacity=".54" />
          <stop offset="1" stop-color="currentColor" />
        </linearGradient>
      </defs>
      <ellipse cx="32" cy="47" rx="23" ry="4" fill="currentColor" opacity=".09" />
      <circle cx="32" cy="27" r="23" fill="currentColor" opacity=".075" />
      <path d="M52 6l1.4 4.4L58 12l-4.6 1.4L52 18l-1.5-4.6L46 12l4.5-1.6Z" fill="currentColor" opacity=".6" />
      <circle cx="8" cy="34" r="2" fill="currentColor" opacity=".38" />
      <g :fill="`url(#${paintId})`" stroke-linejoin="round" stroke-linecap="round">
        <g v-if="kind === 'list'" transform="rotate(-8 32 28)">
          <rect x="24" y="10" width="26" height="34" rx="5" opacity=".3" transform="rotate(16 37 27)" />
          <rect x="16" y="10" width="28" height="35" rx="5" />
          <rect x="24" y="7" width="12" height="7" rx="3" fill="currentColor" />
          <path d="M23 21h14M23 28h14M23 35h8" stroke="white" stroke-width="3" />
        </g>
        <g v-else-if="kind === 'clock' || kind === 'play' || kind === 'done'">
          <circle cx="35" cy="30" r="17.5" opacity=".32" />
          <circle cx="31" cy="27" r="17.5" />
          <circle cx="31" cy="27" r="14" stroke="#fff" stroke-opacity=".55" fill="none" />
          <path v-if="kind === 'play'" d="m28 20 10 7-10 7Z" fill="white" stroke="white" stroke-width="2.5" />
          <path v-else :d="kind === 'done' ? 'm23 27 5.5 5.5L39 22' : 'M31 17v10l7 4'" fill="none" stroke="white" stroke-width="3.5" />
        </g>
        <g v-else-if="kind === 'shield'">
          <path d="M32 7c5 4 10 6 17 7v12q0 13-17 21-17-8-17-21V14q10-1 17-7" />
          <path d="M32 9v36Q17 38 17 26V16q10-2 15-7" fill="white" opacity=".25" />
          <path d="m24 26 5.5 5.5 11-11" fill="none" stroke="white" stroke-width="3.6" />
        </g>
        <g v-else-if="kind === 'warning'">
          <path d="M27 13q5-8 10 0l15 25q3 6-5 6H17q-8 0-5-6Z" />
          <path d="M32 21v9m0 6v.25" stroke="white" stroke-width="4" />
        </g>
        <g v-else-if="kind === 'bell'" transform="rotate(10 32 28)">
          <circle cx="32" cy="40" r="6" fill="currentColor" />
          <path d="M28 12a4 4 0 0 1 8 0q10 3 10 15 0 5 4 9 2 4-4 4H18q-6 0-4-4 4-4 4-9 0-12 10-15" />
          <path d="M24 25q0-5 5-7" stroke="white" stroke-width="3" fill="none" />
        </g>
        <g v-else-if="kind === 'calendar'">
          <rect x="14" y="13" width="36" height="31" rx="6" />
          <path d="M15 22h34" stroke="white" stroke-width="2" />
          <path d="M23 9v8m18-8v8" stroke="currentColor" stroke-width="4" />
          <path d="M23 29h.2m8 0h.2m8 0h.2M23 36h.2m8 0h.2" stroke="white" stroke-width="4" />
          <circle cx="46" cy="40" r="9" fill="currentColor" stroke="white" stroke-width="1.5" />
          <path d="M46 36v8m-4-4h8" stroke="white" stroke-width="2" />
        </g>
        <g v-else-if="kind === 'pie'">
          <path d="M30 11a17 17 0 1 0 17 19H30Z" />
          <path d="M34 7a19 19 0 0 1 19 19H34Z" fill="currentColor" opacity=".6" />
          <path d="M30 30 19 42" stroke="white" stroke-width="2" />
        </g>
        <g v-else-if="kind === 'coins'">
          <path d="M12 19v20a13 5 0 0 0 26 0V19Z" />
          <ellipse cx="25" cy="19" rx="13" ry="5" stroke="white" />
          <path d="M12 26a13 5 0 0 0 26 0m-26 7a13 5 0 0 0 26 0" fill="none" stroke="white" stroke-width="1.5" />
          <circle cx="41" cy="34" r="13" fill="currentColor" stroke="white" stroke-width="2" />
          <path d="m36 28 5 6 5-6m-10 6h10m-10 4h10m-5-4v7" fill="none" stroke="white" stroke-width="2" />
        </g>
        <g v-else-if="kind === 'bars' || kind === 'down'">
          <g :transform="kind === 'down' ? 'translate(64 0) scale(-1 1)' : undefined">
            <rect x="14" y="31" width="9" height="14" rx="2.5" opacity=".6" />
            <rect x="28" y="24" width="9" height="21" rx="2.5" opacity=".8" />
            <rect x="42" y="17" width="9" height="28" rx="2.5" />
            <path d="m14 23 10-8 8 3 11-10m-6 0h6v6" stroke="currentColor" stroke-width="2.8" fill="none" />
          </g>
        </g>
        <g v-else-if="kind === 'chart' || kind === 'wave'">
          <rect x="12" y="11" width="40" height="30" rx="5" />
          <path d="M25 46h14m-7-5v5" stroke="currentColor" stroke-width="3" />
          <path :d="kind === 'chart' ? 'm19 32 8-8 7 4 10-10m-6 0h6v6' : 'M17 27h6l4-9 6 16 5-12 4 5h5'" stroke="white" fill="none" stroke-width="2.8" />
        </g>
        <g v-else-if="kind === 'target'">
          <circle cx="31" cy="28" r="18" /><circle cx="31" cy="28" r="12" fill="none" stroke="white" stroke-width="2" />
          <circle cx="31" cy="28" r="5" fill="white" />
          <path d="m31 28 15-15m-5 5v-6l6-6v6h6l-6 6Z" stroke="currentColor" stroke-width="2.5" />
        </g>
        <g v-else>
          <rect x="16" y="12" width="34" height="34" rx="9" opacity=".35" transform="rotate(14 33 29)" />
          <rect x="14" y="10" width="35" height="35" rx="9" />
        </g>
      </g>
    </svg>
    <el-icon v-if="typeof icon !== 'string'"><component :is="icon" /></el-icon>
  </div>
</template>

<script setup lang="ts">
import { computed, useId, type Component } from 'vue'

const props = defineProps<{ icon: string | Component | object; color?: string }>()
const paintId = `metric-${useId()}`
const kind = computed(() => typeof props.icon === 'string' ? props.icon : 'badge')
const tones: Record<string, string> = {
  done: '#0aaa84', shield: '#0aaa84', clock: '#e79922', play: '#7460dc', warning: '#e9535b',
  bell: '#f29c2c', calendar: '#6272e9', down: '#e97055', wave: '#7a62d9', pie: '#00a5b4',
  coins: '#e6a01e', target: '#128ccd',
}
</script>

<style scoped>
.metric-art { position: relative; width: 56px; aspect-ratio: 64 / 56; flex: none; pointer-events: none; }
.metric-art > svg { display: block; width: 100%; height: 100%; }
.metric-art > .el-icon { position: absolute; top: 49%; left: 49%; color: white; transform: translate(-50%, -50%); width: 38%; height: auto; }
.metric-art > .el-icon :deep(svg) { width: 100%; height: auto; }
</style>
