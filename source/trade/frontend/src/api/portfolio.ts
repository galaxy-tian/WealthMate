import http from '@/api/http'
import type { ApiResponse, PageResult } from '@/types/common'
import type {
  AvailableStrategy,
  PortfolioAssetAllocation,
  PortfolioAssetAllocationPayload,
  PortfolioCharts,
  PortfolioHoldingSavePayload,
  PortfolioHoldingPayloadItem,
  PortfolioHolding,
  PortfolioPerformanceSummary,
  PortfolioProduct,
  PortfolioProductDetail,
  PortfolioProductPayload,
  PortfolioProductRule,
  PortfolioProductRulePayload,
  PortfolioQuery,
  ProductApproval,
  ProductApprovalDecisionPayload,
  ProductApprovalSubmitPayload,
  ProductDisclosure,
  ProductDisclosurePayload,
  ProductDisclosureQuery,
  ProductDisclosureStatusPayload,
  ProductPerformance,
  ProductRiskCheck,
  ProductRiskMetric,
} from '@/types/portfolio'

export function getPortfolioProducts(params: PortfolioQuery) {
  return http.get<unknown, ApiResponse<PageResult<PortfolioProduct>>>('/api/portfolio-products', { params })
}

export function getPortfolioProductDetail(productId: number) {
  return http.get<unknown, ApiResponse<PortfolioProductDetail>>(`/api/portfolio-products/${productId}`)
}

export function getAvailableProductStrategies() {
  return http.get<unknown, ApiResponse<AvailableStrategy[]>>('/api/portfolio-products/available-strategies')
}

export function savePortfolioProductForm(data: {
  productId?: number
  product: PortfolioProductPayload
  holdings: PortfolioHoldingPayloadItem[]
  submit: boolean
  opinion?: string
}) {
  return http.post<unknown, ApiResponse<{ productId: number }>>('/api/portfolio-products/save-form', data)
}

export function createPortfolioProduct(data: PortfolioProductPayload) {
  return http.post<unknown, ApiResponse<{ productId: number }>>('/api/portfolio-products', data)
}

export function createPortfolioProductFromStrategy(strategyId: number, data: PortfolioProductPayload) {
  return http.post<unknown, ApiResponse<{ productId: number }>>(`/api/strategies/${strategyId}/create-product`, data)
}

export function updatePortfolioProduct(productId: number, data: PortfolioProductPayload) {
  return http.put<unknown, ApiResponse<void>>(`/api/portfolio-products/${productId}`, data)
}

export function updatePortfolioProductStatus(productId: number, status: string, remark?: string) {
  return http.post<unknown, ApiResponse<void>>(`/api/portfolio-products/${productId}/status`, { status, remark })
}

export function listPortfolioProduct(productId: number) {
  return http.post<unknown, ApiResponse<void>>(`/api/portfolio-products/${productId}/list`)
}

export function publishPortfolioProduct(productId: number) {
  return http.post<unknown, ApiResponse<void>>(`/api/portfolio-products/${productId}/publish`)
}

export function suspendPortfolioProduct(productId: number) {
  return http.post<unknown, ApiResponse<void>>(`/api/portfolio-products/${productId}/suspend`)
}

export function resumePortfolioProduct(productId: number) {
  return http.post<unknown, ApiResponse<void>>(`/api/portfolio-products/${productId}/resume`)
}

export function offlinePortfolioProduct(productId: number) {
  return http.post<unknown, ApiResponse<void>>(`/api/portfolio-products/${productId}/offline`)
}

export function terminatePortfolioProduct(productId: number) {
  return http.post<unknown, ApiResponse<void>>(`/api/portfolio-products/${productId}/terminate`)
}

export function syncPortfolioProductStrategy(productId: number) {
  return http.post<unknown, ApiResponse<void>>(`/api/portfolio-products/${productId}/sync-strategy`)
}

export function withdrawPortfolioProductAudit(productId: number) {
  return http.post<unknown, ApiResponse<void>>(`/api/portfolio-products/${productId}/withdraw-audit`)
}

export function getPortfolioPerformanceSummary(productId: number) {
  return http.get<unknown, ApiResponse<PortfolioPerformanceSummary>>(`/api/portfolio-products/${productId}/performance-summary`)
}

export function getPortfolioCharts(productId: number) {
  return http.get<unknown, ApiResponse<PortfolioCharts>>(`/api/portfolio-products/${productId}/charts`)
}

export function getPortfolioRule(productId: number) {
  return http.get<unknown, ApiResponse<PortfolioProductRule>>(`/api/portfolio-products/${productId}/rule`)
}

export function validatePortfolioProduct(productId: number) {
  return http.post<unknown, ApiResponse<ProductRiskCheck>>(`/api/portfolio-products/${productId}/validate`)
}

export function createPortfolioRule(productId: number, data: PortfolioProductRulePayload) {
  return http.post<unknown, ApiResponse<{ ruleId: number }>>(`/api/portfolio-products/${productId}/rule`, data)
}

export function updatePortfolioRule(productId: number, data: PortfolioProductRulePayload) {
  return http.put<unknown, ApiResponse<void>>(`/api/portfolio-products/${productId}/rule`, data)
}

export function getPortfolioDisclosures(productId: number, params?: ProductDisclosureQuery) {
  return http.get<unknown, ApiResponse<PageResult<ProductDisclosure>>>(`/api/portfolio-products/${productId}/disclosures`, { params })
}

export function createPortfolioDisclosure(productId: number, data: ProductDisclosurePayload) {
  return http.post<unknown, ApiResponse<{ disclosureId: number }>>(`/api/portfolio-products/${productId}/disclosures`, data)
}

