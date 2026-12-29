package com.example.advisor.client.controller;

import com.example.advisor.client.dto.ClientSuitabilityCheckRequest;
import com.example.advisor.client.dto.ClientSuitabilityCheckResponse;
import com.example.advisor.client.service.ClientSuitabilityService;
import com.example.advisor.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/client/suitability")
public class ClientSuitabilityController {

    private final ClientSuitabilityService clientSuitabilityService;

    @PostMapping("/check")
    public ApiResponse<ClientSuitabilityCheckResponse> check(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody ClientSuitabilityCheckRequest request) {
        return ApiResponse.ok(clientSuitabilityService.check(authorization, request));
    }
}
