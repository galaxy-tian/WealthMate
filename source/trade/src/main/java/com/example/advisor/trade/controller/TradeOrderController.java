package com.example.advisor.trade.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.trade.dto.TradeOrderDetailResponse;
import com.example.advisor.trade.dto.TradeOrderQueryRequest;
import com.example.advisor.trade.dto.TradeOrderRejectRequest;
import com.example.advisor.trade.dto.TradeOrderResponse;
import com.example.advisor.trade.service.TradeOrderService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/trade-orders")
public class TradeOrderController {

    private final TradeOrderService tradeOrderService;

    @GetMapping
    public ApiResponse<PageResult<TradeOrderResponse>> searchOrders(@Valid TradeOrderQueryRequest request) {
        return ApiResponse.ok(tradeOrderService.searchOrders(request));
    }

    @GetMapping("/{orderId}")
    public ApiResponse<TradeOrderDetailResponse> getOrderDetail(
            @PathVariable @Min(value = 1, message = "orderId must be greater than 0") Long orderId) {
        return ApiResponse.ok(tradeOrderService.getOrderDetail(orderId));
    }

    @PostMapping("/{orderId}/submit")
    public ApiResponse<Void> submitOrder(
            @PathVariable @Min(value = 1, message = "orderId must be greater than 0") Long orderId) {
        tradeOrderService.submitOrder(orderId);
        return ApiResponse.ok(null);
    }

    @PostMapping("/reject")
    public ApiResponse<Void> rejectOrder(@Valid @RequestBody TradeOrderRejectRequest request) {
        tradeOrderService.rejectOrder(request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{orderId}/reject")
    public ApiResponse<Void> rejectOrderById(
            @PathVariable @Min(value = 1, message = "orderId must be greater than 0") Long orderId,
            @RequestBody(required = false) TradeOrderRejectRequest request) {
        tradeOrderService.rejectOrder(orderId, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{orderId}/cancel")
    public ApiResponse<Void> cancelOrder(
            @PathVariable @Min(value = 1, message = "orderId must be greater than 0") Long orderId) {
        tradeOrderService.cancelOrder(orderId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/{orderId}/settlements")
    public ApiResponse<java.util.List<com.example.advisor.trade.dto.DeliveryOrderResponse>> listSettlements(
            @PathVariable @Min(value = 1, message = "orderId must be greater than 0") Long orderId) {
        return ApiResponse.ok(tradeOrderService.listSettlements(orderId));
    }
}
