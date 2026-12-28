package com.example.advisor.fund.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.fund.dto.FundAnalyticsResponse;
import com.example.advisor.fund.dto.FundChartsResponse;
import com.example.advisor.fund.dto.FundListResponse;
import com.example.advisor.fund.dto.FundNavDTO;
import com.example.advisor.fund.dto.FundProfileResponse;
import com.example.advisor.fund.dto.FundQueryRequest;
import com.example.advisor.fund.service.FundAnalyticsService;
import com.example.advisor.fund.service.FundResearchService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/funds")
public class FundResearchController {

    private final FundResearchService fundResearchService;
    private final FundAnalyticsService fundAnalyticsService;

    @GetMapping
    public ApiResponse<PageResult<FundListResponse>> searchFunds(@Valid FundQueryRequest request) {
        return ApiResponse.ok(fundResearchService.searchFunds(request));
    }

    @GetMapping("/{fundId}/profile")
    public ApiResponse<FundProfileResponse> getFundProfile(@PathVariable @Min(value = 1, message = "fundId must be greater than 0") Long fundId) {
        return ApiResponse.ok(fundResearchService.getFundProfile(fundId));
    }

    @GetMapping("/{fundId}/nav")
    public ApiResponse<List<FundNavDTO>> listNavs(@PathVariable @Min(value = 1, message = "fundId must be greater than 0") Long fundId,
                                                  @RequestParam(required = false) LocalDate startDate,
                                                  @RequestParam(required = false) LocalDate endDate,
                                                  @RequestParam(required = false) Integer days) {
        return ApiResponse.ok(fundAnalyticsService.listNavs(fundId, startDate, endDate, days));
    }

    @GetMapping("/{fundId}/analytics")
    public ApiResponse<FundAnalyticsResponse> getAnalytics(@PathVariable @Min(value = 1, message = "fundId must be greater than 0") Long fundId,
                                                           @RequestParam(required = false) Integer days) {
        return ApiResponse.ok(fundAnalyticsService.getFundAnalytics(fundId, days));
    }

    @GetMapping("/{fundId}/charts")
    public ApiResponse<FundChartsResponse> getCharts(@PathVariable @Min(value = 1, message = "fundId must be greater than 0") Long fundId,
                                                     @RequestParam(required = false) Integer days) {
        return ApiResponse.ok(fundAnalyticsService.getFundCharts(fundId, days));
    }
}
