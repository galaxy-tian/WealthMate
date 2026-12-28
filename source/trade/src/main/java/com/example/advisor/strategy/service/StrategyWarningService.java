package com.example.advisor.strategy.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.strategy.dto.StrategyMonitorDetailResponse;
import com.example.advisor.strategy.dto.StrategyMonitorCheckResponse;
import com.example.advisor.strategy.dto.StrategyMonitorRuleRequest;
import com.example.advisor.strategy.dto.StrategyMonitorRuleResponse;
import com.example.advisor.strategy.dto.StrategyMonitorSummaryResponse;
import com.example.advisor.strategy.dto.StrategyWarningActionRequest;
import com.example.advisor.strategy.dto.StrategyWarningCreateRequest;
import com.example.advisor.strategy.dto.StrategyWarningDistributionResponse;
import com.example.advisor.strategy.dto.StrategyWarningHandleRequest;
import com.example.advisor.strategy.dto.StrategyWarningQueryRequest;
import com.example.advisor.strategy.dto.StrategyWarningResponse;
import com.example.advisor.strategy.dto.StrategyWarningTrendResponse;

import java.util.List;

public interface StrategyWarningService {

    PageResult<StrategyWarningResponse> searchWarnings(StrategyWarningQueryRequest request);

    StrategyWarningResponse getWarning(Long id);

    Long createWarning(StrategyWarningCreateRequest request);

    void handleWarning(Long id, StrategyWarningHandleRequest request);

    StrategyMonitorCheckResponse checkStrategy(Long strategyId);

    StrategyMonitorSummaryResponse getMonitorSummary();

    StrategyMonitorDetailResponse getStrategyMonitor(Long strategyId);

    List<StrategyMonitorRuleResponse> listMonitorRules(Long strategyId);

    Long createMonitorRule(Long strategyId, StrategyMonitorRuleRequest request);

    void updateMonitorRule(Long ruleId, StrategyMonitorRuleRequest request);

    void deleteMonitorRule(Long ruleId);

    StrategyMonitorCheckResponse checkAllStrategies();

    void actionWarning(Long id, String action, StrategyWarningActionRequest request);

    List<StrategyWarningTrendResponse> getWarningTrend();

    List<StrategyWarningDistributionResponse> getWarningDistribution();
}
