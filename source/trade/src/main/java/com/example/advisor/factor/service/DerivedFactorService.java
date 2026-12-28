package com.example.advisor.factor.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.factor.dto.DerivedFactorCalculateRequest;
import com.example.advisor.factor.dto.DerivedFactorCreateRequest;
import com.example.advisor.factor.dto.DerivedFactorCalculationResponse;
import com.example.advisor.factor.dto.DerivedFactorPreviewResponse;
import com.example.advisor.factor.dto.DerivedFactorQueryRequest;
import com.example.advisor.factor.dto.DerivedFactorResponse;
import com.example.advisor.factor.dto.DerivedFactorResultQueryRequest;
import com.example.advisor.factor.dto.DerivedFactorResultResponse;
import com.example.advisor.factor.dto.FactorBatchResultResponse;

import java.util.List;

public interface DerivedFactorService {

    PageResult<DerivedFactorResponse> search(DerivedFactorQueryRequest request);

    DerivedFactorResponse getDetail(Long id);

    Long create(DerivedFactorCreateRequest request);

    void update(Long id, DerivedFactorCreateRequest request);

    DerivedFactorPreviewResponse preview(DerivedFactorCreateRequest request);

    void validate(DerivedFactorCreateRequest request, Long excludeId);

    FactorBatchResultResponse calculate(Long id, DerivedFactorCalculateRequest request);

    PageResult<DerivedFactorResultResponse> listResults(Long id, DerivedFactorResultQueryRequest request);

    DerivedFactorResultResponse getFundResult(Long id, Long fundId, DerivedFactorResultQueryRequest request);

    List<DerivedFactorCalculationResponse> listCalculations(Long id);
}
