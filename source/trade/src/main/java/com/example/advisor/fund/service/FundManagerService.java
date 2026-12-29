package com.example.advisor.fund.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.fund.dto.FundManagerDetailResponse;
import com.example.advisor.fund.dto.FundManagerQueryRequest;
import com.example.advisor.fund.dto.FundManagerResponse;

public interface FundManagerService {

    PageResult<FundManagerResponse> searchManagers(FundManagerQueryRequest request);

    FundManagerDetailResponse getManagerDetail(Long managerId);
}
