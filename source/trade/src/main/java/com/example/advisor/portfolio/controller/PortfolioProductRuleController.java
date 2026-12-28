package com.example.advisor.portfolio.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.portfolio.dto.PortfolioProductRuleRequest;
import com.example.advisor.portfolio.dto.PortfolioProductRuleResponse;
import com.example.advisor.portfolio.dto.PortfolioProductRuleStatusRequest;
import com.example.advisor.portfolio.service.PortfolioProductRuleService;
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

import java.util.Map;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/portfolio-products/{productId}/rule")
public class PortfolioProductRuleController {

    private final PortfolioProductRuleService portfolioProductRuleService;

    private static void checkEditor() {
        if(com.example.advisor.auth.service.impl.WorkspaceAccess.operator()!=null)
            throw new com.example.advisor.common.exception.BusinessException(409,"联合版规则请使用版本管理提交复核");
    }

    @GetMapping
    public ApiResponse<PortfolioProductRuleResponse> getRule(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        return ApiResponse.ok(portfolioProductRuleService.getRule(productId));
    }

    @PostMapping
    public ApiResponse<Map<String, Long>> createRule(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId,
            @Valid @RequestBody PortfolioProductRuleRequest request) {
        checkEditor();
        return ApiResponse.ok(Map.of("ruleId", portfolioProductRuleService.createRule(productId, request)));
    }

    @PutMapping
    public ApiResponse<Void> updateRule(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId,
            @Valid @RequestBody PortfolioProductRuleRequest request) {
        checkEditor();
        portfolioProductRuleService.updateRule(productId, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/status")
    public ApiResponse<Void> updateStatus(
            @PathVariable @Min(value = 1, message = "productId must be greater than 0") Long productId,
            @Valid @RequestBody PortfolioProductRuleStatusRequest request) {
        checkEditor();
        portfolioProductRuleService.updateStatus(productId, request);
        return ApiResponse.ok(null);
    }
}
