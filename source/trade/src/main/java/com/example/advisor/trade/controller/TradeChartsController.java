package com.example.advisor.trade.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.trade.dto.TradeChartsResponse;
import com.example.advisor.trade.service.TradeChartsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/trades")
public class TradeChartsController {

    private final TradeChartsService tradeChartsService;

    @GetMapping("/charts")
    public ApiResponse<TradeChartsResponse> getCharts(@RequestParam(required = false) Integer days) {
        return ApiResponse.ok(tradeChartsService.getCharts(days));
    }
}
