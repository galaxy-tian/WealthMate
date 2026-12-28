package com.example.advisor.factor.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.factor.dto.FactorBatchResultResponse;
import com.example.advisor.factor.dto.FactorChartResponse;
import com.example.advisor.factor.dto.FactorDistributionResponse;
import com.example.advisor.factor.dto.FactorValueBatchSaveRequest;
import com.example.advisor.factor.dto.FactorValueQueryRequest;
import com.example.advisor.factor.dto.FactorValueResponse;
import com.example.advisor.factor.dto.FundFactorProfileResponse;

import java.time.LocalDate;
import java.util.List;

public interface FactorValueService {

    PageResult<FactorValueResponse> searchFactorValues(FactorValueQueryRequest request);

    FactorBatchResultResponse batchSave(FactorValueBatchSaveRequest request);

    FactorChartResponse getFactorChart(Long factorId, String targetType, Long targetId, LocalDate startDate, LocalDate endDate, Integer days);

    FactorDistributionResponse getFactorDistribution(Long factorId, String targetType, LocalDate valueDate, Integer bucketCount);

    List<FundFactorProfileResponse> listFundFactors(Long fundId);
}
