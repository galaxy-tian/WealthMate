package com.example.advisor.client.controller;

import com.example.advisor.client.dto.ClientReportDetailResponse;
import com.example.advisor.client.dto.ClientReportItemResponse;
import com.example.advisor.client.dto.ClientReportQueryRequest;
import com.example.advisor.client.dto.ClientReportStatsResponse;
import com.example.advisor.client.dto.GenerateClientReportRequest;
import com.example.advisor.client.service.ClientReportService;
import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.Objects;

@Validated
@RestController
@RequiredArgsConstructor
public class ClientReportController {

    private final ClientReportService clientReportService;
    private final ClientIdentityResolver clientIdentityResolver;

    @GetMapping("/api/client/reports")
    public ApiResponse<PageResult<ClientReportItemResponse>> list(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid ClientReportQueryRequest request) {
        return ApiResponse.ok(clientReportService.list(authorization, request));
    }

    @GetMapping("/api/client/reports/statistics")
    public ApiResponse<ClientReportStatsResponse> stats(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return ApiResponse.ok(clientReportService.stats(authorization));
    }

    @GetMapping("/api/client/reports/{id}")
    public ApiResponse<ClientReportDetailResponse> detail(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        return ApiResponse.ok(clientReportService.detail(authorization, id));
    }

    @PostMapping("/api/client-reports/generate")
    public ApiResponse<Map<String, Long>> generate(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody GenerateClientReportRequest request) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        if (!Objects.equals(client.getCustomerId(), request.getCustomerId())) {
            throw new BusinessException(403, "无权为其他客户生成报告");
        }
        request.setRequesterUserId(client.getUserId());
        return ApiResponse.ok(Map.of("reportId", clientReportService.generate(request)));
    }
}
