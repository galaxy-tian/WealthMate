import http from '@/api/http'
import type { ApiResponse, PageResult } from '@/types/common'
import type {
  DerivedFactorItem,
  DerivedFactor,
  DerivedFactorCalculation,
  DerivedFactorPayload,
  DerivedFactorPreview,
  DerivedFactorResult,
  Factor,
  FactorBatchResult,
  FactorChart,
  FactorCreatePayload,
  FactorDataSource,
  FactorDistribution,
  FactorImportLog,
  FactorImportLogQuery,
  FactorQuery,
  FactorTree,
  FactorTreeNode,
  FactorValue,
  FundFactorProfile,
  FundStyleProfile,
  StyleFactor,
} from '@/types/operation'

export function getFactors(params?: FactorQuery) {
  return http.get<unknown, ApiResponse<PageResult<Factor>>>('/api/factors', { params })
}

export function getFactorDetail(factorId: number) {
  return http.get<unknown, ApiResponse<Factor>>(`/api/factors/${factorId}`)
}

export function getFactorValues(factorId: number, params?: { fundId?: number; targetType?: string; targetId?: number; startDate?: string; endDate?: string; pageNo?: number; pageSize?: number }) {
  return http.get<unknown, ApiResponse<PageResult<FactorValue>>>(`/api/factors/${factorId}/values`, { params })
}

export function createFactor(data: FactorCreatePayload) {
  return http.post<unknown, ApiResponse<{ factorId: number }>>('/api/factors', data)
}

export function createDerivedFactor(data: FactorCreatePayload) {
  return http.post<unknown, ApiResponse<{ factorId: number }>>('/api/factors/derived', data)
}

export function importFactorCsv(file: File, createdBy?: number) {
  const formData = new FormData()
  formData.append('file', file)
  if (createdBy) {
    formData.append('createdBy', String(createdBy))
  }
  return http.post<unknown, ApiResponse<FactorBatchResult>>('/api/factors/import', formData)
}

export function calculateDerivedFactor(factorId: number, data: { targetType?: string; targetIds?: number[]; valueDate?: string }) {
  return http.post<unknown, ApiResponse<FactorBatchResult>>(`/api/factors/${factorId}/calculate`, data)
}

export function getDerivedFactorItems(factorId: number) {
  return http.get<unknown, ApiResponse<DerivedFactorItem[]>>(`/api/factors/${factorId}/derived-items`)
}

export function getFactorChart(factorId: number, params: { targetType: string; targetId: number; startDate?: string; endDate?: string; days?: number }) {
  return http.get<unknown, ApiResponse<FactorChart>>(`/api/factors/${factorId}/chart`, { params })
}

export function getFactorDistribution(factorId: number, params?: { targetType?: string; valueDate?: string; bucketCount?: number }) {
  return http.get<unknown, ApiResponse<FactorDistribution>>(`/api/factors/${factorId}/distribution`, { params })
}

export function getFactorImportLogs(params?: FactorImportLogQuery) {
  return http.get<unknown, ApiResponse<PageResult<FactorImportLog>>>('/api/factor-import-logs', { params })
}

export function getFactorImportLogDetail(importLogId: number) {
  return http.get<unknown, ApiResponse<FactorImportLog>>(`/api/factor-import-logs/${importLogId}`)
}

export function getFactorDataSources(params?: { status?: string; pageNo?: number; pageSize?: number }) {
  return http.get<unknown, ApiResponse<PageResult<FactorDataSource>>>('/api/factor-data-sources', { params })
}

export function getFactorTrees(params?: { sceneCode?: string; status?: string; pageNo?: number; pageSize?: number }) {
  return http.get<unknown, ApiResponse<PageResult<FactorTree>>>('/api/factor-trees', { params })
}

export function getFactorTreeDetail(treeId: number) {
  return http.get<unknown, ApiResponse<FactorTree>>(`/api/factor-trees/${treeId}`)
}

export function getFactorTreeNodes(treeId: number) {
  return http.get<unknown, ApiResponse<FactorTreeNode[]>>(`/api/factor-trees/${treeId}/nodes`)
}

export function createFactorTreeNode(treeId: number, data: { parentId?: number | null; nodeName: string; nodeType: string; factorId?: number; sortNo?: number }) {
  return http.post<unknown, ApiResponse<{ nodeId: number }>>(`/api/factor-trees/${treeId}/nodes`, data)
}

export function updateFactorTreeNode(nodeId: number, data: { parentId?: number | null; nodeName?: string; sortNo?: number }) {
  return http.put<unknown, ApiResponse<void>>(`/api/factor-tree-nodes/${nodeId}`, data)
}

