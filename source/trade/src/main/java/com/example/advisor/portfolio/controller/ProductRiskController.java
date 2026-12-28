package com.example.advisor.portfolio.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.portfolio.dto.ProductRiskCheckResponse;
import com.example.advisor.portfolio.service.ProductRiskService;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/product-risk")
public class ProductRiskController {

    private final ProductRiskService productRiskService;

    @GetMapping("/check")
    public ApiResponse<ProductRiskCheckResponse> checkRisk(
            @RequestParam @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        return ApiResponse.ok(productRiskService.checkProductRisk(productId));
    }
}
