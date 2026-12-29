package com.example.advisor.strategy.controller;

import com.example.advisor.common.api.ApiResponse;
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
import com.example.advisor.strategy.service.StrategyRebalanceService;
import com.example.advisor.trade.dto.RebalanceTaskDetailResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class StrategyRebalanceController {

    private final StrategyRebalanceService strategyRebalanceService;

    @GetMapping("/strategies/{strategyId}/rebalance-rule")
    public ApiResponse<StrategyRebalanceRuleResponse> getRule(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId) {
        return ApiResponse.ok(strategyRebalanceService.getRule(strategyId));
    }

    @PostMapping("/strategies/{strategyId}/rebalance-rule")
    public ApiResponse<Map<String, Long>> createRule(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId,
            @Valid @RequestBody StrategyRebalanceRuleRequest request) {
        return ApiResponse.ok(Map.of("ruleId", strategyRebalanceService.createRule(strategyId, request)));
    }

    @PutMapping("/strategies/{strategyId}/rebalance-rule")
    public ApiResponse<Void> updateRule(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId,
            @Valid @RequestBody StrategyRebalanceRuleRequest request) {
        strategyRebalanceService.updateRule(strategyId, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/strategies/{strategyId}/rebalance-rule/status")
    public ApiResponse<Void> updateRuleStatus(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId,
            @Valid @RequestBody StrategyRebalanceRuleStatusRequest request) {
        strategyRebalanceService.updateRuleStatus(strategyId, request);
        return ApiResponse.ok(null);
    }

    @GetMapping("/strategies/{strategyId}/current-holdings")
    public ApiResponse<StrategyHoldingCurrentResponse> getCurrentHoldings(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId) {
        return ApiResponse.ok(strategyRebalanceService.getCurrentHoldings(strategyId));
    }

    @GetMapping("/strategies/{strategyId}/weight-deviation")
    public ApiResponse<StrategyWeightDeviationResponse> getWeightDeviation(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId) {
        return ApiResponse.ok(strategyRebalanceService.getWeightDeviation(strategyId));
    }

    @PostMapping("/strategies/{strategyId}/rebalance-check")
    public ApiResponse<StrategyRebalanceCheckResponse> checkRebalance(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId,
            @RequestBody(required = false) StrategyRebalanceCheckRequest request) {
        return ApiResponse.ok(strategyRebalanceService.checkRebalance(strategyId, request));
    }

    @PostMapping("/strategies/{strategyId}/rebalance-suggestion")
    public ApiResponse<StrategyRebalanceSuggestionResponse> generateSuggestion(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId,
            @RequestBody(required = false) StrategyRebalanceSuggestionRequest request) {
        return ApiResponse.ok(strategyRebalanceService.generateSuggestion(strategyId, request));
    }

    @PostMapping("/strategies/{strategyId}/rebalance-simulate")
    public ApiResponse<StrategyRebalanceSuggestionResponse> simulateRebalance(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId,
            @RequestBody(required = false) StrategyRebalanceSuggestionRequest request) {
        return ApiResponse.ok(strategyRebalanceService.simulateRebalance(strategyId, request));
    }

    @PostMapping("/strategies/{strategyId}/rebalance-tasks")
    public ApiResponse<RebalanceTaskDetailResponse> createTask(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId,
            @RequestBody(required = false) StrategyRebalanceTaskCreateRequest request) {
        return ApiResponse.ok(strategyRebalanceService.createTask(strategyId, request));
    }

    @GetMapping("/strategies/{strategyId}/rebalance-records")
    public ApiResponse<PageResult<StrategyRebalanceRecordResponse>> listRecords(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId,
            @RequestParam(defaultValue = "1") Integer pageNo,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        return ApiResponse.ok(strategyRebalanceService.listRecords(strategyId, pageNo, pageSize));
    }

    @PostMapping("/strategies/{strategyId}/rebalance-records")
    public ApiResponse<Map<String, Long>> createRecord(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId,
            @Valid @RequestBody StrategyRebalanceRecordCreateRequest request) {
        return ApiResponse.ok(Map.of("recordId", strategyRebalanceService.createRecord(strategyId, request)));
    }

    @GetMapping("/strategy-rebalance-records/{recordId}")
    public ApiResponse<StrategyRebalanceRecordResponse> getRecord(
            @PathVariable @Min(value = 1, message = "recordId must be greater than 0") Long recordId) {
        return ApiResponse.ok(strategyRebalanceService.getRecord(recordId));
    }
}
