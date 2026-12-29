package com.example.advisor.portfolio.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.portfolio.dto.AvailableStrategyResponse;
import com.example.advisor.portfolio.dto.PortfolioHoldingResponse;
import com.example.advisor.portfolio.dto.PortfolioHoldingSaveRequest;
import com.example.advisor.portfolio.dto.PortfolioPerformanceSummaryResponse;
import com.example.advisor.portfolio.dto.PortfolioProductAssetAllocationRequest;
import com.example.advisor.portfolio.dto.PortfolioProductAssetAllocationResponse;
import com.example.advisor.portfolio.dto.PortfolioProductChartsResponse;
import com.example.advisor.portfolio.dto.PortfolioProductCreateRequest;
import com.example.advisor.portfolio.dto.PortfolioProductFormRequest;
import com.example.advisor.portfolio.dto.PortfolioProductDetailResponse;
import com.example.advisor.portfolio.dto.PortfolioProductQueryRequest;
import com.example.advisor.portfolio.dto.PortfolioProductRiskMetricResponse;
import com.example.advisor.portfolio.dto.PortfolioProductResponse;
import com.example.advisor.portfolio.dto.PortfolioProductStatusUpdateRequest;
import com.example.advisor.portfolio.dto.PortfolioProductUpdateRequest;
import com.example.advisor.portfolio.dto.ProductApprovalSubmitRequest;
import com.example.advisor.portfolio.dto.ProductPerformanceResponse;
import com.example.advisor.portfolio.dto.ProductRiskCheckResponse;
import com.example.advisor.portfolio.service.PortfolioHoldingService;
import com.example.advisor.portfolio.service.PortfolioProductService;
import com.example.advisor.portfolio.service.ProductApprovalService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/portfolio-products")
public class PortfolioProductController {

    private final PortfolioProductService portfolioProductService;
    private final PortfolioHoldingService portfolioHoldingService;
    private final ProductApprovalService productApprovalService;

    @GetMapping
    public ApiResponse<PageResult<PortfolioProductResponse>> searchProducts(@Valid PortfolioProductQueryRequest request) {
        return ApiResponse.ok(portfolioProductService.searchProducts(request));
    }

    @GetMapping("/available-strategies")
    public ApiResponse<List<AvailableStrategyResponse>> listAvailableStrategies() {
        return ApiResponse.ok(portfolioProductService.listAvailableStrategies());
    }

    @GetMapping("/{productId}")
    public ApiResponse<PortfolioProductDetailResponse> getProductDetail(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        return ApiResponse.ok(portfolioProductService.getProductDetail(productId));
    }

    @PostMapping("/save-form")
    public ApiResponse<Map<String, Long>> saveForm(@Valid @RequestBody PortfolioProductFormRequest request) {
        return ApiResponse.ok(Map.of("productId", portfolioProductService.saveProductForm(request)));
    }

    @PostMapping
    public ApiResponse<Map<String, Long>> createProduct(@Valid @RequestBody PortfolioProductCreateRequest request) {
        return ApiResponse.ok(Map.of("productId", portfolioProductService.createProduct(request)));
    }

    @PutMapping("/{productId}")
    public ApiResponse<Void> updateProduct(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId,
            @Valid @RequestBody PortfolioProductUpdateRequest request) {
        portfolioProductService.updateProduct(productId, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{productId}/status")
    public ApiResponse<Void> updateStatus(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId,
            @Valid @RequestBody PortfolioProductStatusUpdateRequest request) {
        portfolioProductService.updateStatus(productId, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{productId}/list")
    public ApiResponse<Void> listProduct(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        portfolioProductService.listProduct(productId);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{productId}/suspend")
    public ApiResponse<Void> suspendProduct(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        portfolioProductService.suspendProduct(productId);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{productId}/publish")
    public ApiResponse<Void> publishProduct(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        portfolioProductService.listProduct(productId);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{productId}/resume")
    public ApiResponse<Void> resumeProduct(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        portfolioProductService.resumeProduct(productId);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{productId}/offline")
    public ApiResponse<Void> offlineProduct(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        portfolioProductService.offlineProduct(productId);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{productId}/terminate")
    public ApiResponse<Void> terminateProduct(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        portfolioProductService.terminateProduct(productId);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{productId}/withdraw-audit")
    public ApiResponse<Void> withdrawAudit(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        portfolioProductService.withdrawAudit(productId);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{productId}/sync-strategy")
    public ApiResponse<Void> syncStrategy(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        portfolioProductService.syncStrategy(productId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/{productId}/funds")
    public ApiResponse<List<PortfolioHoldingResponse>> listFunds(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        return ApiResponse.ok(portfolioHoldingService.listHoldings(productId));
    }

    @PutMapping("/{productId}/funds")
    public ApiResponse<Void> saveFunds(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId,
            @Valid @RequestBody PortfolioHoldingSaveRequest request) {
        request.setProductId(productId);
        portfolioProductService.saveProductHoldings(request);
        return ApiResponse.ok(null);
    }

    @GetMapping("/{productId}/asset-allocation")
    public ApiResponse<List<PortfolioProductAssetAllocationResponse>> listAssetAllocation(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        return ApiResponse.ok(portfolioProductService.listAssetAllocations(productId));
    }

    @PutMapping("/{productId}/asset-allocation")
    public ApiResponse<Void> saveAssetAllocation(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId,
            @Valid @RequestBody List<PortfolioProductAssetAllocationRequest> request) {
        portfolioProductService.saveAssetAllocations(productId, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{productId}/validate")
    public ApiResponse<ProductRiskCheckResponse> validateProduct(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        return ApiResponse.ok(portfolioProductService.validateProduct(productId));
    }

    @PostMapping("/{productId}/submit-audit")
    public ApiResponse<Map<String, Long>> submitAudit(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId,
            @RequestBody(required = false) ProductApprovalSubmitRequest request) {
        ProductApprovalSubmitRequest submitRequest = request == null ? new ProductApprovalSubmitRequest() : request;
        submitRequest.setProductId(productId);
        return ApiResponse.ok(Map.of("approvalId", productApprovalService.submitApproval(submitRequest)));
    }

    @GetMapping("/{productId}/nav")
    public ApiResponse<List<ProductPerformanceResponse>> listNav(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        return ApiResponse.ok(portfolioProductService.listNav(productId));
    }

    @GetMapping("/{productId}/return")
    public ApiResponse<PortfolioPerformanceSummaryResponse> getReturn(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        return ApiResponse.ok(portfolioProductService.getPerformanceSummary(productId));
    }

    @GetMapping("/{productId}/risk")
    public ApiResponse<List<PortfolioProductRiskMetricResponse>> listRiskMetrics(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        return ApiResponse.ok(portfolioProductService.listRiskMetrics(productId));
    }

    @GetMapping("/{productId}/performance")
    public ApiResponse<List<ProductPerformanceResponse>> listPerformance(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        return ApiResponse.ok(portfolioProductService.listPerformance(productId));
    }

    @GetMapping("/{productId}/performance-summary")
    public ApiResponse<PortfolioPerformanceSummaryResponse> getPerformanceSummary(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        return ApiResponse.ok(portfolioProductService.getPerformanceSummary(productId));
    }

    @GetMapping("/{productId}/charts")
    public ApiResponse<PortfolioProductChartsResponse> getCharts(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        return ApiResponse.ok(portfolioProductService.getCharts(productId));
    }
}
