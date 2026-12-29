package com.example.advisor.factor.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.factor.dto.FactorBatchResultResponse;
import com.example.advisor.factor.dto.StyleFactorQueryRequest;
import com.example.advisor.factor.dto.StyleFactorResponse;
import com.example.advisor.factor.dto.StyleFactorSaveRequest;

public interface StyleFactorService {

    PageResult<StyleFactorResponse> searchStyleFactors(StyleFactorQueryRequest request);

    StyleFactorResponse getStyleFactor(Long id);

    Long createStyleFactor(StyleFactorSaveRequest request);

    void updateStyleFactor(Long id, StyleFactorSaveRequest request);

    void updateStatus(Long id, String status);

    FactorBatchResultResponse calculateStyleFactor(Long id);
}
