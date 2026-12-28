package com.example.advisor.client.service;

import com.example.advisor.client.dto.ClientFeeItemResponse;
import com.example.advisor.client.dto.ClientFeeQueryRequest;
import com.example.advisor.client.dto.ClientFeeSummaryResponse;
import com.example.advisor.common.api.PageResult;

public interface ClientFeeService {

    PageResult<ClientFeeItemResponse> list(String authorization, ClientFeeQueryRequest request);

    ClientFeeSummaryResponse summary(String authorization);

    ClientFeeItemResponse detail(String authorization, Long feeId);
}
