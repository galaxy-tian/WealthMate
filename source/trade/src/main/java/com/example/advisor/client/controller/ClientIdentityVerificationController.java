package com.example.advisor.client.controller;

import com.example.advisor.client.dto.ClientIdentityVerificationRequest;
import com.example.advisor.client.dto.ClientIdentityVerificationResponse;
import com.example.advisor.client.service.ClientIdentityVerificationService;
import com.example.advisor.common.api.ApiResponse;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/client/identity-verification")
public class ClientIdentityVerificationController {

    private final ClientIdentityVerificationService verificationService;

    @GetMapping("/status")
    public ApiResponse<ClientIdentityVerificationResponse> status(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam @Min(value = 1, message = "productId must be greater than 0") Long productId,
            @RequestParam(required = false) String tradeScene) {
        return ApiResponse.ok(verificationService.status(authorization, productId, tradeScene));
    }

    @PostMapping("/verify")
    public ApiResponse<ClientIdentityVerificationResponse> verify(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody ClientIdentityVerificationRequest request) {
        return ApiResponse.ok(verificationService.verify(authorization, request));
    }
}
