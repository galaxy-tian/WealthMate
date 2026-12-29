import type { APIRequestContext } from '@playwright/test'
import { API_BASE_URL, apiHeaders } from './auth'
import { parseApiResponse } from './testData'

interface PageResult<T> {
  records: T[]
  total: number
}

export interface CleanupCandidate {
  type: string
  id?: number | string
  marker: string
  action: 'retained'
  reason: string
}

export interface CleanupSummary {
  runId: string
  scannedPrefixes: string[]
  candidates: CleanupCandidate[]
  deleted: CleanupCandidate[]
  retained: CleanupCandidate[]
}

export async function collectE2ETestData(
  request: APIRequestContext,
  token: string,
  runId: string,
): Promise<CleanupSummary> {
  const candidates: CleanupCandidate[] = []
  const markers = Array.from(new Set(['E2E_', runId].filter(Boolean)))

  for (const marker of markers) {
    candidates.push(...await collectProducts(request, token, marker))
    candidates.push(...await collectCustomers(request, token, marker))
  }

  return {
    runId,
    scannedPrefixes: markers,
    candidates,
    deleted: [],
    retained: candidates,
  }
}

export async function cleanupE2ETestData(
  request: APIRequestContext,
  token: string,
  runId: string,
): Promise<CleanupSummary> {
  const summary = await collectE2ETestData(request, token, runId)
  return {
    ...summary,
    deleted: [],
    retained: summary.candidates.map((candidate) => ({
      ...candidate,
      action: 'retained',
      reason: 'Backend delete endpoints are not available; retained intentionally to avoid unsafe database cleanup.',
    })),
  }
}

async function collectProducts(request: APIRequestContext, token: string, marker: string) {
  const response = await request.get(`${API_BASE_URL}/api/portfolio-products?keyword=${encodeURIComponent(marker)}&pageNo=1&pageSize=200`, {
    headers: apiHeaders(token),
  })
  const payload = await parseApiResponse<PageResult<Record<string, unknown>>>(response)
  return payload.data.records
    .filter((item) => hasE2EMarker(item.productCode, marker) || hasE2EMarker(item.productName, marker))
    .map((item) => ({
      type: 'portfolio-product',
      id: Number(item.productId || item.id),
      marker,
      action: 'retained' as const,
      reason: 'No safe product delete API exists in current backend.',
    }))
}

async function collectCustomers(request: APIRequestContext, token: string, marker: string) {
  const response = await request.get(`${API_BASE_URL}/api/customers?keyword=${encodeURIComponent(marker)}&pageNo=1&pageSize=200`, {
    headers: apiHeaders(token),
  })
  const payload = await parseApiResponse<PageResult<Record<string, unknown>>>(response)
  return payload.data.records
    .filter((item) => hasE2EMarker(item.customerNo, marker) || hasE2EMarker(item.customerName, marker))
    .map((item) => ({
      type: 'customer',
      id: Number(item.id || item.customerId),
      marker,
      action: 'retained' as const,
      reason: 'No safe customer delete API exists in current backend.',
    }))
}

function hasE2EMarker(value: unknown, marker: string) {
  const text = String(value || '')
  return text.startsWith('E2E_') || text.includes(marker)
}
