package com.example.advisor.fund.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.fund.dto.FundManagerDetailResponse;
import com.example.advisor.fund.dto.FundManagerQueryRequest;
import com.example.advisor.fund.dto.FundManagerResponse;
import com.example.advisor.fund.service.FundManagerService;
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
@RequestMapping("/api/fund-managers")
public class FundManagerController {

    private final FundManagerService fundManagerService;

    @GetMapping
    public ApiResponse<PageResult<FundManagerResponse>> searchManagers(@Valid FundManagerQueryRequest request) {
        return ApiResponse.ok(fundManagerService.searchManagers(request));
    }

    @GetMapping("/{managerId}")
    public ApiResponse<FundManagerDetailResponse> getManagerDetail(@PathVariable @Min(value = 1, message = "managerId must be greater than 0") Long managerId) {
        return ApiResponse.ok(fundManagerService.getManagerDetail(managerId));
    }
}
