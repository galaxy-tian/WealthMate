package com.example.advisor.trade.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.trade.dto.SettlementConfirmRequest;
import com.example.advisor.trade.service.TradeSettlementService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/trades/settlements")
public class TradeSettlementController {

    private final TradeSettlementService tradeSettlementService;

    @PostMapping("/confirm")
    public ApiResponse<Void> confirmSettlement(@RequestBody SettlementConfirmRequest request) {
        tradeSettlementService.confirmSettlement(request);
        return ApiResponse.ok(null);
    }
}
