// ═══════════════════════════════════════════════════════════════
// Developer 2 — 核心页面：因子概览页测试
// 目标：~12 个测试 | 依赖：@vue/test-utils (shallowMount)
// 环境：@vitest-environment jsdom
// 测试命令：npx vitest run test/pages/FactorOverviewPage.test.js
// ═══════════════════════════════════════════════════════════════

import { shallowMount } from '@vue/test-utils'

// 模拟必须在 import 之前，vitest 会提升 mock
vi.mock('echarts', () => {
  const mockChart = { setOption: vi.fn(), resize: vi.fn(), dispose: vi.fn() }
  return { init: vi.fn(() => mockChart), default: { init: vi.fn(() => mockChart) } }
})

vi.mock('../../src/api', () => ({
  getFactorCategories: vi.fn().mockResolvedValue([
    { id: 'cat1', name: '费率类', children: [] },
    { id: 'cat2', name: '规模类', children: [{ id: 'cat2-1', name: '子规模', children: [] }] },
    { id: 'cat-5', name: '复合评分', children: [] }
  ]),
  getBaseFactors: vi.fn().mockResolvedValue({
    items: [
      { id: 1, name: '管理费率', categoryId: 'cat1', code: 'mgmt_fee' },
      { id: 2, name: '最新规模', categoryId: 'cat2', code: 'scale' }
    ]
  }),
  getDerivativeFactors: vi.fn().mockResolvedValue([
    { id: 10, name: '5日动量因子', categoryId: 'cat-5' },
    { id: 11, name: '20日波动率', categoryId: 'cat-5' }
  ]),
  getStyleFactors: vi.fn().mockResolvedValue([{ id: 20, name: '稳健风格因子', categoryId: 'cat-5' }]),
  getFunds: vi.fn().mockResolvedValue([
    { fundCode: '000001', fundName: '测试基金A' },
    { fundCode: '000002', fundName: '测试基金B' }
  ]),
  getBaseFactorValues: vi.fn().mockResolvedValue({ items: [{ tradeDate: '2024-01-01', fundCode: '000001', value: 0.5 }] }),
  getDerivativeFactorValues: vi.fn().mockResolvedValue([]),
  getStyleFactorValues: vi.fn().mockResolvedValue([]),
  createDerivativeFactor: vi.fn().mockResolvedValue({ id: 99 }),
  createStyleFactor: vi.fn().mockResolvedValue({ id: 99 })
}))

import FactorOverviewPage from '@pages/FactorOverviewPage.vue'
import { getBaseFactorValues, getDerivativeFactorValues, getStyleFactorValues } from '../../src/api'

function factory() {
  return shallowMount(FactorOverviewPage)
}