export function deleteFactorTreeNode(nodeId: number, confirm = false) {
  return http.delete<unknown, ApiResponse<void>>(`/api/factor-tree-nodes/${nodeId}`, { params: { confirm } })
}

export function mountFactorsToNode(nodeId: number, data: { factorId?: number; factorIds?: number[] }) {
  return http.post<unknown, ApiResponse<{ nodeIds: number[] }>>(`/api/factor-tree-nodes/${nodeId}/factors`, data)
}

export function removeFactorFromNode(nodeId: number, factorId: number) {
  return http.delete<unknown, ApiResponse<void>>(`/api/factor-tree-nodes/${nodeId}/factors/${factorId}`)
}

export function getFundFactors(fundId: number) {
  return http.get<unknown, ApiResponse<FundFactorProfile[]>>(`/api/funds/${fundId}/factors`)
}

export function getStyleFactors(params?: { keyword?: string; status?: string; pageNo?: number; pageSize?: number }) {
  return http.get<unknown, ApiResponse<PageResult<StyleFactor>>>('/api/style-factors', { params })
}

export function getStyleFactorDetail(id: number) {
  return http.get<unknown, ApiResponse<StyleFactor>>(`/api/style-factors/${id}`)
}

export function createStyleFactor(data: Partial<StyleFactor>) {
  return http.post<unknown, ApiResponse<number>>('/api/style-factors', data)
}

export function updateStyleFactor(id: number, data: Partial<StyleFactor>) {
  return http.put<unknown, ApiResponse<void>>(`/api/style-factors/${id}`, data)
}

export function calculateStyleFactor(id: number) {
  return http.post<unknown, ApiResponse<FactorBatchResult>>(`/api/style-factors/${id}/calculate`)
}

export function getDerivedFactors(params?: { keyword?: string; category?: string; status?: string; creator?: string; pageNo?: number; pageSize?: number }) {
  return http.get<unknown, ApiResponse<PageResult<DerivedFactor>>>('/api/derived-factors', { params })
}

export function getDerivedFactorDetail(id: number) {
  return http.get<unknown, ApiResponse<DerivedFactor>>(`/api/derived-factors/${id}`)
}

export function createDerivedFactorV2(data: DerivedFactorPayload) {
  return http.post<unknown, ApiResponse<{ derivedFactorId: number }>>('/api/derived-factors', data)
}

export function updateDerivedFactor(id: number, data: DerivedFactorPayload) {
  return http.put<unknown, ApiResponse<void>>(`/api/derived-factors/${id}`, data)
}

export function validateDerivedFactor(data: DerivedFactorPayload) {
  return http.post<unknown, ApiResponse<void>>('/api/derived-factors/validate', data)
}

export function previewDerivedFactor(data: DerivedFactorPayload) {
  return http.post<unknown, ApiResponse<DerivedFactorPreview>>('/api/derived-factors/preview', data)
}

export function calculateDerivedFactorV2(id: number, data: { calculationDate?: string; fundIds?: number[]; overwrite?: boolean; operatorName?: string }) {
  return http.post<unknown, ApiResponse<FactorBatchResult>>(`/api/derived-factors/${id}/calculate`, data)
}

export function getDerivedFactorResults(id: number, params?: { calculationDate?: string; keyword?: string; fundType?: string; riskLevel?: number; pageNo?: number; pageSize?: number; sort?: string }) {
  return http.get<unknown, ApiResponse<PageResult<DerivedFactorResult>>>(`/api/derived-factors/${id}/results`, { params })
}

export function getDerivedFactorFundResult(id: number, fundId: number, params?: { calculationDate?: string }) {
  return http.get<unknown, ApiResponse<DerivedFactorResult>>(`/api/derived-factors/${id}/results/${fundId}`, { params })
}

export function getDerivedFactorCalculations(id: number) {
  return http.get<unknown, ApiResponse<DerivedFactorCalculation[]>>(`/api/derived-factors/${id}/calculations`)
}

export function getStyleProfiles(params?: { keyword?: string; primaryStyle?: string; profileDate?: string; pageNo?: number; pageSize?: number }) {
  return http.get<unknown, ApiResponse<PageResult<FundStyleProfile>>>('/api/style-profiles', { params })
}

export function calculateStyleProfiles(profileDate?: string) {
  return http.post<unknown, ApiResponse<FactorBatchResult>>('/api/style-profiles/calculate', undefined, { params: { profileDate } })
}

export function getFundStyleProfile(fundId: number) {
  return http.get<unknown, ApiResponse<FundStyleProfile>>(`/api/funds/${fundId}/style-profile`)
}
