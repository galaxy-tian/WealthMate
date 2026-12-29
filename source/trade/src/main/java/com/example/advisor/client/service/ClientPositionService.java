package com.example.advisor.client.service;

import com.example.advisor.client.dto.ClientPositionDetailResponse;
import com.example.advisor.client.dto.ClientPositionListResponse;
import com.example.advisor.common.api.PageResult;

public interface ClientPositionService {

    PageResult<ClientPositionListResponse> list(String authorization, Integer pageNo, Integer pageSize, String positionType);

    ClientPositionDetailResponse detail(String authorization, Long positionId);
}
