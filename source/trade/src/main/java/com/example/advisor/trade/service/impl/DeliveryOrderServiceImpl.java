package com.example.advisor.trade.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.trade.dto.DeliveryMockRequest;
import com.example.advisor.trade.dto.DeliveryOrderQueryRequest;
import com.example.advisor.trade.dto.DeliveryOrderResponse;
import com.example.advisor.trade.dto.SettlementConfirmRequest;
import com.example.advisor.trade.mapper.DeliveryOrderMapper;
import com.example.advisor.trade.service.DeliveryOrderService;
import com.example.advisor.trade.service.TradeSettlementService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DeliveryOrderServiceImpl implements DeliveryOrderService {

    private final DeliveryOrderMapper deliveryOrderMapper;
    private final TradeSettlementService tradeSettlementService;

    @Override
    public void mockConfirm(DeliveryMockRequest request) {
        SettlementConfirmRequest confirmRequest = new SettlementConfirmRequest();
        confirmRequest.setOrderId(request.getOrderId());
        confirmRequest.setResult(request.getResult());
        confirmRequest.setItems(request.getItems());
        confirmRequest.setErrorCode(request.getErrorCode());
        confirmRequest.setErrorReason(request.getErrorReason());
        tradeSettlementService.confirmSettlement(confirmRequest);
    }

    @Override
    public PageResult<DeliveryOrderResponse> searchDeliveries(DeliveryOrderQueryRequest request) {
        Page<DeliveryOrderResponse> page = new Page<>(request.getPageNo(), request.getPageSize());
        Page<DeliveryOrderResponse> resultPage = deliveryOrderMapper.selectDeliveryPage(page, request);
        return PageResult.<DeliveryOrderResponse>builder()
                .records(resultPage.getRecords())
                .total(resultPage.getTotal())
                .pageNo(resultPage.getCurrent())
                .pageSize(resultPage.getSize())
                .build();
    }
}
