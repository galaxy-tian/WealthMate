package com.example.advisor.fund.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.fund.dto.FundCompanyDetailResponse;
import com.example.advisor.fund.dto.FundCompanyQueryRequest;
import com.example.advisor.fund.dto.FundCompanyResponse;
import com.example.advisor.fund.service.FundCompanyService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/fund-companies")
public class FundCompanyController {

    private final FundCompanyService fundCompanyService;

    @GetMapping
    public ApiResponse<PageResult<FundCompanyResponse>> searchCompanies(@Valid FundCompanyQueryRequest request) {
        return ApiResponse.ok(fundCompanyService.searchCompanies(request));
    }

    @GetMapping("/{companyId}")
    public ApiResponse<FundCompanyDetailResponse> getCompanyDetail(@PathVariable @Min(value = 1, message = "companyId must be greater than 0") Long companyId) {
        return ApiResponse.ok(fundCompanyService.getCompanyDetail(companyId));
    }
}
