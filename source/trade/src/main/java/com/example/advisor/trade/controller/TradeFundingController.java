package com.example.advisor.trade.controller;

import com.example.advisor.auth.service.impl.WorkspaceAccess;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.trade.service.TradeOrderService;
import com.example.advisor.trade.service.impl.*;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/operation/funding")
@ConditionalOnProperty(name="trade.funding.enabled",havingValue="true")
@RequiredArgsConstructor
public class TradeFundingController {
    private final TradeFunding funding;
    private final FundingDesk desk;
    private final FundingCalendar clock;
    private final TradeOrderService orders;
    @GetMapping public ApiResponse<FundingDesk.Page> list(@RequestParam(defaultValue="") String keyword,
        @RequestParam(defaultValue="") String state,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="false") boolean monitor) {
        return ApiResponse.ok(desk.search(keyword,state,page,monitor));
    }
    @GetMapping("/orders/{id}") public ApiResponse<Map<String,Object>> details(@PathVariable long id) {
        return ApiResponse.ok(desk.detail(id));
    }
    @GetMapping("/drift/{id}") public ApiResponse<List<Map<String,Object>>> drift(@PathVariable long id) {
        return ApiResponse.ok(desk.drift(id));
    }
    @PostMapping("/orders/{id}/split") public ApiResponse<Long> split(@PathVariable long id) {
        WorkspaceAccess.requireOperator();
        return ApiResponse.ok(orders.submitSellStage(id));
    }
    @PostMapping("/deliveries/{id}/receipts") public ApiResponse<TradeFunding.Result> deposit(@PathVariable long id,@RequestBody TradeFunding.Deposit body) {
        return ApiResponse.ok(funding.deposit(id,body));
    }
    public record Advance(LocalDate expected) {}
    @PostMapping("/advance") public ApiResponse<FundingCalendar.Clock> advance(@RequestBody Advance body) {
        WorkspaceAccess.requireOperator();
        return ApiResponse.ok(clock.advance(body.expected));
    }
}
