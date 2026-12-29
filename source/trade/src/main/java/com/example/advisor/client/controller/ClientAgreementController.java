package com.example.advisor.client.controller;

import com.example.advisor.client.dto.ClientAgreementResponse;
import com.example.advisor.client.dto.ClientAgreementSignRequest;
import com.example.advisor.client.service.ClientAgreementFacadeService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/client/agreements")
public class ClientAgreementController {

    private final ClientAgreementFacadeService clientAgreementFacadeService;

    @GetMapping("/required")
    public ApiResponse<List<ClientAgreementResponse>> required(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam @Min(value = 1, message = "productId must be greater than 0") Long productId) {
        return ApiResponse.ok(clientAgreementFacadeService.required(authorization, productId));
    }

    @GetMapping("/signed")
    public ApiResponse<List<ClientAgreementResponse>> signed(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(required = false) Long productId) {
        return ApiResponse.ok(clientAgreementFacadeService.signed(authorization, productId));
    }

    @GetMapping("/{agreementId}")
    public ApiResponse<ClientAgreementResponse> detail(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable @Min(value = 1, message = "agreementId must be greater than 0") Long agreementId,
            @RequestParam(required = false) Long productId) {
        return ApiResponse.ok(clientAgreementFacadeService.detail(authorization, agreementId, productId));
    }

    @PostMapping("/{agreementId}/sign")
    public ApiResponse<ClientAgreementResponse> sign(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable @Min(value = 1, message = "agreementId must be greater than 0") Long agreementId,
            @RequestBody ClientAgreementSignRequest request) {
        return ApiResponse.ok(clientAgreementFacadeService.sign(authorization, agreementId, request));
    }
}
