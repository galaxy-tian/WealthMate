package com.example.advisor.ai.controller;

import com.example.advisor.ai.dto.AiAnalysisResponse;
import com.example.advisor.ai.dto.PortfolioDiagnosisResponse;
import com.example.advisor.ai.service.AiStructuredAnalysisService;
import com.example.advisor.ai.service.PortfolioDiagnosisService;
import com.example.advisor.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequiredArgsConstructor
public class PortfolioDiagnosisController {

    private final PortfolioDiagnosisService portfolioDiagnosisService;
    private final AiStructuredAnalysisService structuredAnalysisService;

    @GetMapping("/api/client/ai/portfolio-diagnosis")
    public ApiResponse<PortfolioDiagnosisResponse> diagnose(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return ApiResponse.ok(portfolioDiagnosisService.diagnose(authorization));
    }

    @PostMapping("/api/client/ai/portfolio-diagnosis")
    public ApiResponse<AiAnalysisResponse> structuredDiagnose(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody(required = false) Map<String, String> request) {
        return ApiResponse.ok(structuredAnalysisService.portfolioDiagnosis(authorization, clientRequestId(request)));
    }

    private String clientRequestId(Map<String, String> request) {
        return request == null ? null : request.get("clientRequestId");
    }
}
