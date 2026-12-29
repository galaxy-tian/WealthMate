package com.example.advisor.fund.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.fund.dto.ResearchBasketCreateRequest;
import com.example.advisor.fund.dto.ResearchBasketCreateResponse;
import com.example.advisor.fund.dto.ResearchBasketDetailResponse;
import com.example.advisor.fund.dto.ResearchBasketFundUpdateRequest;
import com.example.advisor.fund.dto.ResearchBasketListResponse;

public interface ResearchBasketService {

    ResearchBasketCreateResponse createBasket(ResearchBasketCreateRequest request);

    PageResult<ResearchBasketListResponse> searchBaskets(String keyword, long pageNo, long pageSize);

    ResearchBasketDetailResponse getBasketDetail(Long basketId);

    ResearchBasketDetailResponse addFunds(Long basketId, ResearchBasketFundUpdateRequest request);

    ResearchBasketDetailResponse removeFund(Long basketId, Long fundId);
}
