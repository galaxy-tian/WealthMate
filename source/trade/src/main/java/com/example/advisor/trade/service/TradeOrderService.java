package com.example.advisor.trade.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.trade.dto.TradeOrderDetailResponse;
import com.example.advisor.trade.dto.TradeOrderQueryRequest;
import com.example.advisor.trade.dto.TradeOrderRejectRequest;
import com.example.advisor.trade.dto.TradeOrderResponse;

import java.util.List;

public interface TradeOrderService {

    PageResult<TradeOrderResponse> searchOrders(TradeOrderQueryRequest request);

    TradeOrderDetailResponse getOrderDetail(Long orderId);

    void submitOrder(Long orderId);

    Long submitSellStage(Long orderId);

    // Internal only: the client flow already accepted and recorded this instruction.
    void initializeClientDeliveries(Long orderId);

    void rejectOrder(TradeOrderRejectRequest request);

    void rejectOrder(Long orderId, TradeOrderRejectRequest request);

    void cancelOrder(Long orderId);

    List<com.example.advisor.trade.dto.DeliveryOrderResponse> listSettlements(Long orderId);
}
