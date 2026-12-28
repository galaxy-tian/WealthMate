<template>
  <aside v-if="visible" class="ai-side" aria-label="AI 问答">
    <div class="ai-side-head">
      <span class="ai-side-title">
        <svg class="ai-title-star" viewBox="0 0 24 24" aria-hidden="true"><path d="M12 4c.7 4.2 3.1 6.6 8 8-4.9 1.4-7.3 3.8-8 8-.7-4.2-3.1-6.6-8-8 4.9-1.4 7.3-3.8 8-8z" fill="currentColor"/></svg>
        AI 问答
      </span>
      <button type="button" class="ai-side-close" aria-label="关闭 AI 问答" title="关闭" @click="$emit('close')">
        <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m5 5 14 14M19 5 5 19"/></svg>
      </button>
    </div>

    <!-- 初始页：我的AI图标 + 快捷问题 -->
    <div v-if="!messages.length" class="ai-side-start">
      <div class="ai-avatar" aria-hidden="true">
        <span class="ai-avatar-ring"></span>
        <svg viewBox="0 0 72 72"><defs><linearGradient id="aiAvatarGrad" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#8a63e0"/><stop offset=".52" stop-color="#5534b0"/><stop offset="1" stop-color="#2e1b69"/></linearGradient><radialGradient id="aiAvatarGloss" cx=".32" cy=".28" r=".5"><stop offset="0" stop-color="rgba(255,255,255,.5)"/><stop offset="1" stop-color="rgba(255,255,255,0)"/></radialGradient></defs><circle cx="36" cy="36" r="34" fill="url(#aiAvatarGrad)"/><circle cx="36" cy="36" r="34" fill="url(#aiAvatarGloss)"/><circle cx="36" cy="36" r="34" fill="none" stroke="rgba(255,255,255,.45)" stroke-width="1.5"/><path d="M36 20c1 6.3 4.65 9.9 12 12-7.35 2.1-11 5.7-12 12-1-6.3-4.65-9.9-12-12 7.35-2.1 11-5.7 12-12z" fill="#fff" style="filter:drop-shadow(0 0 5px rgba(255,255,255,.7))"/></svg>
      </div>
      <p class="ai-start-title">我的 AI</p>
      <p class="ai-start-hint">基金与因子研究助手，点下方快捷问题或直接输入</p>
      <div class="ai-quick">
        <button v-for="q in quickQuestions" :key="q" type="button" class="ai-quick-item" @click="askQuick(q)">{{ q }}</button>
      </div>
    </div>

    <!-- 对话区 -->
    <div v-else ref="msgListRef" class="ai-side-messages">
      <div v-for="(msg, i) in messages" :key="i" class="ai-msg-row" :class="msg.role">
        <div class="ai-msg-bubble">
          <div v-if="msg.content" class="ai-msg-text">{{ msg.content }}</div>
          <div v-else-if="msg.loading" class="ai-msg-loading"><span class="ai-dot"></span><span class="ai-dot"></span><span class="ai-dot"></span></div>
        </div>
      </div>
    </div>

    <!-- 输入区 -->
    <div class="ai-side-input">
      <input v-model="inputText" class="ai-input" placeholder="输入消息，回车发送" aria-label="AI 问答输入"
             :disabled="sending" @keydown.enter="sendMessage" />
      <button type="button" class="ai-send" :disabled="!inputText.trim() || sending" aria-label="发送" @click="sendMessage">
        <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 12h14m-6-6 6 6-6 6"/></svg>
      </button>
    </div>
  </aside>
</template>

<script setup>
import { ref, nextTick, watch } from 'vue'
import { aiChat } from '../api'
import { answer } from './localAssistant'

defineProps({ visible: Boolean })
defineEmits(['close'])

const quickQuestions = [
  '近一年收益最好的基金有哪些？',
  '帮我解释一下动量因子的含义',
  '复合评分是怎么计算的？',
  '当前多因子模型表现如何？'
]

const messages = ref([])
const inputText = ref('')
const sending = ref(false)
const conversationId = ref('')
const msgListRef = ref(null)

function scrollBottom() {
  nextTick(() => {
    const el = msgListRef.value
    if (el) el.scrollTop = el.scrollHeight
  })
}

async function send(text) {
  const query = String(text || '').trim()
  if (!query || sending.value) return
  inputText.value = ''
  messages.value.push({ role: 'user', content: query })
  scrollBottom()
  const loadingIdx = messages.value.length
  messages.value.push({ role: 'assistant', content: '', loading: true })
  scrollBottom()
  sending.value = true
  try {
    const res = await aiChat({ query, conversation_id: conversationId.value || '', inputs: {}, response_mode: 'blocking' })
    if (res.success && res.data && res.data.answer) {
      messages.value[loadingIdx].loading = false
      messages.value[loadingIdx].content = res.data.answer
      if (!conversationId.value && res.data.conversation_id) conversationId.value = res.data.conversation_id
      sending.value = false
      return
    }
    throw new Error(res.error || '服务暂不可用')
  } catch {
    // 外部 AI 服务不可用时回退到内置问答引擎，查本地因子/基金数据作答。
    try {
      messages.value[loadingIdx].content = await answer(query)
    } catch {
      messages.value[loadingIdx].content = '抱歉，暂时无法回答这个问题，请稍后重试。'
    }
  }
  messages.value[loadingIdx].loading = false
  sending.value = false
  scrollBottom()
}

function sendMessage() { send(inputText.value) }
function askQuick(q) { send(q) }

watch(() => messages.value.length, () => {
  if (!messages.value.length) { conversationId.value = ''; inputText.value = '' }
})
</script>

