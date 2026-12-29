package com.example.advisor.client.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.trade.dto.ClientPurchasePreviewRequest;
import com.example.advisor.trade.dto.ClientPurchaseSubmitRequest;
import com.example.advisor.trade.dto.ClientRedemptionPreviewRequest;
import com.example.advisor.trade.dto.ClientRedemptionSubmitRequest;
import com.example.advisor.trade.dto.ClientTradePreviewResponse;
import com.example.advisor.trade.dto.ClientTradeSubmitResponse;
import com.example.advisor.trade.service.ClientTradeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ClientTradeWriteController {

    private final ClientTradeService clientTradeService;

    @PostMapping("/api/client/purchases/preview")
    public ApiResponse<ClientTradePreviewResponse> previewPurchase(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody ClientPurchasePreviewRequest request) {
        return ApiResponse.ok(clientTradeService.previewPurchase(authorization, request));
    }

    @PostMapping("/api/client/purchases")
    public ApiResponse<ClientTradeSubmitResponse> submitPurchase(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody ClientPurchaseSubmitRequest request) {
        return ApiResponse.ok(clientTradeService.submitPurchase(authorization, request));
    }

    @PostMapping("/api/client/redemptions/preview")
    public ApiResponse<ClientTradePreviewResponse> previewRedemption(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody ClientRedemptionPreviewRequest request) {
        return ApiResponse.ok(clientTradeService.previewRedemption(authorization, request));
    }

    @PostMapping("/api/client/redemptions")
    public ApiResponse<ClientTradeSubmitResponse> submitRedemption(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody ClientRedemptionSubmitRequest request) {
        return ApiResponse.ok(clientTradeService.submitRedemption(authorization, request));
    }

    @GetMapping("/api/client/trades/result")
    public ApiResponse<ClientTradeSubmitResponse> result(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam String tradeType,
            @RequestParam String clientRequestId) {
        return ApiResponse.ok(clientTradeService.resultByClientRequestId(authorization, tradeType, clientRequestId));
    }
}
