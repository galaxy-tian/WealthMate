package com.example.advisor.trade.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.trade.dto.ClientTradeRequest;
import com.example.advisor.trade.service.ClientTradeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/client/trades")
public class ClientTradeController {

    private final ClientTradeService clientTradeService;

    @PostMapping("/buy")
    public ApiResponse<Long> buyPortfolio(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody ClientTradeRequest request) {
        return ApiResponse.ok(clientTradeService.buyPortfolio(authorization, request));
    }

    @PostMapping("/redeem")
    public ApiResponse<Long> redeemPortfolio(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody ClientTradeRequest request) {
        return ApiResponse.ok(clientTradeService.redeemPortfolio(authorization, request));
    }
}
