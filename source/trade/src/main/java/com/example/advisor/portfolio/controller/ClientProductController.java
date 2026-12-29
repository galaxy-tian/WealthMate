package com.example.advisor.portfolio.controller;

import com.example.advisor.client.dto.ClientDisclosureItemResponse;
import com.example.advisor.client.dto.ClientDisclosureQueryRequest;
import com.example.advisor.client.service.ClientDisclosureService;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.dto.PortfolioProductDetailResponse;
import com.example.advisor.portfolio.dto.PortfolioProductQueryRequest;
import com.example.advisor.portfolio.dto.PortfolioProductResponse;
import com.example.advisor.portfolio.dto.PortfolioProductRuleResponse;
import com.example.advisor.portfolio.service.PortfolioProductRuleService;
import com.example.advisor.portfolio.service.PortfolioProductService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/client/products")
public class ClientProductController {

    private final PortfolioProductService portfolioProductService;
    private final PortfolioProductRuleService portfolioProductRuleService;
    private final ClientDisclosureService clientDisclosureService;

    @GetMapping
    public ApiResponse<PageResult<PortfolioProductResponse>> listProducts(@Valid PortfolioProductQueryRequest request) {
        request.setStatus("LISTED");
        PageResult<PortfolioProductResponse> result = portfolioProductService.searchProducts(request);
        result.getRecords().forEach(this::sanitizeClientItem);
        return ApiResponse.ok(result);
    }

    @GetMapping("/{productId}")
    public ApiResponse<PortfolioProductDetailResponse> getProduct(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        PortfolioProductDetailResponse detail = portfolioProductService.getProductDetail(productId);
        if (!"LISTED".equals(detail.getStatus())) {
            throw new BusinessException(404, "client product does not exist");
        }
        sanitizeClientDetail(detail);
        return ApiResponse.ok(detail);
    }

    @GetMapping("/{productId}/rule")
    public ApiResponse<PortfolioProductRuleResponse> getRule(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        ensureListed(productId);
        PortfolioProductRuleResponse rule = portfolioProductRuleService.getRule(productId);
        sanitizeClientRule(rule);
        return ApiResponse.ok(rule);
    }

    @GetMapping("/{productId}/disclosures")
    public ApiResponse<PageResult<ClientDisclosureItemResponse>> listDisclosures(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId,
            @Valid ClientDisclosureQueryRequest request) {
        ensureListed(productId);
        request.setProductId(productId);
        return ApiResponse.ok(clientDisclosureService.list(authorization, request));
    }

    private void ensureListed(Long productId) {
        PortfolioProductDetailResponse detail = portfolioProductService.getProductDetail(productId);
        if (!"LISTED".equals(detail.getStatus())) {
            throw new BusinessException(404, "client product does not exist");
        }
    }

    private void sanitizeClientDetail(PortfolioProductDetailResponse detail) {
        detail.setStrategyVersion(null);
        if(detail.getFormMetadata()!=null)detail.getFormMetadata().remove(java.util.List.of("approvalRemark","reviewer"));
        detail.setVersion(null);
        detail.setApprovals(null);
        detail.setRiskRules(null);
        detail.setVersions(null);
        detail.setCreatorName(null);
        sanitizeClientRule(detail.getRule());
        // The dedicated client disclosures endpoint enforces holder scope and publication status.
        detail.setDisclosures(java.util.List.of());
    }

    private void sanitizeClientItem(PortfolioProductResponse item) {
        item.setStrategyVersion(null);
        item.setVersion(null);
        item.setCreatorName(null);
        item.setCreatedAt(null);
        item.setUpdatedAt(null);
        item.setListedTime(null);
        item.setTerminatedTime(null);
    }

    private void sanitizeClientRule(PortfolioProductRuleResponse rule) {
        if (rule == null) {
            return;
        }
        rule.setCreatedAt(null);
        rule.setUpdatedAt(null);
    }
}
