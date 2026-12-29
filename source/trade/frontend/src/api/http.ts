import axios from 'axios'
import { PAGE_DENIED } from '@/constants/permissions'
import { ElMessage } from 'element-plus'
import type { ApiResponse } from '@/types/common'
import { sanitizeProductCode } from '@/utils/format'

const http = axios.create({
  baseURL: '/',
  timeout: 15000,
})

function getStoredToken() {
  return sessionStorage.getItem('ra_token') || ''
}

let authExpiredNotified = false

function isLoginPage() {
  return window.location.pathname === '/login'
}

function hasAuthorizationHeader(headers: unknown) {
  if (!headers) return false
  const getter = (headers as { get?: (name: string) => unknown }).get
  if (typeof getter === 'function') {
    return Boolean(getter.call(headers, 'Authorization') || getter.call(headers, 'authorization'))
  }
  const source = headers as Record<string, unknown>
  return Boolean(source.Authorization || source.authorization)
}

function handleAuthFailure(requestHadToken: boolean) {
  sessionStorage.removeItem('ra_token')
  sessionStorage.removeItem('session')
  if (requestHadToken && !isLoginPage() && !authExpiredNotified) {
    authExpiredNotified = true
    ElMessage.error('登录已失效，请重新登录')
  }
  if (!isLoginPage()) {
    window.location.href = '/login'
  }
}

function sanitizeDisplayCodes(value: unknown): unknown {
  if (Array.isArray(value)) {
    return value.map((item) => sanitizeDisplayCodes(item))
  }
  if (!value || typeof value !== 'object') {
    return value
  }
  const source = value as Record<string, unknown>
  for (const key of Object.keys(source)) {
    if ((key === 'productCode' || key === 'portfolioCode') && typeof source[key] === 'string') {
      source[key] = sanitizeProductCode(source[key] as string)
    } else {
      source[key] = sanitizeDisplayCodes(source[key])
    }
  }
  return source
}

http.interceptors.request.use((config) => {
  const token = getStoredToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  (response) => {
    const payload = response.data as ApiResponse<unknown>
    if (payload?.success === false) {
      if (payload.code === 401) {
        const requestHadToken = Boolean(getStoredToken()) || hasAuthorizationHeader(response.config?.headers)
        handleAuthFailure(requestHadToken)
        return Promise.reject(new Error(payload.message || 'Unauthorized'))
      }
      if (payload.code === 403) {
        ElMessage.warning({ message: PAGE_DENIED, grouping: true })
        return Promise.reject(new Error(PAGE_DENIED))
      }
      // 登录和注册在表单内显示错误，避免同一条提示重复出现。
      if (!isLoginPage()) ElMessage.error(payload.message || '请求失败')
      return Promise.reject(new Error(payload.message || 'Request failed'))
    }
    authExpiredNotified = false
    if (payload && 'data' in payload) {
      payload.data = sanitizeDisplayCodes(payload.data) as typeof payload.data
    }
    return payload as unknown as typeof response
  },
  (error) => {
    const status = error?.response?.status
    if (status === 401) {
      const requestHadToken = Boolean(getStoredToken()) || hasAuthorizationHeader(error?.config?.headers)
      handleAuthFailure(requestHadToken)
    } else if (status === 403) {
      ElMessage.warning({ message: PAGE_DENIED, grouping: true })
      return Promise.reject(new Error(PAGE_DENIED))
    } else {
      if (!isLoginPage()) ElMessage.error(error?.response?.data?.message || error.message || '网络异常')
    }
    return Promise.reject(error)
  },
)

export default http
