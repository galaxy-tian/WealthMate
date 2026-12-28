package com.example.advisor.strategy.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.strategy.dto.StrategyHoldingCurrentResponse;
import com.example.advisor.strategy.dto.StrategyRebalanceCheckRequest;
import com.example.advisor.strategy.dto.StrategyRebalanceCheckResponse;
import com.example.advisor.strategy.dto.StrategyRebalanceRecordCreateRequest;
import com.example.advisor.strategy.dto.StrategyRebalanceRecordResponse;
import com.example.advisor.strategy.dto.StrategyRebalanceRuleRequest;
import com.example.advisor.strategy.dto.StrategyRebalanceRuleResponse;
import com.example.advisor.strategy.dto.StrategyRebalanceRuleStatusRequest;
import com.example.advisor.strategy.dto.StrategyRebalanceSuggestionRequest;
import com.example.advisor.strategy.dto.StrategyRebalanceSuggestionResponse;
import com.example.advisor.strategy.dto.StrategyRebalanceTaskCreateRequest;
import com.example.advisor.strategy.dto.StrategyWeightDeviationResponse;
import com.example.advisor.trade.dto.RebalanceTaskDetailResponse;

public interface StrategyRebalanceService {

    StrategyRebalanceRuleResponse getRule(Long strategyId);

    Long createRule(Long strategyId, StrategyRebalanceRuleRequest request);

    void updateRule(Long strategyId, StrategyRebalanceRuleRequest request);

    void updateRuleStatus(Long strategyId, StrategyRebalanceRuleStatusRequest request);

    StrategyHoldingCurrentResponse getCurrentHoldings(Long strategyId);

    StrategyWeightDeviationResponse getWeightDeviation(Long strategyId);

    StrategyRebalanceCheckResponse checkRebalance(Long strategyId, StrategyRebalanceCheckRequest request);

    StrategyRebalanceSuggestionResponse generateSuggestion(Long strategyId, StrategyRebalanceSuggestionRequest request);

    StrategyRebalanceSuggestionResponse simulateRebalance(Long strategyId, StrategyRebalanceSuggestionRequest request);

    RebalanceTaskDetailResponse createTask(Long strategyId, StrategyRebalanceTaskCreateRequest request);

    PageResult<StrategyRebalanceRecordResponse> listRecords(Long strategyId, Integer pageNo, Integer pageSize);

    Long createRecord(Long strategyId, StrategyRebalanceRecordCreateRequest request);

    StrategyRebalanceRecordResponse getRecord(Long recordId);
}
