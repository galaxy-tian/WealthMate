package com.example.advisor.portfolio.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.portfolio.dto.ProductPerformanceResponse;
import com.example.advisor.portfolio.service.ProductPerformanceService;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/product-performance")
public class ProductPerformanceController {

    private final ProductPerformanceService productPerformanceService;

    @GetMapping
    public ApiResponse<List<ProductPerformanceResponse>> listPerformance(
            @RequestParam @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        return ApiResponse.ok(productPerformanceService.listPerformance(productId));
    }
}
