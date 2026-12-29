package com.example.advisor.trade.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.trade.dto.AccountDeviationResponse;
import com.example.advisor.trade.dto.AccountPositionResponse;
import com.example.advisor.trade.dto.WealthAccountOpenRequest;
import com.example.advisor.trade.dto.WealthAccountQueryRequest;
import com.example.advisor.trade.dto.PurchasePosting;
import com.example.advisor.trade.dto.WealthAccountResponse;
import com.example.advisor.trade.service.WealthAccountService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/wealth-accounts")
public class WealthAccountController {

    private final WealthAccountService wealthAccountService;

    @PostMapping("/open")
    public ApiResponse<Long> openAccount(@RequestBody WealthAccountOpenRequest request,
            @org.springframework.web.bind.annotation.RequestAttribute(value="boundCustomer", required=false) Long customer) {
        if (customer != null && !customer.equals(request.getCustomerId()))
            throw new com.example.advisor.common.exception.BusinessException(403, "当前账号无权访问该页面。");
        return ApiResponse.ok(wealthAccountService.openAccount(request));
    }

    @GetMapping
    public ApiResponse<PageResult<WealthAccountResponse>> searchAccounts(@Valid WealthAccountQueryRequest request) {
        return ApiResponse.ok(wealthAccountService.searchAccounts(request));
    }

    @GetMapping("/customer/{customerId}")
    public ApiResponse<List<WealthAccountResponse>> listByCustomer(
            @PathVariable @Min(value = 1, message = "customerId must be greater than 0") Long customerId) {
        return ApiResponse.ok(wealthAccountService.listByCustomer(customerId));
    }

    @GetMapping("/{wealthAccountId}")
    public ApiResponse<WealthAccountResponse> getDetail(
            @PathVariable @Min(value = 1, message = "wealthAccountId must be greater than 0") Long wealthAccountId) {
        return ApiResponse.ok(wealthAccountService.getDetail(wealthAccountId));
    }

    @GetMapping("/{wealthAccountId}/purchase-postings")
    public ApiResponse<List<PurchasePosting>> purchasePostings(@PathVariable @Min(1) Long wealthAccountId) {
        return ApiResponse.ok(wealthAccountService.purchasePostings(wealthAccountId));
    }

    @GetMapping("/{wealthAccountId}/holdings")
    public ApiResponse<List<AccountPositionResponse>> listHoldings(
            @PathVariable @Min(value = 1, message = "wealthAccountId must be greater than 0") Long wealthAccountId) {
        return ApiResponse.ok(wealthAccountService.listPositions(wealthAccountId));
    }

    @GetMapping("/{wealthAccountId}/positions")
    public ApiResponse<List<AccountPositionResponse>> listPositions(
            @PathVariable @Min(value = 1, message = "wealthAccountId must be greater than 0") Long wealthAccountId) {
        return ApiResponse.ok(wealthAccountService.listPositions(wealthAccountId));
    }

    @PostMapping("/{wealthAccountId}/deviation-analysis")
    public ApiResponse<AccountDeviationResponse> analyzeDeviation(
            @PathVariable @Min(value = 1, message = "wealthAccountId must be greater than 0") Long wealthAccountId) {
        return ApiResponse.ok(wealthAccountService.analyzeDeviation(wealthAccountId));
    }

    @GetMapping("/{wealthAccountId}/deviation")
    public ApiResponse<AccountDeviationResponse> getDeviation(
            @PathVariable @Min(value = 1, message = "wealthAccountId must be greater than 0") Long wealthAccountId) {
        return ApiResponse.ok(wealthAccountService.analyzeDeviation(wealthAccountId));
    }
}
