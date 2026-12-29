package com.example.advisor.trade.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.trade.dto.DeliveryMockRequest;
import com.example.advisor.trade.dto.DeliveryOrderQueryRequest;
import com.example.advisor.trade.dto.DeliveryOrderResponse;

public interface DeliveryOrderService {

    void mockConfirm(DeliveryMockRequest request);

    PageResult<DeliveryOrderResponse> searchDeliveries(DeliveryOrderQueryRequest request);
}
