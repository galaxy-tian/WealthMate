package com.example.advisor.fund.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.fund.entity.FundHolding;
import com.example.advisor.fund.entity.FundIndustryAllocation;
import com.example.advisor.fund.entity.FundReturn;
import com.example.advisor.fund.entity.FundRiskMetric;
import com.example.advisor.fund.service.FundAnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class FundAnalyticsController {

    private final FundAnalyticsService fundAnalyticsService;

    @GetMapping("/api/fund-returns")
    public ApiResponse<PageResult<FundReturn>> searchReturns(@RequestParam(required = false) Long fundId,
                                                             @RequestParam(defaultValue = "1") Integer pageNo,
                                                             @RequestParam(defaultValue = "10") Integer pageSize) {
        return ApiResponse.ok(fundAnalyticsService.searchReturns(fundId, pageNo, pageSize));
    }

    @GetMapping("/api/fund-risk-metrics")
    public ApiResponse<PageResult<FundRiskMetric>> searchRiskMetrics(@RequestParam(required = false) Long fundId,
                                                                     @RequestParam(defaultValue = "1") Integer pageNo,
                                                                     @RequestParam(defaultValue = "10") Integer pageSize) {
        return ApiResponse.ok(fundAnalyticsService.searchRiskMetrics(fundId, pageNo, pageSize));
    }

    @GetMapping("/api/fund-holdings")
    public ApiResponse<PageResult<FundHolding>> searchHoldings(@RequestParam(required = false) Long fundId,
                                                               @RequestParam(defaultValue = "1") Integer pageNo,
                                                               @RequestParam(defaultValue = "10") Integer pageSize) {
        return ApiResponse.ok(fundAnalyticsService.searchHoldings(fundId, pageNo, pageSize));
    }

    @GetMapping("/api/fund-industry-allocations")
    public ApiResponse<PageResult<FundIndustryAllocation>> searchIndustryAllocations(@RequestParam(required = false) Long fundId,
                                                                                    @RequestParam(defaultValue = "1") Integer pageNo,
                                                                                    @RequestParam(defaultValue = "10") Integer pageSize) {
        return ApiResponse.ok(fundAnalyticsService.searchIndustryAllocations(fundId, pageNo, pageSize));
    }
}
