package com.example.advisor.strategy.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.strategy.dto.BacktestQueryRequest;
import com.example.advisor.strategy.dto.StrategyBacktestAssetAllocationResponse;
import com.example.advisor.strategy.dto.StrategyBacktestCompareRequest;
import com.example.advisor.strategy.dto.StrategyBacktestCompareResponse;
import com.example.advisor.strategy.dto.StrategyBacktestCreateRequest;
import com.example.advisor.strategy.dto.StrategyBacktestHoldingResponse;
import com.example.advisor.strategy.dto.StrategyBacktestMetricsResponse;
import com.example.advisor.strategy.dto.StrategyBacktestNavResponse;
import com.example.advisor.strategy.dto.StrategyBacktestResponse;
import com.example.advisor.strategy.dto.StrategyBacktestRunRequest;
import com.example.advisor.strategy.dto.StrategyBacktestStatusResponse;
import com.example.advisor.strategy.dto.StrategyBacktestTradeResponse;

import java.time.LocalDate;
import java.util.List;

public interface StrategyBacktestService {

    Long createBacktest(StrategyBacktestCreateRequest request);

    StrategyBacktestResponse createBacktest(Long strategyId, StrategyBacktestCreateRequest request);

    PageResult<StrategyBacktestResponse> searchBacktests(BacktestQueryRequest request);

    List<StrategyBacktestResponse> listBacktests(Long strategyId);

    StrategyBacktestResponse getBacktest(Long backtestId);

    StrategyBacktestResponse runBacktest(Long strategyId, StrategyBacktestRunRequest request);

    StrategyBacktestResponse executeBacktest(Long backtestId);

    StrategyBacktestStatusResponse getBacktestStatus(Long backtestId);

    List<StrategyBacktestNavResponse> listBacktestNav(Long backtestId, LocalDate startDate, LocalDate endDate);

    StrategyBacktestMetricsResponse getBacktestMetrics(Long backtestId);

    StrategyBacktestMetricsResponse getBacktestResult(Long backtestId);

    List<StrategyBacktestHoldingResponse> listBacktestHoldings(Long backtestId, LocalDate snapshotDate);

    List<StrategyBacktestTradeResponse> listBacktestTrades(Long backtestId);

    List<StrategyBacktestAssetAllocationResponse> listBacktestAssetAllocation(Long backtestId);

    StrategyBacktestResponse retryBacktest(Long backtestId);

    StrategyBacktestStatusResponse cancelBacktest(Long backtestId);

    StrategyBacktestResponse copyBacktest(Long backtestId);

    StrategyBacktestCompareResponse compareBacktests(StrategyBacktestCompareRequest request);
}
