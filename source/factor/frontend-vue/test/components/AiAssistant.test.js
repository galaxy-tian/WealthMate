import { mount, flushPromises } from '@vue/test-utils'
import AiAssistantSidebar from '@components/AiAssistantSidebar.vue'
import AiFab from '@components/AiFab.vue'

vi.mock('../../src/api.js', () => ({
  aiChat: vi.fn(),
  getBaseFactors: vi.fn().mockResolvedValue({ items: [
    { id: '9', name: '动量评分', code: 'MOMENTUM', formula: 'clip(50 + 2 * RET_63, 0, 100)', description: '动量评分' },
    { id: '10', name: '稳健评分', code: 'STABILITY', formula: 'clip(100 - 2 * VOL_252 - MDD_252, 0, 100)', description: '稳健评分' },
    { id: '12', name: '自定义动量', code: 'CUSTOM_MOM', formula: 'clip(50 + 3 * RET_126, 0, 100)', description: '自定义动量因子' }
  ] }),
  getDerivativeFactors: vi.fn().mockResolvedValue([]),
  getStyleFactors: vi.fn().mockResolvedValue([]),
  getFactorPerformance: vi.fn().mockResolvedValue([]),
  getFunds: vi.fn().mockResolvedValue([])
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

  it('外部 AI 服务失败时回退内置问答，查本地因子数据作答', async () => {
    aiChat.mockRejectedValue(new Error('500'))
    const wrapper = mount(AiAssistantSidebar, { props: { visible: true } })
    const input = wrapper.find('.ai-input')
    await input.setValue('复合评分是怎么计算的？')
    await input.trigger('keydown.enter')
    await flushPromises()
    const rows = wrapper.findAll('.ai-msg-row')
    expect(rows.length).toBe(2)
    expect(rows[1].text()).toContain('均衡风格评分')
    expect(rows[1].text()).not.toContain('网络错误')
  })

  it('内置问答能按因子定义回答具体问题', async () => {
    aiChat.mockRejectedValue(new Error('500'))
    const wrapper = mount(AiAssistantSidebar, { props: { visible: true } })
    const input = wrapper.find('.ai-input')
    // 问一个未命中知识库关键词的因子代码，走因子定义查询分支返回真实公式。
    await input.setValue('CUSTOM_MOM')
    await input.trigger('keydown.enter')
    await flushPromises()
    const answerText = wrapper.findAll('.ai-msg-row')[1].text()
    expect(answerText).toContain('自定义动量')
    expect(answerText).toContain('clip(50 + 3 * RET_126, 0, 100)')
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

  it('拖拽释放后回弹吸附到较近一侧并带过渡', async () => {
    // jsdom 无真实布局，给定视口尺寸便于断言吸附坐标。
    Object.defineProperty(window, 'innerWidth', { value: 1000, configurable: true })
    Object.defineProperty(window, 'innerHeight', { value: 800, configurable: true })
    const wrapper = mount(AiFab, { props: { visible: false } })
    const fab = wrapper.find('.ai-fab')
    const el = fab.element
    const fire = (type, x, y) => el.dispatchEvent(new window.PointerEvent(type, { clientX: x, clientY: y, pointerId: 1, bubbles: true }))
    // 从右侧默认位置拖到屏幕中部偏左后释放。
    fire('pointerdown', 950, 400)
    fire('pointermove', 400, 300)
    fire('pointerup', 400, 300)
    await flushPromises()
    expect(wrapper.emitted('side')[0]).toEqual(['left'])
    expect(fab.classes()).toContain('is-snapping')
    const style = fab.attributes('style')
    expect(style).toContain('left: 18px')
  })

  it('纯点击不触发回弹与换侧', async () => {
    const wrapper = mount(AiFab, { props: { visible: false } })
    const el = wrapper.find('.ai-fab').element
    const fire = (type, x, y) => el.dispatchEvent(new window.PointerEvent(type, { clientX: x, clientY: y, pointerId: 1, bubbles: true }))
    fire('pointerdown', 950, 400)
    fire('pointerup', 950, 400)
    // jsdom 不会由 pointerup 自动派生 click，需显式触发。
    el.dispatchEvent(new window.MouseEvent('click', { bubbles: true }))
    await flushPromises()
    expect(wrapper.emitted('side')).toBeFalsy()
    expect(wrapper.emitted('open')).toBeTruthy()
  })
})