import { mount } from '@vue/test-utils'
import { createRouter, createMemoryHistory } from 'vue-router'
import LoginPage from '@pages/LoginPage.vue'
import { login } from '../../src/api'

vi.mock('../../src/api', () => ({ login: vi.fn() }))
const router = createRouter({ history: createMemoryHistory(), routes: [{ path: '/', component: LoginPage }] })
function factory() {
  return mount(LoginPage, { global: { plugins: [router] } })
}

describe('统一登录首页', () => {
  beforeEach(() => vi.clearAllMocks())
  it('不显示返回首页、自动注册提示或账号体验栏，也不预置凭据', () => {
    const wrapper = factory()
    expect(wrapper.text()).not.toMatch(/返回首页|自动注册|账号体验|立即体验|demo_user/)
    expect(wrapper.get('input[autocomplete="username"]').element.value).toBe('')
    expect(wrapper.get('input[type="password"]').element.value).toBe('')
    expect(wrapper.findAll('select option').map(o => o.element.value)).toEqual(['RESEARCHER', 'TRADER', 'CUSTOMER', 'SYSTEM_ADMIN'])
    expect(wrapper.get('select').element.value).toBe('RESEARCHER')
  })
  it('必须确认协议，登录只向接口传入账号、密码和所选身份', async () => {
    const wrapper = factory()
    await wrapper.get('input[autocomplete="username"]').setValue(' account ')
    await wrapper.get('input[type="password"]').setValue('test-input')
    await wrapper.get('select').setValue('TRADER')
    await wrapper.get('form').trigger('submit')
    expect(login).not.toHaveBeenCalled()
    expect(wrapper.get('[role="alert"]').text()).toContain('勾选')
    login.mockRejectedValueOnce(new Error('账号或密码错误'))
    await wrapper.get('input[type="checkbox"]').setValue(true)
    await wrapper.get('form').trigger('submit')
    expect(login).toHaveBeenCalledWith({ username: 'account', password: 'test-input', userType: 'TRADER' })
  })
  it('注册只展示申请指引，不创建账号', async () => {
    const wrapper = factory()
    await wrapper.findAll('.zh-tabs button')[1].trigger('click')
    expect(wrapper.text()).toContain('联系系统管理员')
    expect(wrapper.find('form').exists()).toBe(false)
    await wrapper.get('.zh-apply button').trigger('click')
    expect(wrapper.find('form').exists()).toBe(true)
    expect(login).not.toHaveBeenCalled()
  })
})
