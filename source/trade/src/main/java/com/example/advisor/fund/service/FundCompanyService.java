package com.example.advisor.fund.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.fund.dto.FundCompanyDetailResponse;
import com.example.advisor.fund.dto.FundCompanyQueryRequest;
import com.example.advisor.fund.dto.FundCompanyResponse;

public interface FundCompanyService {

    PageResult<FundCompanyResponse> searchCompanies(FundCompanyQueryRequest request);

    FundCompanyDetailResponse getCompanyDetail(Long companyId);
}
