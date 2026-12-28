import { mount, flushPromises } from '@vue/test-utils'
import AiAssistantSidebar from '@components/AiAssistantSidebar.vue'
import AiFab from '@components/AiFab.vue'

vi.mock('../../src/api.js', () => ({
  aiChat: vi.fn(),
}))

import { aiChat } from '../../src/api.js'

afterEach(() => {
  vi.clearAllMocks()
})

describe('AI 问答侧边栏', () => {
  it('初始页显示我的 AI 图标与快捷问题', () => {
    const wrapper = mount(AiAssistantSidebar, { props: { visible: true } })
    expect(wrapper.find('.ai-avatar').exists()).toBe(true)
    expect(wrapper.find('.ai-start-title').text()).toBe('我的 AI')
    const quick = wrapper.findAll('.ai-quick-item')
    expect(quick.length).toBeGreaterThan(0)
    expect(quick.map(q => q.text()).some(t => t.includes('复合评分'))).toBe(true)
  })

  it('visible 为 false 时不渲染', () => {
    const wrapper = mount(AiAssistantSidebar, { props: { visible: false } })
    expect(wrapper.find('.ai-side').exists()).toBe(false)
  })

  it('关闭按钮触发 close 事件', async () => {
    const wrapper = mount(AiAssistantSidebar, { props: { visible: true } })
    await wrapper.find('.ai-side-close').trigger('click')
    expect(wrapper.emitted('close')).toBeTruthy()
  })

  it('点击快捷问题调用 aiChat 并展示问答', async () => {
    aiChat.mockResolvedValue({ success: true, data: { answer: '近一年收益前十的基金如下…', conversation_id: 'c1' } })
    const wrapper = mount(AiAssistantSidebar, { props: { visible: true } })
    const quick = wrapper.findAll('.ai-quick-item')
    const question = quick[0].text()
    await quick[0].trigger('click')
    await flushPromises()
    expect(aiChat).toHaveBeenCalledWith(expect.objectContaining({ query: question, conversation_id: '' }))
    const rows = wrapper.findAll('.ai-msg-row')
    expect(rows.length).toBe(2)
    expect(rows[0].classes()).toContain('user')
    expect(rows[1].text()).toContain('近一年收益前十的基金如下')
    // 问答展示后快捷问题区被对话区取代
    expect(wrapper.find('.ai-quick').exists()).toBe(false)
  })

  it('输入框回车发送消息', async () => {
    aiChat.mockResolvedValue({ success: true, data: { answer: '好的' } })
    const wrapper = mount(AiAssistantSidebar, { props: { visible: true } })
    const input = wrapper.find('.ai-input')
    await input.setValue('解释一下动量因子')
    await input.trigger('keydown.enter')
    await flushPromises()
    expect(aiChat).toHaveBeenCalledWith(expect.objectContaining({ query: '解释一下动量因子' }))
    expect(wrapper.findAll('.ai-msg-row').length).toBe(2)
  })
})

describe('AI 悬浮球', () => {
  it('侧边栏打开时不渲染悬浮球', () => {
    const wrapper = mount(AiFab, { props: { visible: true } })
    expect(wrapper.find('.ai-fab').exists()).toBe(false)
  })

  it('点击悬浮球触发 open 事件', async () => {
    const wrapper = mount(AiFab, { props: { visible: false } })
    await wrapper.find('.ai-fab').trigger('click')
    expect(wrapper.emitted('open')).toBeTruthy()
  })

  it('side 为 left 时悬浮球贴左', () => {
    const wrapper = mount(AiFab, { props: { visible: false, side: 'left' } })
    expect(wrapper.find('.ai-fab').classes()).toContain('is-left')
  })
})