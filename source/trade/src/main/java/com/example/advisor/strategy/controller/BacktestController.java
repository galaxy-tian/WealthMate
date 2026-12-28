package com.example.advisor.strategy.controller;

import com.example.advisor.common.api.ApiResponse;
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
import com.example.advisor.strategy.dto.StrategyBacktestStatusResponse;
import com.example.advisor.strategy.dto.StrategyBacktestTradeResponse;
import com.example.advisor.strategy.service.StrategyBacktestService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class BacktestController {

    private final StrategyBacktestService strategyBacktestService;

    @GetMapping("/backtests")
    public ApiResponse<PageResult<StrategyBacktestResponse>> listBacktests(BacktestQueryRequest request) {
        return ApiResponse.ok(strategyBacktestService.searchBacktests(request));
    }

    @PostMapping("/strategies/{strategyId}/backtests")
    public ApiResponse<StrategyBacktestResponse> createBacktest(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId,
            @RequestBody StrategyBacktestCreateRequest request) {
        return ApiResponse.ok(strategyBacktestService.createBacktest(strategyId, request));
    }

    @PostMapping("/backtests/{backtestId}/execute")
    public ApiResponse<StrategyBacktestResponse> executeBacktest(
            @PathVariable @Min(value = 1, message = "backtestId must be greater than 0") Long backtestId) {
        return ApiResponse.ok(strategyBacktestService.executeBacktest(backtestId));
    }

    @GetMapping("/backtests/{backtestId}/status")
    public ApiResponse<StrategyBacktestStatusResponse> getBacktestStatus(
            @PathVariable @Min(value = 1, message = "backtestId must be greater than 0") Long backtestId) {
        return ApiResponse.ok(strategyBacktestService.getBacktestStatus(backtestId));
    }

    @GetMapping("/backtests/{backtestId}")
    public ApiResponse<StrategyBacktestResponse> getBacktest(
            @PathVariable @Min(value = 1, message = "backtestId must be greater than 0") Long backtestId) {
        return ApiResponse.ok(strategyBacktestService.getBacktest(backtestId));
    }

    @GetMapping("/backtests/{backtestId}/result")
    public ApiResponse<StrategyBacktestMetricsResponse> getBacktestResult(
            @PathVariable @Min(value = 1, message = "backtestId must be greater than 0") Long backtestId) {
        return ApiResponse.ok(strategyBacktestService.getBacktestResult(backtestId));
    }

    @GetMapping("/backtests/{backtestId}/nav")
    public ApiResponse<List<StrategyBacktestNavResponse>> listBacktestNav(
            @PathVariable @Min(value = 1, message = "backtestId must be greater than 0") Long backtestId,
            @RequestParam(required = false) LocalDate startDate,
            @RequestParam(required = false) LocalDate endDate) {
        return ApiResponse.ok(strategyBacktestService.listBacktestNav(backtestId, startDate, endDate));
    }

    @GetMapping("/backtests/{backtestId}/holdings")
    public ApiResponse<List<StrategyBacktestHoldingResponse>> listBacktestHoldings(
            @PathVariable @Min(value = 1, message = "backtestId must be greater than 0") Long backtestId,
            @RequestParam(required = false) LocalDate snapshotDate) {
        return ApiResponse.ok(strategyBacktestService.listBacktestHoldings(backtestId, snapshotDate));
    }

    @GetMapping("/backtests/{backtestId}/trades")
    public ApiResponse<List<StrategyBacktestTradeResponse>> listBacktestTrades(
            @PathVariable @Min(value = 1, message = "backtestId must be greater than 0") Long backtestId) {
        return ApiResponse.ok(strategyBacktestService.listBacktestTrades(backtestId));
    }

    @GetMapping("/backtests/{backtestId}/asset-allocation")
    public ApiResponse<List<StrategyBacktestAssetAllocationResponse>> listBacktestAssetAllocation(
            @PathVariable @Min(value = 1, message = "backtestId must be greater than 0") Long backtestId) {
        return ApiResponse.ok(strategyBacktestService.listBacktestAssetAllocation(backtestId));
    }

    @PostMapping("/backtests/{backtestId}/retry")
    public ApiResponse<StrategyBacktestResponse> retryBacktest(
            @PathVariable @Min(value = 1, message = "backtestId must be greater than 0") Long backtestId) {
        return ApiResponse.ok(strategyBacktestService.retryBacktest(backtestId));
    }

    @PostMapping("/backtests/{backtestId}/cancel")
    public ApiResponse<StrategyBacktestStatusResponse> cancelBacktest(
            @PathVariable @Min(value = 1, message = "backtestId must be greater than 0") Long backtestId) {
        return ApiResponse.ok(strategyBacktestService.cancelBacktest(backtestId));
    }

    @PostMapping("/backtests/{backtestId}/copy")
    public ApiResponse<StrategyBacktestResponse> copyBacktest(
            @PathVariable @Min(value = 1, message = "backtestId must be greater than 0") Long backtestId) {
        return ApiResponse.ok(strategyBacktestService.copyBacktest(backtestId));
    }

    @PostMapping("/backtests/compare")
    public ApiResponse<StrategyBacktestCompareResponse> compareBacktests(
            @Valid @RequestBody StrategyBacktestCompareRequest request) {
        return ApiResponse.ok(strategyBacktestService.compareBacktests(request));
    }
}
