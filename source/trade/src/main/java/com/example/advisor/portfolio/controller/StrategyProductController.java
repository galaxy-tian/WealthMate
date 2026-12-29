package com.example.advisor.portfolio.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.portfolio.dto.PortfolioProductCreateRequest;
import com.example.advisor.portfolio.service.PortfolioProductService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/strategies")
public class StrategyProductController {

    private final PortfolioProductService portfolioProductService;

    @PostMapping("/{strategyId}/create-product")
    public ApiResponse<Map<String, Long>> createProductFromStrategy(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId,
            @Valid @RequestBody PortfolioProductCreateRequest request) {
        return ApiResponse.ok(Map.of("productId", portfolioProductService.createProductFromStrategy(strategyId, request)));
    }
}
