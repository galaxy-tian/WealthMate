package com.example.advisor.trade.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.dto.DeliveryOrderQueryRequest;
import com.example.advisor.trade.dto.DeliveryOrderResponse;
import com.example.advisor.trade.dto.SettlementConfirmRequest;
import com.example.advisor.trade.mapper.DeliveryOrderMapper;
import com.example.advisor.trade.service.DeliveryOrderService;
import com.example.advisor.trade.service.RebalanceTaskService;
import com.example.advisor.trade.service.TradeOrderService;
import com.example.advisor.trade.service.TradeSettlementService;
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

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Set;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import java.util.List;
import java.util.Map;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/settlements")
public class SettlementController {

    private final DeliveryOrderService deliveryOrderService;
    private final DeliveryOrderMapper deliveryOrderMapper;
    private final TradeSettlementService tradeSettlementService;
    private final TradeOrderService tradeOrderService;
    private final RebalanceTaskService rebalanceTaskService;

    @GetMapping
    public ApiResponse<PageResult<DeliveryOrderResponse>> searchSettlements(@Valid DeliveryOrderQueryRequest request) {
        return ApiResponse.ok(deliveryOrderService.searchDeliveries(request));
    }

    @GetMapping("/{settlementId}")
    public ApiResponse<DeliveryOrderResponse> getSettlement(@PathVariable @Min(1) Long settlementId) {
        DeliveryOrderResponse detail = getRequiredSettlement(settlementId);
        return ApiResponse.ok(detail);
    }

    @PostMapping("/{settlementId}/confirm")
    public ApiResponse<Void> confirmSettlement(@PathVariable @Min(1) Long settlementId,
                                               @RequestBody(required = false) SettlementConfirmRequest request) {
        DeliveryOrderResponse detail = getRequiredSettlement(settlementId);
        SettlementConfirmRequest confirmRequest = request == null ? new SettlementConfirmRequest() : request;
        if (confirmRequest.getOrderId() != null && !detail.getOrderId().equals(confirmRequest.getOrderId()))
            throw new BusinessException(400, "交易单与交割单不匹配");
        if (confirmRequest.getItems() == null && deliveryOrderMapper.selectOrderDeliveryList(detail.getOrderId()).size() != 1)
            throw new BusinessException(400, "本单含多笔基金，请在登记交割结果中复核全部明细");
        confirmRequest.setOrderId(detail.getOrderId());
        if (confirmRequest.getResult() == null) {
            confirmRequest.setResult("SUCCESS");
        }
        tradeSettlementService.confirmSettlement(confirmRequest);
        return ApiResponse.ok(null);
    }

    @PostMapping("/batch-confirm")
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public ApiResponse<Void> batchConfirm(@RequestBody Map<String, Object> request) {
        if (!(request.get("settlementIds") instanceof List<?> list) || list.isEmpty())
            throw new BusinessException(400, "请选择待交割明细");
        Map<Long, Set<Long>> groups = new java.util.TreeMap<>();
        for (Object id : list) {
            Long settlementId;
            try { settlementId = Long.valueOf(String.valueOf(id)); }
            catch (NumberFormatException ex) { throw new BusinessException(400, "交割单编号无效"); }
            DeliveryOrderResponse detail = getRequiredSettlement(settlementId);
            if (!groups.computeIfAbsent(detail.getOrderId(), key -> new LinkedHashSet<>()).add(settlementId))
                throw new BusinessException(400, "请勿重复选择交割单");
        }
        for (var group : groups.entrySet()) {
            if (deliveryOrderMapper.selectOrderDeliveryList(group.getKey()).size() != group.getValue().size())
                throw new BusinessException(400, "批量确认必须选齐每张交易单的全部明细");
            SettlementConfirmRequest report = new SettlementConfirmRequest();
            report.setOrderId(group.getKey());
            report.setResult(String.valueOf(request.getOrDefault("result", "SUCCESS")));
            if (request.get("errorReason") instanceof String reason) report.setErrorReason(reason);
            tradeSettlementService.confirmSettlement(report);
        }
        return ApiResponse.ok(null);
    }

    @GetMapping("/{settlementId}/trace")
    public ApiResponse<Map<String, Object>> traceSettlement(@PathVariable @Min(1) Long settlementId) {
        DeliveryOrderResponse settlement = getRequiredSettlement(settlementId);
        Map<String, Object> trace = new LinkedHashMap<>();
        trace.put("settlement", settlement);
        var order = tradeOrderService.getOrderDetail(settlement.getOrderId());
        trace.put("order", order);
        if (order.getTaskId() != null) {
            trace.put("rebalanceTask", rebalanceTaskService.getTaskDetail(order.getTaskId()));
        }
        return ApiResponse.ok(trace);
    }

    private DeliveryOrderResponse getRequiredSettlement(Long settlementId) {
        DeliveryOrderResponse detail = deliveryOrderMapper.selectDeliveryDetail(settlementId);
        if (detail == null) {
            throw new BusinessException(404, "交割单不存在");
        }
        return detail;
    }
}