export function getPortfolioDisclosure(disclosureId: number) {
  return http.get<unknown, ApiResponse<ProductDisclosure>>(`/api/product-disclosures/${disclosureId}`)
}

export function updatePortfolioDisclosure(disclosureId: number, data: ProductDisclosurePayload) {
  return http.put<unknown, ApiResponse<void>>(`/api/product-disclosures/${disclosureId}`, data)
}

export function updatePortfolioProductDisclosure(disclosureId: number, data: ProductDisclosurePayload) {
  return http.put<unknown, ApiResponse<void>>(`/api/portfolio-product-disclosures/${disclosureId}`, data)
}

export function updatePortfolioDisclosureStatus(disclosureId: number, data: ProductDisclosureStatusPayload) {
  return http.post<unknown, ApiResponse<void>>(`/api/product-disclosures/${disclosureId}/status`, data)
}

export function publishPortfolioDisclosure(disclosureId: number) {
  return http.post<unknown, ApiResponse<void>>(`/api/portfolio-product-disclosures/${disclosureId}/publish`)
}

export function archivePortfolioDisclosure(disclosureId: number) {
  return http.post<unknown, ApiResponse<void>>(`/api/portfolio-product-disclosures/${disclosureId}/archive`)
}

export function getPortfolioHoldings(productId: number) {
  return http.get<unknown, ApiResponse<PortfolioHolding[]>>('/api/portfolio-holdings', { params: { productId } })
}

export function getPortfolioFunds(productId: number) {
  return http.get<unknown, ApiResponse<PortfolioHolding[]>>(`/api/portfolio-products/${productId}/funds`)
}

export function savePortfolioHoldings(data: PortfolioHoldingSavePayload) {
  return http.post<unknown, ApiResponse<void>>('/api/portfolio-holdings', data)
}

export function savePortfolioFunds(productId: number, data: PortfolioHoldingSavePayload) {
  return http.put<unknown, ApiResponse<void>>(`/api/portfolio-products/${productId}/funds`, data)
}

export function getPortfolioAssetAllocation(productId: number) {
  return http.get<unknown, ApiResponse<PortfolioAssetAllocation[]>>(`/api/portfolio-products/${productId}/asset-allocation`)
}

export function savePortfolioAssetAllocation(productId: number, data: PortfolioAssetAllocationPayload[]) {
  return http.put<unknown, ApiResponse<void>>(`/api/portfolio-products/${productId}/asset-allocation`, data)
}

export function getProductPerformance(productId: number) {
  return http.get<unknown, ApiResponse<ProductPerformance[]>>('/api/product-performance', { params: { productId } })
}

export function getPortfolioNav(productId: number) {
  return http.get<unknown, ApiResponse<ProductPerformance[]>>(`/api/portfolio-products/${productId}/nav`)
}

export function getPortfolioReturn(productId: number) {
  return http.get<unknown, ApiResponse<PortfolioPerformanceSummary>>(`/api/portfolio-products/${productId}/return`)
}

export function getPortfolioRisk(productId: number) {
  return http.get<unknown, ApiResponse<ProductRiskMetric[]>>(`/api/portfolio-products/${productId}/risk`)
}

export function submitProductApproval(data: ProductApprovalSubmitPayload) {
  return http.post<unknown, ApiResponse<{ approvalId: number }>>('/api/product-approvals/submit', data)
}

export function submitPortfolioProductAudit(productId: number, opinion?: string | null) {
  return http.post<unknown, ApiResponse<{ approvalId: number }>>(`/api/portfolio-products/${productId}/submit-audit`, { opinion })
}

export function decideProductApproval(data: ProductApprovalDecisionPayload) {
  return http.post<unknown, ApiResponse<void>>('/api/product-approvals/decision', data)
}

export function getProductApprovals(productId: number) {
  return http.get<unknown, ApiResponse<ProductApproval[]>>('/api/product-approvals', { params: { productId } })
}

export function getPortfolioProductAudits(params?: { status?: string; keyword?: string }) {
  return http.get<unknown, ApiResponse<ProductApproval[]>>('/api/portfolio-product-audits', { params })
}

export function getPortfolioProductAudit(approvalId: number) {
  return http.get<unknown, ApiResponse<ProductApproval>>(`/api/portfolio-product-audits/${approvalId}`)
}

export function approvePortfolioProductAudit(approvalId: number, opinion?: string | null) {
  return http.post<unknown, ApiResponse<void>>(`/api/portfolio-product-audits/${approvalId}/approve`, { opinion })
}

export function rejectPortfolioProductAudit(approvalId: number, opinion: string) {
  return http.post<unknown, ApiResponse<void>>(`/api/portfolio-product-audits/${approvalId}/reject`, { opinion })
}

export function getClientProducts(params: PortfolioQuery) {
  return http.get<unknown, ApiResponse<PageResult<PortfolioProduct>>>('/api/client/products', { params })
}

export function getClientProductDetail(productId: number) {
  return http.get<unknown, ApiResponse<PortfolioProductDetail>>(`/api/client/products/${productId}`)
}

export function getClientProductRule(productId: number) {
  return http.get<unknown, ApiResponse<PortfolioProductRule>>(`/api/client/products/${productId}/rule`)
}

export function getClientProductDisclosures(productId: number, params?: ProductDisclosureQuery) {
  return http.get<unknown, ApiResponse<PageResult<ProductDisclosure>>>(`/api/client/products/${productId}/disclosures`, { params })
}
