import { ElMessage } from 'element-plus'
import axios from 'axios'

const http = axios.create({
  baseURL: '/quant-api',
  timeout: 30000
})

http.interceptors.request.use(c=>{c.headers.Authorization='Bearer '+sessionStorage.getItem('ra_token');return c})
http.interceptors.response.use(response => {
  if(response.data?.success===false) {
    const e=new Error(response.data.message||response.data.error||'操作未完成')
    e.response=response
    return Promise.reject(e)
  }
  return response
}, error => {
  if (error.response?.status === 401) {sessionStorage.removeItem('session');sessionStorage.removeItem('ra_token');location.replace('/login')}
  if (error.response?.status === 403) {
    const message = '当前账号无权访问该页面。'
    ElMessage.warning({ message, grouping: true })
    return Promise.reject(new Error(message))
  }
  return Promise.reject(error)
})

export async function login(payload) {
  const { data } = await http.post('/auth/login', payload)
  return data.data
}

export async function getDashboard(role) {
  const { data } = await http.get('/dashboard', { params: { role } })
  return data.data
}

export async function getRoles() {
  const { data } = await http.get('/admin/roles')
  return data.data
}

export async function getTraderAccounts(traderId) {
  const { data } = await http.get('/trader/currency/accounts', { params: { traderId } })
  return data.data
}

export async function getFactorCategories() {
  const { data } = await http.get('/factors/categories')
  return data.data
}

export async function getFunds(params) {
  const { data } = await http.get('/factors/funds', { params })
  return data.data
}

export async function getBaseFactors(params) {
  const { data } = await http.get('/factors/base', { params })
  return data.data
}

export async function getBaseFactorValues(params) {
  const { data } = await http.get('/factors/base/value', { params })
  return data.data
}

export async function getDerivativeFactors() {
  const { data } = await http.get('/factors/derived')
  return data.data
}

export async function getDerivativeFactorValues(params) {
  const { data } = await http.get('/factors/derived/value', { params })
  return data.data
}

export async function getStyleFactors() {
  const { data } = await http.get('/factors/style')
  return data.data
}

export async function getStyleFactorValues(params) {
  const { data } = await http.get('/factors/style/value', { params })
  return data.data
}

export async function createDerivativeFactor(payload) {
  const { data } = await http.post('/factors/derived', payload)
  return data.data
}

export async function createStyleFactor(payload) {
  const { data } = await http.post('/factors/style', payload)
  return data.data
}

// ── 衍生因子管理 ──
export async function updateDerivativeFactor(id, payload) {
  const { data } = await http.put(`/factors/derived/${id}`, payload)
  return data.data
}

export async function deleteDerivativeFactor(id) {
  const { data } = await http.delete(`/factors/derived/${id}`)
  return data.data
}

export async function pinDerivativeFactor(id, pinned) {
  const { data } = await http.patch(`/factors/derived/${id}/pin`, { pinned })
  return data.data
}

// ── 风格因子管理 ──
export async function updateStyleFactor(id, payload) {
  const { data } = await http.put(`/factors/style/${id}`, payload)
  return data.data
}

export async function deleteStyleFactor(id) {
  const { data } = await http.delete(`/factors/style/${id}`)
  return data.data
}

// ── 多因子分析 ──
export async function getFactorPerformance(params) {
  const { data } = await http.get('/factors/analysis/performance', { params })
  return data.data
}

export async function getFactorCorrelation(params) {
  const { data } = await http.get('/factors/analysis/correlation', { params })
  return data.data
}

// ── AI 智能助手（Dify 代理） ──
export async function aiChat(payload) {
  const { data } = await http.post('/ai/chat', payload, { timeout: 120000 })
  return data
}

export async function aiConversations(limit) {
  const { data } = await http.get('/ai/conversations', { params: { limit } })
  return data
}

export async function aiDeleteConversation(id) {
  const { data } = await http.delete(`/ai/conversations/${id}`)
  return data
}

export async function handoff(path = '', body) {
  const url = '/handoff' + path
  const { data } = body ? await http.post(url, body) : await http.get(url)
  return data.data
}

export const getFactorWorkspace=async()=> (await http.get('/factors/workspace')).data.data
export const saveBaseFactor=async payload=> (await http.post('/factors/base',payload)).data.data
export const previewWeighted=async(kind,parts)=> (await http.post('/factors/'+kind+'/preview',parts)).data.data
export const recomputeFactors=async()=> (await http.post('/factors/recompute',{}, {timeout:120000})).data.data
export const pinStyleFactor=async(id,pinned)=> (await http.patch('/factors/style/'+id+'/pin',{pinned})).data.data
export const getModelPool=async()=> (await http.get('/factors/analysis/model')).data.data
export const saveModelPool=async(items,run=false)=> (await http.post('/factors/analysis/model',items,{params:{run},timeout:90000})).data.data
export const aiMessages=async(id)=> (await http.get('/ai/conversations/'+encodeURIComponent(id)+'/messages')).data.data
