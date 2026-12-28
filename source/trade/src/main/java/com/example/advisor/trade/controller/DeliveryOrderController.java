package com.example.advisor.trade.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.trade.dto.DeliveryMockRequest;
import com.example.advisor.trade.dto.DeliveryOrderQueryRequest;
import com.example.advisor.trade.dto.DeliveryOrderResponse;
import com.example.advisor.trade.service.DeliveryOrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/delivery-orders")
public class DeliveryOrderController {

    private final DeliveryOrderService deliveryOrderService;

    @GetMapping
    public ApiResponse<PageResult<DeliveryOrderResponse>> searchDeliveries(@Valid DeliveryOrderQueryRequest request) {
        return ApiResponse.ok(deliveryOrderService.searchDeliveries(request));
    }

    @PostMapping("/mock-confirm")
    public ApiResponse<Void> mockConfirm(@Valid @RequestBody DeliveryMockRequest request) {
        deliveryOrderService.mockConfirm(request);
        return ApiResponse.ok(null);
    }
}
