// ═══════════════════════════════════════════════════════════════
// API HTTP 实例测试
// 覆盖：src/api.js 中的 axios 实例配置
// ═══════════════════════════════════════════════════════════════

import axios from 'axios'
import * as api from '../../src/api'

// src/api.js 在模块初始化时创建请求实例。只替换传输层，保留真实的接口函数。
const http = vi.hoisted(() => ({
  get: vi.fn(),
  post: vi.fn(),
  put: vi.fn(),
  delete: vi.fn(),
  interceptors: { request: { use: vi.fn() }, response: { use: vi.fn() } },
}))

vi.mock('axios', () => ({ default: { create: vi.fn(() => http) } }))

describe('API HTTP 实例', () => {
  beforeEach(() => {
    for (const method of [http.get, http.post, http.put, http.delete]) method.mockReset()
  })

  it('使用联合版因子接口前缀和 30 秒默认超时', () => {
    expect(axios.create).toHaveBeenCalledWith(expect.objectContaining({
      baseURL: '/quant-api',
      timeout: 30000,
    }))
  })

  it('login 应 POST /auth/login', async () => {
    const mockData = { data: { data: { token: 'test' } } }
    http.post.mockResolvedValueOnce(mockData)
    const result = await api.login({ username: 'admin', password: 'admin123' })
    expect(http.post).toHaveBeenCalledWith('/auth/login', { username: 'admin', password: 'admin123' })
    expect(result).toEqual({ token: 'test' })
  })

  it('getRoles 应 GET /admin/roles', async () => {
    http.get.mockResolvedValueOnce({ data: { data: ['admin', 'user'] } })
    const result = await api.getRoles()
    expect(http.get).toHaveBeenCalledWith('/admin/roles')
    expect(result).toEqual(['admin', 'user'])
  })

  it('getDashboard 应带 role 参数', async () => {
    http.get.mockResolvedValueOnce({ data: { data: {} } })
    await api.getDashboard('CUSTOMER')
    expect(http.get).toHaveBeenCalledWith('/dashboard', { params: { role: 'CUSTOMER' } })
  })

  it('getBaseFactorValues 应带查询参数', async () => {
    http.get.mockResolvedValueOnce({ data: { data: { items: [] } } })
    const params = { fundCode: '000001', factorId: 1, startDate: '2024-01-01', endDate: '2024-02-01' }
    await api.getBaseFactorValues(params)
    expect(http.get).toHaveBeenCalledWith('/factors/base/value', { params })
  })

  it('createDerivativeFactor 应 POST 并返回 data.data', async () => {
    http.post.mockResolvedValueOnce({ data: { data: { id: 99 } } })
    const result = await api.createDerivativeFactor({ name: 'test' })
    expect(http.post).toHaveBeenCalledWith('/factors/derived', { name: 'test' })
    expect(result).toEqual({ id: 99 })
  })

  it('createStyleFactor 应 POST', async () => {
    http.post.mockResolvedValueOnce({ data: { data: {} } })
    await api.createStyleFactor({ name: 'style' })
    expect(http.post).toHaveBeenCalledWith('/factors/style', { name: 'style' })
  })

  it('updateDerivativeFactor 应 PUT', async () => {
    http.put.mockResolvedValueOnce({ data: { data: {} } })
    await api.updateDerivativeFactor(1, { name: 'updated' })
    expect(http.put).toHaveBeenCalledWith('/factors/derived/1', { name: 'updated' })
  })

  it('deleteDerivativeFactor 应 DELETE', async () => {
    http.delete.mockResolvedValueOnce({ data: { data: {} } })
    await api.deleteDerivativeFactor(5)
    expect(http.delete).toHaveBeenCalledWith('/factors/derived/5')
  })

  it('deleteStyleFactor 应 DELETE', async () => {
    http.delete.mockResolvedValueOnce({ data: { data: {} } })
    await api.deleteStyleFactor(3)
    expect(http.delete).toHaveBeenCalledWith('/factors/style/3')
  })

  it('updateStyleFactor 应 PUT', async () => {
    http.put.mockResolvedValueOnce({ data: { data: {} } })
    await api.updateStyleFactor(2, { name: 'updated' })
    expect(http.put).toHaveBeenCalledWith('/factors/style/2', { name: 'updated' })
  })

  it('getFactorPerformance 应带 pool 参数', async () => {
    http.get.mockResolvedValueOnce({ data: { data: [] } })
    await api.getFactorPerformance({ pool: 'all' })
    expect(http.get).toHaveBeenCalledWith('/factors/analysis/performance', { params: { pool: 'all' } })
  })

  it('getFactorCorrelation 应带 topN 参数', async () => {
    http.get.mockResolvedValueOnce({ data: { data: {} } })
    await api.getFactorCorrelation({ topN: 5 })
    expect(http.get).toHaveBeenCalledWith('/factors/analysis/correlation', { params: { topN: 5 } })
  })

  it('aiChat 应 POST 并设置长超时', async () => {
    http.post.mockResolvedValueOnce({ data: { reply: 'hello' } })
    const result = await api.aiChat({ query: 'test' })
    expect(http.post).toHaveBeenCalledWith('/ai/chat', { query: 'test' }, { timeout: 120000 })
    expect(result).toEqual({ reply: 'hello' })
  })

  it('aiConversations 只传 limit，用户由服务端认证', async () => {
    http.get.mockResolvedValueOnce({ data: { conversations: [] } })
    const result = await api.aiConversations(10)
    expect(result).toEqual({ conversations: [] })
    expect(http.get).toHaveBeenCalledWith('/ai/conversations', { params: { limit: 10 } })
  })

  it('aiDeleteConversation 应 DELETE', async () => {
    http.delete.mockResolvedValueOnce({ data: {} })
    await api.aiDeleteConversation('conv_123')
    expect(http.delete).toHaveBeenCalledWith('/ai/conversations/conv_123')
  })
})
