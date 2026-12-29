package com.example.advisor.factor.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.factor.dto.DerivedFactorCreateRequest;
import com.example.advisor.factor.dto.DerivedFactorCalculateRequest;
import com.example.advisor.factor.dto.DerivedFactorItemResponse;
import com.example.advisor.factor.dto.DerivedFactorItemsUpdateRequest;
import com.example.advisor.factor.dto.FactorBatchResultResponse;
import com.example.advisor.factor.dto.FactorCreateRequest;
import com.example.advisor.factor.dto.FactorQueryRequest;
import com.example.advisor.factor.dto.FactorResponse;

import java.util.List;

public interface FactorService {

    PageResult<FactorResponse> searchFactors(FactorQueryRequest request);

    FactorResponse getFactorDetail(Long factorId);

    Long createFactor(FactorCreateRequest request);

    Long createDerivedFactor(DerivedFactorCreateRequest request);

    List<DerivedFactorItemResponse> listDerivedItems(Long factorId);

    void updateDerivedItems(Long factorId, DerivedFactorItemsUpdateRequest request);

    FactorBatchResultResponse calculateDerivedFactor(Long factorId, DerivedFactorCalculateRequest request);
}
