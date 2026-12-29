package com.example.advisor.client.controller;

import com.example.advisor.client.dto.ClientOrderDetailResponse;
import com.example.advisor.client.dto.ClientOrderListResponse;
import com.example.advisor.client.dto.ClientOrderQueryRequest;
import com.example.advisor.client.dto.ClientOrderSummaryResponse;
import com.example.advisor.client.service.ClientOrderService;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequiredArgsConstructor
public class ClientOrderController {

    private final ClientOrderService clientOrderService;

    private final com.example.advisor.trade.service.TradeOrderService orders;
    private final com.example.advisor.trade.mapper.TradeOrderMapper mapper;
    private final com.example.advisor.auth.service.impl.ClientIdentityResolver identity;
    private final org.springframework.jdbc.core.JdbcTemplate db;

    @org.springframework.web.bind.annotation.PostMapping("/api/client/orders/{id}/cancel")
    @org.springframework.transaction.annotation.Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED,rollbackFor=Exception.class)
    public ApiResponse<?> cancel(@RequestHeader("Authorization") String header,@PathVariable Long id) {
        var client=identity.requireClient(header);
        mapper.lockClient(client.getCustomerId());
        var order=mapper.selectByIdForUpdate(id);
        if(order==null || !Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM wealth_account WHERE id=? AND customer_id=?)",Boolean.class,order.getWealthAccountId(),client.getCustomerId())))
            throw new com.example.advisor.common.exception.BusinessException(404,"委托不存在");
        if(!java.util.Set.of("CLIENT_PURCHASE","CLIENT_REDEMPTION").contains(order.getSourceType()))
            throw new com.example.advisor.common.exception.BusinessException(409,"仅可撤销本人提交的申赎委托");
        if("CANCELLED".equals(order.getStatus())) return ApiResponse.ok(null);
        if(!java.util.Set.of("CREATED","SUBMITTED").contains(order.getStatus()))
            throw new com.example.advisor.common.exception.BusinessException(409,"该委托已进入处理或确认阶段，不能撤单");
        orders.cancelOrder(id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/api/client/orders")
    public ApiResponse<PageResult<ClientOrderListResponse>> list(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid ClientOrderQueryRequest request) {
        return ApiResponse.ok(clientOrderService.list(authorization, request));
    }

    @GetMapping("/api/client/orders/summary")
    public ApiResponse<ClientOrderSummaryResponse> summary(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return ApiResponse.ok(clientOrderService.summary(authorization));
    }

    @GetMapping("/api/client/orders/{id}")
    public ApiResponse<ClientOrderDetailResponse> detail(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        return ApiResponse.ok(clientOrderService.detail(authorization, id));
    }
}
