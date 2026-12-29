package com.example.advisor.strategy.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.strategy.dto.StrategyBacktestCreateRequest;
import com.example.advisor.strategy.dto.StrategyBacktestMetricsResponse;
import com.example.advisor.strategy.dto.StrategyBacktestNavResponse;
import com.example.advisor.strategy.dto.StrategyBacktestResponse;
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
import java.util.Map;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/strategy-backtests")
public class StrategyBacktestController {

    private final StrategyBacktestService strategyBacktestService;

    @PostMapping
    public ApiResponse<Map<String, Long>> createBacktest(@Valid @RequestBody StrategyBacktestCreateRequest request) {
        return ApiResponse.ok(Map.of("backtestId", strategyBacktestService.createBacktest(request)));
    }

    @GetMapping
    public ApiResponse<List<StrategyBacktestResponse>> listBacktests(
            @RequestParam @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId) {
        return ApiResponse.ok(strategyBacktestService.listBacktests(strategyId));
    }

    @GetMapping("/{backtestId}")
    public ApiResponse<StrategyBacktestResponse> getBacktest(
            @PathVariable @Min(value = 1, message = "backtestId must be greater than 0") Long backtestId) {
        return ApiResponse.ok(strategyBacktestService.getBacktest(backtestId));
    }

    @GetMapping("/{backtestId}/nav")
    public ApiResponse<List<StrategyBacktestNavResponse>> listBacktestNav(
            @PathVariable @Min(value = 1, message = "backtestId must be greater than 0") Long backtestId,
            @RequestParam(required = false) LocalDate startDate,
            @RequestParam(required = false) LocalDate endDate) {
        return ApiResponse.ok(strategyBacktestService.listBacktestNav(backtestId, startDate, endDate));
    }

    @GetMapping("/{backtestId}/metrics")
    public ApiResponse<StrategyBacktestMetricsResponse> getBacktestMetrics(
            @PathVariable @Min(value = 1, message = "backtestId must be greater than 0") Long backtestId) {
        return ApiResponse.ok(strategyBacktestService.getBacktestMetrics(backtestId));
    }
}
