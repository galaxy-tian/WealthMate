package com.example.advisor.trade.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.trade.service.impl.*;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/operation/trade-channel")
@ConditionalOnProperty(name="trade.channel.enabled",havingValue="true")
@RequiredArgsConstructor
public class TradeChannelController {
    private final TradeCalendar calendar;
    private final TradeChannel channel;
    public record Estimate(long productId,String direction,LocalDateTime submittedAt) {}
    @PostMapping("/calendar") public ApiResponse<TradeCalendar.Plan> estimate(@RequestBody Estimate request) {
        return ApiResponse.ok(calendar.preview(request.productId(),request.direction(),request.submittedAt()));
    }
    @GetMapping public ApiResponse<TradeChannel.Page> list(@RequestParam(defaultValue="") String keyword,
            @RequestParam(defaultValue="") String state,@RequestParam(defaultValue="1") int page) {
        return ApiResponse.ok(channel.search(keyword,state,page));
    }
    @GetMapping("/{id}") public ApiResponse<Map<String,Object>> detail(@PathVariable long id) {
        return ApiResponse.ok(channel.detail(id));
    }
    @PostMapping("/{id}/preview") public ApiResponse<TradeChannel.Preview> preview(@PathVariable long id,@RequestBody ChannelReport report) {
        return ApiResponse.ok(channel.preview(id,report));
    }
    @PostMapping("/{id}/receipts") public ApiResponse<TradeChannel.Ack> receive(@PathVariable long id,
            @RequestBody ChannelReport report,@RequestParam(required=false) String replaces) {
        return ApiResponse.ok(channel.receive(id,report,replaces));
    }
    @PostMapping("/{id}/retry") public ApiResponse<Boolean> retry(@PathVariable long id,@RequestParam String receiptNo) {
        channel.retry(id,receiptNo);return ApiResponse.ok(true);
    }
}
