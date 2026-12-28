import { expect, type APIRequestContext, type ConsoleMessage, type Page } from '@playwright/test'

export const API_BASE_URL = process.env.E2E_API_BASE_URL || 'http://localhost:18080'

const BLOCKING_CONSOLE_PATTERNS = [
  'failed to fetch dynamically imported module',
  'uncaught',
  'chunkloaderror',
  'syntaxerror',
  'typeerror',
  'referenceerror',
]

export interface AdminSession {
  token: string
  username: string
  permissions: string[]
  roles: string[]
}

export interface ConsoleErrorCollector {
  errors: string[]
  dispose: () => void
}

export async function loginByApi(request: APIRequestContext): Promise<AdminSession> {
  const response = await request.post(`${API_BASE_URL}/api/auth/login`, {
    data: {
      username: process.env.E2E_USERNAME || 'admin',
      password: process.env.E2E_PASSWORD || 'admin123',
    },
  })
  expect(response.ok(), `admin login request should be HTTP 2xx: ${response.status()}`).toBeTruthy()
  const payload = await response.json()
  expect(payload.success, payload.message || 'admin login should succeed').toBeTruthy()
  expect(payload.data?.token, 'admin login should return token').toBeTruthy()
  return {
    token: payload.data.token,
    username: payload.data.username || 'admin',
    permissions: payload.data.permissions || [],
    roles: payload.data.roles || [],
  }
}

export async function backendAvailable(request: APIRequestContext) {
  try {
    await loginByApi(request)
    return true
  } catch {
    return false
  }
}

export function apiHeaders(token: string) {
  return {
    Authorization: `Bearer ${token}`,
  }
}

export async function loginAsAdmin(page: Page, request: APIRequestContext): Promise<AdminSession> {
  const session = await loginByApi(request)
  await page.addInitScript((token) => {
    window.localStorage.clear()
    window.sessionStorage.clear()
    window.localStorage.setItem('ra_token', token)
  }, session.token)
  await page.goto('/dashboard')
  await page.evaluate((token) => {
    window.localStorage.clear()
    window.sessionStorage.clear()
    window.localStorage.setItem('ra_token', token)
  }, session.token)
  return session
}

export function collectBlockingConsoleErrors(page: Page): ConsoleErrorCollector {
  const errors: string[] = []
  const listener = (message: ConsoleMessage) => {
    if (message.type() !== 'error') return
    const text = message.text()
    const normalized = text.toLowerCase()
    if (BLOCKING_CONSOLE_PATTERNS.some((pattern) => normalized.includes(pattern))) {
      errors.push(text)
    }
  }
  page.on('console', listener)
  return {
    errors,
    dispose: () => page.off('console', listener),
  }
}

export async function expectAppReady(page: Page) {
  await expect(page.locator('#app')).toBeVisible()
  await expect.poll(async () => {
    return (await page.locator('body').innerText()).trim().length
  }, { message: 'page body should not be empty' }).toBeGreaterThan(20)
}

export async function expectNoBlockingErrors(collector: ConsoleErrorCollector) {
  expect(collector.errors, `blocking console errors: ${collector.errors.join('\n')}`).toEqual([])
}
