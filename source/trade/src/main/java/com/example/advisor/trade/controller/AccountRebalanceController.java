package com.example.advisor.trade.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.trade.dto.AccountRebalanceActionRequest;
import com.example.advisor.trade.dto.AccountRebalanceCreateRequest;
import com.example.advisor.trade.dto.AccountRebalancePreviewResponse;
import com.example.advisor.trade.dto.AccountRebalanceQueryRequest;
import com.example.advisor.trade.dto.AccountRebalanceResponse;
import com.example.advisor.trade.dto.TradeOrderResponse;
import com.example.advisor.trade.dto.ValidationResultResponse;
import com.example.advisor.trade.service.AccountRebalanceService;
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

import java.util.Map;
import java.util.List;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/account-rebalances")
public class AccountRebalanceController {

    private final AccountRebalanceService accountRebalanceService;

    @GetMapping
    public ApiResponse<PageResult<AccountRebalanceResponse>> search(@Valid AccountRebalanceQueryRequest request) {
        return ApiResponse.ok(accountRebalanceService.search(request));
    }

    @GetMapping("/{id}")
    public ApiResponse<AccountRebalanceResponse> getDetail(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        return ApiResponse.ok(accountRebalanceService.getDetail(id));
    }

    @PostMapping
    public ApiResponse<Map<String, Long>> create(@Valid @RequestBody AccountRebalanceCreateRequest request) {
        return ApiResponse.ok(Map.of("accountRebalanceId", accountRebalanceService.create(request)));
    }

    @PostMapping("/{id}/preview")
    public ApiResponse<AccountRebalancePreviewResponse> preview(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        return ApiResponse.ok(accountRebalanceService.preview(id));
    }

    @PostMapping("/{id}/validate")
    public ApiResponse<ValidationResultResponse> validate(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        return ApiResponse.ok(accountRebalanceService.validate(id));
    }

    @PostMapping("/{id}/confirm")
    public ApiResponse<Void> confirm(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
            @RequestBody(required = false) AccountRebalanceActionRequest request) {
        accountRebalanceService.confirm(id, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/approve")
    public ApiResponse<Void> approve(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
            @RequestBody(required = false) AccountRebalanceActionRequest request) {
        accountRebalanceService.approve(id, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/reject")
    public ApiResponse<Void> reject(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
            @RequestBody AccountRebalanceActionRequest request) {
        accountRebalanceService.reject(id, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<Void> cancel(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
            @RequestBody(required = false) AccountRebalanceActionRequest request) {
        accountRebalanceService.cancel(id, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/generate-order")
    public ApiResponse<TradeOrderResponse> generateOrder(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        return ApiResponse.ok(accountRebalanceService.generateOrder(id));
    }

    @PostMapping("/{id}/generate-orders")
    public ApiResponse<List<TradeOrderResponse>> generateOrders(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        return ApiResponse.ok(accountRebalanceService.generateOrders(id));
    }
}
