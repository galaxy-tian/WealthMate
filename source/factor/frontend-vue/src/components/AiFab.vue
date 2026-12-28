<template>
  <button v-if="!visible" type="button" class="ai-fab" :class="{ 'is-left': side === 'left', 'is-dragging': dragging, 'is-snapping': snapping && !dragging }"
          :style="dragStyle" aria-label="打开 AI 问答" title="AI 问答"
          @pointerdown="onPointerDown" @click="onClick" @pointermove="onPointerMove" @pointerup="onPointerUp" @pointercancel="onPointerUp">
    <span class="ai-orb-ring" aria-hidden="true"></span>
    <svg class="ai-orb-star" viewBox="0 0 24 24" aria-hidden="true"><path d="M12 4c.7 4.2 3.1 6.6 8 8-4.9 1.4-7.3 3.8-8 8-.7-4.2-3.1-6.6-8-8 4.9-1.4 7.3-3.8 8-8z" fill="currentColor"/></svg>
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
  const size = 52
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
    const size = 52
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
  width: 52px;
  height: 52px;
  padding: 0;
  border: 1px solid rgba(255, 255, 255, .5);
  border-radius: 50%;
  background:
    radial-gradient(circle at 32% 28%, rgba(255, 255, 255, .55) 0%, rgba(255, 255, 255, 0) 42%),
    linear-gradient(145deg, rgba(122, 82, 214, .92) 0%, rgba(85, 52, 176, .94) 52%, rgba(46, 27, 105, .96) 100%);
  backdrop-filter: blur(6px) saturate(1.3);
  color: #fff;
  cursor: grab;
  box-shadow:
    0 2px 6px rgba(40, 22, 90, .28),
    0 10px 30px rgba(85, 52, 176, .35),
    0 0 0 4px rgba(122, 82, 214, .10),
    inset 0 1px 1px rgba(255, 255, 255, .5),
    inset 0 -6px 12px rgba(30, 16, 74, .35);
  touch-action: none;
  transition: transform .2s cubic-bezier(.34, 1.4, .64, 1), box-shadow .2s ease;
}
.ai-fab.is-left { right: auto; left: 18px }
.ai-fab:active { cursor: grabbing }
.ai-fab.is-dragging { transition: none; transform: scale(1.05) }
.ai-fab.is-snapping { transition: left .25s ease, top .25s ease, transform .2s cubic-bezier(.34, 1.4, .64, 1) }
/* 内核四角星：发光 + 呼吸 */
.ai-orb-star {
  width: 24px;
  height: 24px;
  pointer-events: none;
  filter: drop-shadow(0 0 6px rgba(255, 255, 255, .75));
  animation: orb-breathe 3.2s ease-in-out infinite;
}
@keyframes orb-breathe {
  0%, 100% { opacity: .92; transform: scale(1) }
  50% { opacity: 1; transform: scale(1.08) }
}
/* 外圈缓慢旋转的细光环 */
.ai-orb-ring {
  position: absolute;
  inset: -5px;
  border-radius: 50%;
  border: 1.5px solid transparent;
  border-top-color: rgba(255, 255, 255, .85);
  border-right-color: rgba(214, 195, 255, .4);
  pointer-events: none;
  animation: orb-spin 6s linear infinite;
}
@keyframes orb-spin { to { transform: rotate(360deg) } }
.ai-fab:hover {
  transform: translateY(-50%) scale(1.08);
  box-shadow:
    0 4px 10px rgba(40, 22, 90, .32),
    0 14px 40px rgba(85, 52, 176, .45),
    0 0 0 6px rgba(122, 82, 214, .14),
    inset 0 1px 1px rgba(255, 255, 255, .55),
    inset 0 -6px 12px rgba(30, 16, 74, .35);
}
.ai-fab:focus-visible { outline: 2px solid #fff; outline-offset: 3px }
@media (prefers-reduced-motion: reduce) {
  .ai-orb-star, .ai-orb-ring { animation: none }
}
</style>