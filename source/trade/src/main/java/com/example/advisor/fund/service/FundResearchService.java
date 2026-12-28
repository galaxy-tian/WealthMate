package com.example.advisor.fund.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.fund.dto.FundListResponse;
import com.example.advisor.fund.dto.FundProfileResponse;
import com.example.advisor.fund.dto.FundQueryRequest;

public interface FundResearchService {

    PageResult<FundListResponse> searchFunds(FundQueryRequest request);

    FundProfileResponse getFundProfile(Long fundId);
}
