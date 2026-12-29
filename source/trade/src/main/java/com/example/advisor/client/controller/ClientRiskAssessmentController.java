package com.example.advisor.client.controller;

import com.example.advisor.client.dto.ClientRiskAssessmentResponse;
import com.example.advisor.client.dto.ClientRiskAssessmentSubmitRequest;
import com.example.advisor.client.dto.ClientRiskQuestionnaireResponse;
import com.example.advisor.client.service.ClientRiskAssessmentService;
import com.example.advisor.common.api.ApiResponse;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/client/risk-assessments")
public class ClientRiskAssessmentController {

    private final ClientRiskAssessmentService clientRiskAssessmentService;

    @GetMapping("/current-questionnaire")
    public ApiResponse<ClientRiskQuestionnaireResponse> currentQuestionnaire(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return ApiResponse.ok(clientRiskAssessmentService.currentQuestionnaire(authorization));
    }

    @GetMapping("/latest")
    public ApiResponse<ClientRiskAssessmentResponse> latest(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return ApiResponse.ok(clientRiskAssessmentService.latest(authorization));
    }

    @PostMapping
    public ApiResponse<ClientRiskAssessmentResponse> submit(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody ClientRiskAssessmentSubmitRequest request) {
        return ApiResponse.ok(clientRiskAssessmentService.submit(authorization, request));
    }

    @GetMapping("/{id}")
    public ApiResponse<ClientRiskAssessmentResponse> detail(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        return ApiResponse.ok(clientRiskAssessmentService.detail(authorization, id));
    }
}
