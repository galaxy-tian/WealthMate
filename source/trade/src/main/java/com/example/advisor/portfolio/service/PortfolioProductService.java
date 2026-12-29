package com.example.advisor.portfolio.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.portfolio.dto.AvailableStrategyResponse;
import com.example.advisor.portfolio.dto.PortfolioProductAssetAllocationRequest;
import com.example.advisor.portfolio.dto.PortfolioProductAssetAllocationResponse;
import com.example.advisor.portfolio.dto.PortfolioProductCreateRequest;
import com.example.advisor.portfolio.dto.PortfolioProductFormRequest;
import com.example.advisor.portfolio.dto.PortfolioHoldingSaveRequest;
import com.example.advisor.portfolio.dto.PortfolioPerformanceSummaryResponse;
import com.example.advisor.portfolio.dto.PortfolioProductChartsResponse;
import com.example.advisor.portfolio.dto.PortfolioProductDetailResponse;
import com.example.advisor.portfolio.dto.PortfolioProductQueryRequest;
import com.example.advisor.portfolio.dto.PortfolioProductResponse;
import com.example.advisor.portfolio.dto.PortfolioProductRiskMetricResponse;
import com.example.advisor.portfolio.dto.PortfolioProductStatusUpdateRequest;
import com.example.advisor.portfolio.dto.PortfolioProductUpdateRequest;
import com.example.advisor.portfolio.dto.ProductPerformanceResponse;
import com.example.advisor.portfolio.dto.ProductRiskCheckResponse;

import java.util.List;

public interface PortfolioProductService {

    Long saveProductForm(PortfolioProductFormRequest request);

    void saveProductHoldings(PortfolioHoldingSaveRequest request);

    Long createProduct(PortfolioProductCreateRequest request);

    Long createProductFromStrategy(Long strategyId, PortfolioProductCreateRequest request);

    Long createHandoffProduct(Long strategyId, PortfolioProductCreateRequest request);

    List<AvailableStrategyResponse> listAvailableStrategies();

    PageResult<PortfolioProductResponse> searchProducts(PortfolioProductQueryRequest request);

    PortfolioProductDetailResponse getProductDetail(Long productId);

    void updateProduct(Long productId, PortfolioProductUpdateRequest request);

    void updateStatus(Long productId, PortfolioProductStatusUpdateRequest request);

    void listProduct(Long productId);

    void suspendProduct(Long productId);

    void resumeProduct(Long productId);

    void offlineProduct(Long productId);

    void terminateProduct(Long productId);

    void withdrawAudit(Long productId);

    void syncStrategy(Long productId);

    List<PortfolioProductAssetAllocationResponse> listAssetAllocations(Long productId);

    void saveAssetAllocations(Long productId, List<PortfolioProductAssetAllocationRequest> requests);

    ProductRiskCheckResponse validateProduct(Long productId);

    List<ProductPerformanceResponse> listNav(Long productId);

    List<ProductPerformanceResponse> listPerformance(Long productId);

    List<PortfolioProductRiskMetricResponse> listRiskMetrics(Long productId);

    PortfolioPerformanceSummaryResponse getPerformanceSummary(Long productId);

    PortfolioProductChartsResponse getCharts(Long productId);
}
