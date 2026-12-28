package com.example.advisor.strategy.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.strategy.dto.StrategyCreateRequest;
import com.example.advisor.strategy.dto.StrategyAssetAllocationRequest;
import com.example.advisor.strategy.dto.StrategyAssetAllocationResponse;
import com.example.advisor.strategy.dto.StrategyChartsResponse;
import com.example.advisor.strategy.dto.StrategyDetailResponse;
import com.example.advisor.strategy.dto.StrategyHoldingResponse;
import com.example.advisor.strategy.dto.StrategyHoldingSaveRequest;
import com.example.advisor.strategy.dto.StrategyPerformanceResponse;
import com.example.advisor.strategy.dto.StrategyQueryRequest;
import com.example.advisor.strategy.dto.StrategyRiskMetricResponse;
import com.example.advisor.strategy.dto.StrategyRiskValidationRequest;
import com.example.advisor.strategy.dto.StrategyRiskValidationResponse;
import com.example.advisor.strategy.dto.StrategyResponse;
import com.example.advisor.strategy.dto.StrategyStatusUpdateRequest;
import com.example.advisor.strategy.dto.StrategyUpdateRequest;
import com.example.advisor.strategy.dto.StrategyWeightValidationRequest;
import com.example.advisor.strategy.dto.StrategyWeightValidationResponse;

import java.util.List;

public interface StrategyService {

    Long createStrategy(StrategyCreateRequest request);

    PageResult<StrategyResponse> searchStrategies(StrategyQueryRequest request);

    StrategyDetailResponse getStrategyDetail(Long strategyId);

    void updateStrategy(Long strategyId, StrategyUpdateRequest request);

    void updateStatus(Long strategyId, StrategyStatusUpdateRequest request);

    StrategyChartsResponse getStrategyCharts(Long strategyId);

    List<StrategyHoldingResponse> listFunds(Long strategyId);

    void saveFunds(Long strategyId, StrategyHoldingSaveRequest request);

    void deleteFund(Long strategyId, Long fundId);

    List<StrategyAssetAllocationResponse> listAssetAllocation(Long strategyId);

    void saveAssetAllocation(Long strategyId, List<StrategyAssetAllocationRequest> requests);

    StrategyWeightValidationResponse validateWeights(StrategyWeightValidationRequest request);

    StrategyRiskValidationResponse validateRisk(StrategyRiskValidationRequest request);

    List<StrategyPerformanceResponse> listPerformance(Long strategyId);

    StrategyRiskMetricResponse getRiskMetric(Long strategyId);
}
