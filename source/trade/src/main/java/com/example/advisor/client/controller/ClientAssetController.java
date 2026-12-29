package com.example.advisor.client.controller;

import com.example.advisor.client.dto.ClientAssetSummaryResponse;
import com.example.advisor.client.dto.ClientFlowQueryRequest;
import com.example.advisor.client.dto.ClientHomeSummaryResponse;
import com.example.advisor.client.dto.ClientIncomeItemResponse;
import com.example.advisor.client.dto.ClientIncomeQueryRequest;
import com.example.advisor.client.dto.ClientProfileSummaryResponse;
import com.example.advisor.client.dto.ClientTransactionFlowItemResponse;
import com.example.advisor.client.service.ClientAssetService;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequiredArgsConstructor
public class ClientAssetController {

    private final ClientAssetService clientAssetService;

    @GetMapping("/api/client/home/summary")
    public ApiResponse<ClientHomeSummaryResponse> homeSummary(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return ApiResponse.ok(clientAssetService.homeSummary(authorization));
    }

    @GetMapping("/api/client/wealth-account/current")
    public ApiResponse<ClientAssetSummaryResponse> currentAccount(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return ApiResponse.ok(clientAssetService.currentAccount(authorization));
    }

    @GetMapping("/api/client/assets/summary")
    public ApiResponse<ClientAssetSummaryResponse> assetSummary(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return ApiResponse.ok(clientAssetService.assetSummary(authorization));
    }

    @GetMapping("/api/client/profile/summary")
    public ApiResponse<ClientProfileSummaryResponse> profileSummary(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return ApiResponse.ok(clientAssetService.profileSummary(authorization));
    }

    @GetMapping("/api/client/income-details")
    public ApiResponse<PageResult<ClientIncomeItemResponse>> incomeDetails(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid ClientIncomeQueryRequest request) {
        return ApiResponse.ok(clientAssetService.incomeDetails(authorization, request));
    }

    @GetMapping("/api/client/transaction-flows")
    public ApiResponse<PageResult<ClientTransactionFlowItemResponse>> transactionFlows(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid ClientFlowQueryRequest request) {
        return ApiResponse.ok(clientAssetService.transactionFlows(authorization, request));
    }
}
