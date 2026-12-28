package com.example.advisor.factor.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.factor.dto.FactorBatchResultResponse;
import com.example.advisor.factor.dto.FundStyleProfileResponse;
import com.example.advisor.factor.dto.StyleProfileQueryRequest;

import java.time.LocalDate;

public interface StyleProfileService {

    FundStyleProfileResponse getFundProfile(Long fundId);

    PageResult<FundStyleProfileResponse> listProfiles(StyleProfileQueryRequest request);

    FactorBatchResultResponse calculateProfiles(LocalDate profileDate);
}