describe('FactorOverviewPage 因子概览页', () => {
  beforeEach(() => { vi.clearAllMocks() })

  it('应渲染页面容器', () => {
    const wrapper = factory()
    expect(wrapper.find('.factor-overview-page').exists()).toBe(true)
  })

  it('loadMeta 应构建因子树', async () => {
    const wrapper = factory()
    await wrapper.vm.loadMeta()
    expect(wrapper.vm.treeData.length).toBe(3)
    expect(wrapper.vm.treeData.map(n => n.id)).toContain('base-root')
  })

  it('复合评分分类应归入衍生因子库，其下挂载属于该分类的衍生与风格因子', async () => {
    const wrapper = factory()
    await wrapper.vm.loadMeta()
    // 基础因子库不再包含复合评分分类
    expect(wrapper.vm.treeData[0].children.find(n => n.id === 'cat-5')).toBeUndefined()
    const derivedRoot = wrapper.vm.treeData.find(n => n.id === 'derived-root')
    const composite = derivedRoot.children.find(n => n.id === 'cat-5')
    expect(composite).toBeTruthy()
    expect(composite.children.map(n => n.name)).toEqual(['5日动量因子', '20日波动率', '稳健风格因子'])
  })

  it('分类节点默认展开，点击可收起再展开', async () => {
    const wrapper = factory()
    await wrapper.vm.loadMeta()
    // 三个根节点与复合评分均为分支节点，默认全部展开
    expect(wrapper.vm.expandedKeys).toContain('base-root')
    expect(wrapper.vm.expandedKeys).toContain('cat-5')
  })

  it('loadMeta 应填充 5 个因子选项', async () => {
    const wrapper = factory()
    await wrapper.vm.loadMeta()
    expect(wrapper.vm.factorOptions.length).toBe(5)
  })

  it('loadMeta 应默认选中第一个因子', async () => {
    const wrapper = factory()
    await wrapper.vm.loadMeta()
    expect(wrapper.vm.query.factorId).toBe(wrapper.vm.factorOptions[0]?.id)
  })

  it('联合实训快照首次查询不应按电脑当天日期截断样本', async () => {
    const wrapper = factory()
    await wrapper.vm.loadMeta()
    await wrapper.vm.handleSearch()
    expect(getBaseFactorValues).toHaveBeenLastCalledWith(expect.objectContaining({
      fundCode: '000001', startDate: undefined, endDate: undefined
    }))
  })

  it('切换衍生和风格因子时应读取相应的数值接口', async () => {
    const wrapper = factory()
    await wrapper.vm.loadMeta()
    wrapper.vm.chooseFactor({ id: 10 })
    expect(getDerivativeFactorValues).toHaveBeenCalledWith(expect.objectContaining({ factorId: 10 }))
    wrapper.vm.chooseFactor({ id: 20 })
    expect(getStyleFactorValues).toHaveBeenCalledWith(expect.objectContaining({ factorId: 20 }))
  })

  it('filterTree 应按关键字过滤', () => {
    const wrapper = factory()
    const nodes = [{ id: 1, name: '管理费率', children: [] }, { id: 2, name: '最新规模', children: [] }]
    expect(wrapper.vm.filterTree(nodes, '管理').length).toBe(1)
  })

  it('formatDate 应正确格式化', () => {
    const wrapper = factory()
    expect(wrapper.vm.formatDate(new Date(2024, 0, 5))).toBe('2024-01-05')
  })

  it('defaultDateRange 返回近3个月', () => {
    const wrapper = factory()
    expect(wrapper.vm.defaultDateRange().length).toBe(2)
  })

  it('resetFilter 应清空查询条件', async () => {
    const wrapper = factory()
    await wrapper.vm.loadMeta()
    wrapper.vm.query.fundCode = '000001'
    wrapper.vm.page.page = 3
    await wrapper.vm.resetFilter()
    expect(wrapper.vm.query.fundCode).toBe('')
    expect(wrapper.vm.page.page).toBe(1)
  })

  it('创建因子与基础因子维护入口已迁移，本页不再提供', () => {
    const wrapper = factory()
    expect(wrapper.vm.openCreateDialog).toBeUndefined()
    expect(wrapper.vm.dialog).toBeUndefined()
    expect(wrapper.find('.factor-actions').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('基础因子维护')
    expect(wrapper.text()).not.toContain('创建衍生因子')
  })

  it('chooseFactor 应设置基础因子 ID', async () => {
    const wrapper = factory()
    await wrapper.vm.loadMeta()
    const baseFactor = wrapper.vm.factorOptions.find(f => f.type === 'base')
    wrapper.vm.chooseFactor(baseFactor)
    expect(wrapper.vm.query.factorId).toBe(baseFactor.id)
  })

  it('flattenTree 应展平嵌套树', () => {
    const wrapper = factory()
    const tree = [{ id: 1, name: 'A', children: [{ id: 2, name: 'B', children: [] }] }]
    expect(wrapper.vm.flattenTree(tree).length).toBe(2)
  })

  it('normalizeRows 应归一化数据', () => {
    const wrapper = factory()
    const result = wrapper.vm.normalizeRows([{ tradeDate: '2024-01-01', fundCode: '000001', value: 0.5 }])
    expect(result[0].tradeDate).toBe('2024-01-01')
  })
})
