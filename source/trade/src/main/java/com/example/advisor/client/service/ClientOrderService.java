package com.example.advisor.client.service;

import com.example.advisor.client.dto.ClientOrderDetailResponse;
import com.example.advisor.client.dto.ClientOrderListResponse;
import com.example.advisor.client.dto.ClientOrderQueryRequest;
import com.example.advisor.client.dto.ClientOrderSummaryResponse;
import com.example.advisor.common.api.PageResult;

public interface ClientOrderService {

    PageResult<ClientOrderListResponse> list(String authorization, ClientOrderQueryRequest request);

    ClientOrderSummaryResponse summary(String authorization);

    ClientOrderDetailResponse detail(String authorization, Long orderId);
}
