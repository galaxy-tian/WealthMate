<template>
  <button v-if="!visible" type="button" class="ai-fab" :class="{ 'is-left': side === 'left', 'is-dragging': dragging, 'is-snapping': snapping && !dragging }"
          :style="dragStyle" aria-label="打开 AI 问答" title="AI 问答"
          @pointerdown="onPointerDown" @click="onClick" @pointermove="onPointerMove" @pointerup="onPointerUp" @pointercancel="onPointerUp">
    <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 3a4 4 0 0 1 4 4v1a4 4 0 0 1 0 8v1a4 4 0 0 1-8 0v-1a4 4 0 0 1 0-8V7a4 4 0 0 1 4-4z"/><path d="M9 9h6M9 15h6"/></svg>
  </button>
</template>

<script setup>
import { computed, ref } from 'vue'

const props = defineProps({ visible: Boolean, side: { type: String, default: 'right' } })
const emit = defineEmits(['open', 'side'])

// 悬浮球默认贴边居中；拖拽后记录像素位置，松手回弹吸附到较近一侧。
const pos = ref(null)
const dragging = ref(false)
const snapping = ref(false)
const moved = ref(false)
let start = null

const dragStyle = computed(() => pos.value
  ? { left: pos.value.x + 'px', top: pos.value.y + 'px', right: 'auto', bottom: 'auto', transform: 'none' }
  : {})

function clamp(x, y) {
  const size = 48
  return {
    x: Math.max(4, Math.min(x, window.innerWidth - size - 4)),
    y: Math.max(4, Math.min(y, window.innerHeight - size - 4))
  }
}

function onPointerDown(e) {
  start = { px: e.clientX, py: e.clientY, ox: pos.value?.x ?? e.clientX - 24, oy: pos.value?.y ?? e.clientY - 24 }
  moved.value = false
  dragging.value = true
  e.currentTarget.setPointerCapture?.(e.pointerId)
}

function onPointerMove(e) {
  if (!dragging.value || !start) return
  const dx = e.clientX - start.px
  const dy = e.clientY - start.py
  if (Math.abs(dx) > 4 || Math.abs(dy) > 4) moved.value = true
  if (!moved.value) return
  pos.value = clamp(start.ox + dx, start.oy + dy)
}

function onPointerUp() {
  if (!dragging.value) return
  dragging.value = false
  if (moved.value && pos.value) {
    // 回弹贴边：按释放位置吸附到较近的一侧，保留纵向位置。
    const size = 48
    const y = Math.max(4, Math.min(pos.value.y, window.innerHeight - size - 4))
    const x = pos.value.x + size / 2 < window.innerWidth / 2 ? 18 : window.innerWidth - size - 18
    pos.value = { x, y }
    snapping.value = true
    const side = x < window.innerWidth / 2 ? 'left' : 'right'
    emit('side', side)
  }
  start = null
}

// 未拖动才算点击打开；拖动结束不触发。
function onClick() {
  if (moved.value) { moved.value = false; return }
  emit('open')
}
</script>

<style scoped>
.ai-fab {
  position: fixed;
  right: 18px;
  top: 50%;
  transform: translateY(-50%);
  z-index: 1100;
  display: grid;
  place-items: center;
  width: 48px;
  height: 48px;
  padding: 0;
  border: 1px solid var(--wm-line, #e0e5ec);
  border-radius: 50%;
  background: var(--wm-purple, #5534b0);
  color: #fff;
  cursor: grab;
  box-shadow: 0 4px 16px rgba(20, 25, 55, .22);
  touch-action: none;
}
.ai-fab.is-left { right: auto; left: 18px }
.ai-fab:active { cursor: grabbing }
.ai-fab.is-dragging { transition: none }
.ai-fab.is-snapping { transition: left .25s ease, top .25s ease }
.ai-fab svg { width: 24px; height: 24px; fill: none; stroke: currentColor; stroke-width: 1.7; stroke-linecap: round; stroke-linejoin: round; pointer-events: none }
.ai-fab:hover { filter: brightness(1.08) }
.ai-fab:focus-visible { outline: 2px solid #fff; outline-offset: 2px }
</style>