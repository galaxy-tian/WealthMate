import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { getFactorPerformance, getModelPool } from '../../src/api'
import MultiFactorPage from '@pages/MultiFactorPage.vue'

vi.mock('echarts', () => ({ init: () => ({setOption: vi.fn(), dispose: vi.fn(), resize: vi.fn()}) }))
vi.mock('../../src/api', () => ({
  getFactorPerformance: vi.fn(),
  getFactorCorrelation: vi.fn(async () => ({factors:[],matrix:[]})),
  getModelPool: vi.fn(async () => ({items:[]})),
  saveModelPool: vi.fn(),
}))

const path = '/workspace/researcher/multi-factor'
const rows = Array.from({length: 12}, (_, i) => ({
  id:String(i+1),code:'FACTOR_'+i,name:'因子 '+i,category:'收益',type:'base',icMean:-0.03,
  monthlyWinRate:25,excessReturn:-0.2,series:[{date:i===11?'2026-12-16':'2026-12-15',ic:-0.03,nav:1,poolNav:1}],
}))
let wrapper, router
async function open(query) {
  router=createRouter({
    history:createMemoryHistory('/quant/'),
    routes:[{path, component:MultiFactorPage}],
  })
  await router.push({path,query})
  wrapper=mount(MultiFactorPage, {global:{plugins:[router]}})
  await flushPromises()
}
beforeEach(()=>getFactorPerformance.mockResolvedValue(rows))
afterEach(()=>{
  wrapper?.unmount()
  vi.clearAllMocks()
})

describe('从研究首页查看多因子分析',()=>{
  it('按服务端 ID 定位第二页的详情，建模池尚未返回也能打开',async()=>{
    let resolvePool
    getModelPool.mockReturnValueOnce(new Promise(resolve=>{resolvePool=resolve}))
    await open({factorId:'12',from:'research'})
    expect(router.currentRoute.value.href).toBe('/quant/'+path.slice(1)+'?factorId=12&from=research')
    expect(wrapper.vm.detailVisible).toBe(true)
    expect(wrapper.vm.page).toBe(2)
    expect(wrapper.vm.detailFactor.code).toBe('FACTOR_11')
    const dialog=wrapper.get('[role="dialog"]')
    expect(dialog.text()).toContain('因子 11')
    expect(dialog.text()).toContain('2026-12-16')
    expect(dialog.text()).toContain('25%')
    expect(wrapper.vm.kpis[4].value).toBe(2)
    resolvePool({items:[]})
    await flushPromises()
    wrapper.vm.changeDetailVisibility(false)
    await flushPromises()
    expect(router.currentRoute.value.query).toEqual({from:'research'})
    await wrapper.vm.refreshAll()
    expect(wrapper.vm.detailVisible).toBe(false)
  })
  it('不完整截面保留 IC，完整但无波动的日期独立计入净值',async()=>{
    getFactorPerformance.mockResolvedValueOnce([
      {...rows[0],icDays:1,returnDays:0,incompleteDays:1,excessReturn:null,monthlyWinRate:null,
        series:[{date:'2026-12-16',observationDate:'2026-12-15',sampleCount:66,universe:68,
          topObserved:13,topCount:14,ic:0.05,nav:null}]},
      {...rows[1],icDays:0,returnDays:1,incompleteDays:0,icMean:null,excessReturn:1.5,
        series:[{date:'2026-12-15',observationDate:'2026-12-14',ic:null,nav:1.015}]}
    ])
    await open({factorId:'1'})
    const text=wrapper.get('[role="dialog"]').text()
    expect(text).toContain('全样本 66 / 68')
    expect(text).toContain('首组 13 / 14')
    expect(text).toContain('共 1 日收益不全')
    expect(wrapper.vm.kpis[2].value).toBe('1.5%')
    expect(wrapper.vm.kpis[4].value).toBe(1)
  })
  it('复用当前页面时按最新参数打开，过期编号不会打开错误的因子',async()=>{
    await open({factorId:'1'})
    expect(wrapper.vm.detailFactor.id).toBe('1')
    await router.push({path,query:{factorId:'12'}})
    expect(wrapper.vm.detailFactor.id).toBe('12')
    await router.push({path,query:{factorId:'9999'}})
    expect(wrapper.vm.detailVisible).toBe(false)
    expect(wrapper.vm.detailFactor).toBeNull()
    expect(wrapper.get('[role="status"]').text()).toContain('暂无有效分析样本')
  })
  it('加载失败后可重试同一个链接',async()=>{
    getFactorPerformance.mockRejectedValueOnce(new Error('temporary'))
    await open({factorId:'4'})
    expect(wrapper.vm.detailVisible).toBe(false)
    expect(wrapper.get('[role="status"]').text()).toContain('加载失败')
    await wrapper.vm.refreshAll()
    expect(wrapper.vm.detailVisible).toBe(true)
    expect(wrapper.vm.detailFactor.id).toBe('4')
  })
})
