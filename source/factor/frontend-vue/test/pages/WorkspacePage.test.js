import { mount, flushPromises } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import WorkspacePage from '@pages/WorkspacePage.vue'

let router
let wrapper

async function workspace(role = 'RESEARCHER') {
  if (role) {
    sessionStorage.setItem('session', JSON.stringify({
      account: { displayName: '测试用户', userType: role }
    }))
  }
  router = createRouter({
    history: createMemoryHistory('/quant/'),
    routes: [
      { path: '/workspace/:role/:feature', component: { template: '<div />' } },
      { path: '/login', component: { template: '<div />' } },
    ]
  })
  await router.push('/workspace/' + (role || 'RESEARCHER').toLowerCase() + '/factor-overview')
  wrapper = mount(WorkspacePage, { global: { plugins: [router], stubs: { ChatSidebar: true } } })
  await flushPromises()
  // 二级选项收进侧边栏，断言前先打开；未登录时页面不存在，跳过。
  if (wrapper.find('.wm-drawer-toggle').exists()) {
    await wrapper.find('.wm-drawer-toggle').trigger('click')
    await flushPromises()
  }
}

afterEach(() => {
  wrapper?.unmount()
  sessionStorage.clear()
  vi.unstubAllGlobals()
})

describe('研究工作台的因子导航', () => {
  it('复用研究一级菜单与原有五个因子页面，保留原顺序', async () => {
    await workspace()
    const primary = wrapper.findAll('.wm-primary a')
    expect(primary.map(a => a.text())).toEqual(['首页', '基金研究', '因子管理', '研究成果跟踪', '研究社区'])
    expect(primary.map(a => a.attributes('href'))).toEqual([
      '/research.html', '/research.html#funds', '/quant/workspace/researcher/factor-overview',
      '/research.html#progress', '/research.html#community',
    ])
    expect(wrapper.findAll('.wm-drawer-nav a').map(a => a.text())).toEqual([
      '因子查询', '基础因子管理', '衍生因子管理', '风格因子管理', '多因子分析', '研究组合分析',
    ])
  })

  it('侧边栏左上角为主题图标，右上角有关闭按钮', async () => {
    await workspace()
    const brand = wrapper.find('.wm-drawer-head .wm-drawer-brand img')
    expect(brand.exists()).toBe(true)
    expect(brand.attributes('src')).toBe('/mark.svg')
    expect(wrapper.find('.wm-drawer-close[aria-label="关闭二级导航"]').exists()).toBe(true)
  })

  it('点击遮罩或关闭按钮收起侧边栏', async () => {
    await workspace()
    expect(wrapper.find('.wm-drawer').exists()).toBe(true)
    await wrapper.find('.wm-drawer-close').trigger('click')
    await flushPromises()
    expect(wrapper.find('.wm-drawer').exists()).toBe(false)
    await wrapper.find('.wm-drawer-toggle').trigger('click')
    await flushPromises()
    await wrapper.find('.wm-drawer-overlay').trigger('click')
    await flushPromises()
    expect(wrapper.find('.wm-drawer').exists()).toBe(false)
  })

  it('切换二级导航时一级保留高亮，二级和网页标题跟随路由，选中后侧边栏收起', async () => {
    await workspace()
    const labels = wrapper.findAll('.wm-drawer-nav a').map(a => a.text())
    for (const [index, text] of labels.entries()) {
      if (index > 0) {
        await wrapper.find('.wm-drawer-toggle').trigger('click')
        await flushPromises()
      }
      const link = wrapper.findAll('.wm-drawer-nav a')[index]
      await link.trigger('click')
      await flushPromises()
      expect(wrapper.find('.wm-drawer').exists()).toBe(false)
      await wrapper.find('.wm-drawer-toggle').trigger('click')
      await flushPromises()
      expect(wrapper.find('.wm-primary .is-current').text()).toBe('因子管理')
      expect(wrapper.find('.wm-drawer-nav [aria-current="page"]').text()).toBe(text)
      expect(document.title).toBe(text + ' · 富伴WealthMate')
    }
  })

  it('顶栏右侧仅保留全局搜索和个人菜单', async () => {
    await workspace()
    const actions = wrapper.find('.wm-actions')
    expect(actions.find('button[aria-label="个人菜单"] svg').exists()).toBe(true)
    expect(actions.find('button[aria-label="个人菜单"]').text()).toBe('')
    expect(actions.find('a[aria-label="全局搜索"]').attributes('href')).toBe('/research.html#search')
    expect(actions.find('a[href="/research.html#pool"]').exists()).toBe(false)
    expect(actions.text()).not.toContain('我的组合')
  })

  it('普通用户不显示管理页面入口', async () => {
    await workspace('CUSTOMER')
    expect(wrapper.findAll('.wm-drawer-nav a').map(a => a.text())).toEqual(['因子查询', '多因子分析'])
  })

  it('没有当前标签页会话时跳转至登录入口', async () => {
    await workspace(null)
    expect(router.currentRoute.value.path).toBe('/login')
    expect(wrapper.find('.workspace-shell').exists()).toBe(false)
  })

  it('退出时带上当前令牌并清除本标签页会话', async () => {
    await workspace()
    const replace = vi.fn()
    const fetch = vi.fn().mockResolvedValue({})
    vi.stubGlobal('location', { replace })
    vi.stubGlobal('fetch', fetch)
    sessionStorage.setItem('ra_token', 'session-test')
    await wrapper.vm.logout()
    expect(fetch).toHaveBeenCalledWith('/api/auth/logout', {
      method: 'POST', headers: { Authorization: 'Bearer session-test' }
    })
    expect(sessionStorage.getItem('ra_token')).toBeNull()
    expect(sessionStorage.getItem('session')).toBeNull()
    expect(replace).toHaveBeenCalledWith('/login')
  })
})
