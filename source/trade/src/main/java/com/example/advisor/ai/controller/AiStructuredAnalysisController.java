package com.example.advisor.ai.controller;

import com.example.advisor.ai.dto.AiAnalysisResponse;
import com.example.advisor.ai.dto.AiProductComparisonRequest;
import com.example.advisor.ai.service.AiStructuredAnalysisService;
import com.example.advisor.common.api.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequiredArgsConstructor
public class AiStructuredAnalysisController {

    private final AiStructuredAnalysisService structuredAnalysisService;

    @PostMapping("/api/client/ai/risk-explanation")
    public ApiResponse<AiAnalysisResponse> riskExplanation(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody(required = false) Map<String, String> request) {
        return ApiResponse.ok(structuredAnalysisService.riskExplanation(authorization, clientRequestId(request)));
    }

    @PostMapping("/api/client/ai/allocation-advice")
    public ApiResponse<AiAnalysisResponse> allocationAdvice(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody(required = false) Map<String, String> request) {
        return ApiResponse.ok(structuredAnalysisService.allocationAdvice(authorization, clientRequestId(request)));
    }

    @PostMapping("/api/client/ai/product-comparison")
    public ApiResponse<AiAnalysisResponse> productComparison(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody AiProductComparisonRequest request) {
        return ApiResponse.ok(structuredAnalysisService.productComparison(authorization, request));
    }

    private String clientRequestId(Map<String, String> request) {
        return request == null ? null : request.get("clientRequestId");
    }
}
