package com.example.advisor.client.controller;

import com.example.advisor.client.dto.ClientFeeItemResponse;
import com.example.advisor.client.dto.ClientFeeQueryRequest;
import com.example.advisor.client.dto.ClientFeeSummaryResponse;
import com.example.advisor.client.service.ClientFeeService;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequiredArgsConstructor
public class ClientFeeController {

    private final ClientFeeService clientFeeService;

    @GetMapping("/api/client/fees")
    public ApiResponse<PageResult<ClientFeeItemResponse>> list(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid ClientFeeQueryRequest request) {
        return ApiResponse.ok(clientFeeService.list(authorization, request));
    }

    @GetMapping("/api/client/fees/summary")
    public ApiResponse<ClientFeeSummaryResponse> summary(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return ApiResponse.ok(clientFeeService.summary(authorization));
    }

    @GetMapping("/api/client/fees/{id}")
    public ApiResponse<ClientFeeItemResponse> detail(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        return ApiResponse.ok(clientFeeService.detail(authorization, id));
    }
}
