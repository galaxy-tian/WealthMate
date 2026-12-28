package com.example.advisor.portfolio.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.portfolio.dto.PortfolioHoldingResponse;
import com.example.advisor.portfolio.dto.PortfolioHoldingSaveRequest;
import com.example.advisor.portfolio.service.PortfolioHoldingService;
import com.example.advisor.portfolio.service.PortfolioProductService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/portfolio-holdings")
public class PortfolioHoldingController {

    private final PortfolioHoldingService portfolioHoldingService;
    private final PortfolioProductService portfolioProductService;

    @PostMapping
    public ApiResponse<Void> saveHoldings(@Valid @RequestBody PortfolioHoldingSaveRequest request) {
        portfolioProductService.saveProductHoldings(request);
        return ApiResponse.ok(null);
    }

    @GetMapping
    public ApiResponse<List<PortfolioHoldingResponse>> listHoldings(
            @RequestParam @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        return ApiResponse.ok(portfolioHoldingService.listHoldings(productId));
    }
}