<style scoped>
.ai-side {
  position: fixed;
  top: 0;
  right: 0;
  z-index: 1200;
  display: flex;
  flex-direction: column;
  width: min(400px, 92vw);
  height: 100dvh;
  background: #fff;
  border-left: 1px solid var(--wm-line, #e0e5ec);
  box-shadow: -6px 0 24px rgba(20, 25, 55, .12);
}
.ai-side-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex: none;
  padding: 14px 16px;
  border-bottom: 1px solid var(--wm-line, #e0e5ec);
}
.ai-side-title {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  color: var(--wm-ink, #182135);
  font-size: 15px;
  font-weight: 600;
}
.ai-side-title svg { width: 20px; height: 20px }
.ai-title-star { fill: var(--wm-purple, #5534b0); filter: drop-shadow(0 0 4px rgba(85, 52, 176, .45)) }
.ai-side-close {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  padding: 0;
  border: 0;
  border-radius: 6px;
  background: none;
  color: var(--wm-ink, #182135);
  cursor: pointer;
}
.ai-side-close svg { width: 18px; height: 18px; fill: none; stroke: currentColor; stroke-width: 1.75; stroke-linecap: round; stroke-linejoin: round }
.ai-side-close:hover { color: var(--wm-purple, #5534b0); background: var(--wm-faint, #f6f7fb) }
.ai-side-close:focus-visible { outline: 2px solid var(--wm-purple, #5534b0); outline-offset: -2px }

.ai-side-start {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  padding: 24px 28px;
  overflow-y: auto;
  text-align: center;
}
.ai-avatar { position: relative; width: 72px; height: 72px; color: var(--wm-purple, #5534b0); filter: drop-shadow(0 8px 20px rgba(85, 52, 176, .38)) }
.ai-avatar svg { width: 100%; height: 100%; display: block }
.ai-avatar-ring {
  position: absolute;
  inset: -6px;
  border-radius: 50%;
  border: 1.5px solid transparent;
  border-top-color: rgba(122, 82, 214, .55);
  border-right-color: rgba(214, 195, 255, .3);
  pointer-events: none;
  animation: avatar-spin 7s linear infinite;
}
@keyframes avatar-spin { to { transform: rotate(360deg) } }
.ai-start-title { margin: 0; color: var(--wm-ink, #182135); font-size: 17px; font-weight: 700 }
.ai-start-hint { margin: 0; color: var(--wm-sub, #657087); font-size: 13px; line-height: 1.7 }
.ai-quick { display: flex; flex-direction: column; gap: 8px; width: 100%; margin-top: 12px }
.ai-quick-item {
  padding: 10px 14px;
  border: 1px solid var(--wm-line, #e0e5ec);
  border-radius: 8px;
  background: #fff;
  color: var(--wm-ink, #182135);
  font: inherit;
  font-size: 13px;
  line-height: 1.6;
  text-align: left;
  cursor: pointer;
}
.ai-quick-item:hover { border-color: var(--wm-purple, #5534b0); color: var(--wm-purple, #5534b0); background: var(--wm-faint, #f6f7fb) }
.ai-quick-item:focus-visible { outline: 2px solid var(--wm-purple, #5534b0); outline-offset: -2px }

.ai-side-messages { flex: 1; overflow-y: auto; padding: 16px; display: flex; flex-direction: column; gap: 12px }
.ai-msg-row { display: flex; max-width: 92% }
.ai-msg-row.user { align-self: flex-end }
.ai-msg-row.assistant { align-self: flex-start }
.ai-msg-bubble { padding: 10px 14px; border-radius: 10px; font-size: 14px; line-height: 1.7; overflow-wrap: anywhere; white-space: pre-wrap }
.ai-msg-row.user .ai-msg-bubble { background: var(--wm-purple, #5534b0); color: #fff }
.ai-msg-row.assistant .ai-msg-bubble { background: var(--wm-faint, #f6f7fb); color: var(--wm-ink, #182135) }
.ai-msg-loading { display: inline-flex; gap: 4px; padding: 4px 0 }
.ai-dot { width: 6px; height: 6px; border-radius: 50%; background: var(--wm-purple, #5534b0); animation: ai-pulse 1.2s infinite }
.ai-dot:nth-child(2) { animation-delay: .2s }
.ai-dot:nth-child(3) { animation-delay: .4s }
@keyframes ai-pulse { 0%, 100% { opacity: .3 } 50% { opacity: 1 } }

.ai-side-input {
  flex: none;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 12px 14px;
  border-top: 1px solid var(--wm-line, #e0e5ec);
  background: #fff;
}
.ai-input {
  flex: 1;
  min-width: 0;
  height: 38px;
  padding: 0 12px;
  border: 1px solid var(--wm-line, #e0e5ec);
  border-radius: 8px;
  font: inherit;
  font-size: 14px;
  outline: none;
  color: var(--wm-ink, #182135);
}
.ai-input:focus { border-color: var(--wm-purple, #5534b0) }
.ai-send {
  display: grid;
  place-items: center;
  width: 38px;
  height: 38px;
  padding: 0;
  border: 0;
  border-radius: 8px;
  background: var(--wm-purple, #5534b0);
  color: #fff;
  cursor: pointer;
}
.ai-send svg { width: 18px; height: 18px; fill: none; stroke: currentColor; stroke-width: 1.9; stroke-linecap: round; stroke-linejoin: round }
.ai-send:disabled { background: #c7bfe0; cursor: not-allowed }
@media (prefers-reduced-motion: reduce) { .ai-dot { animation: none } }
</style>