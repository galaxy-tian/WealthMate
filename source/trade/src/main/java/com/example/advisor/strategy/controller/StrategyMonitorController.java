package com.example.advisor.strategy.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.strategy.dto.StrategyMonitorCheckResponse;
import com.example.advisor.strategy.dto.StrategyMonitorDetailResponse;
import com.example.advisor.strategy.dto.StrategyMonitorRuleRequest;
import com.example.advisor.strategy.dto.StrategyMonitorRuleResponse;
import com.example.advisor.strategy.dto.StrategyMonitorSummaryResponse;
import com.example.advisor.strategy.service.StrategyWarningService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class StrategyMonitorController {

    private final StrategyWarningService strategyWarningService;

    @GetMapping("/strategy-monitor/summary")
    public ApiResponse<StrategyMonitorSummaryResponse> getSummary() {
        return ApiResponse.ok(strategyWarningService.getMonitorSummary());
    }

    @GetMapping("/strategies/{strategyId}/monitor")
    public ApiResponse<StrategyMonitorDetailResponse> getStrategyMonitor(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId) {
        return ApiResponse.ok(strategyWarningService.getStrategyMonitor(strategyId));
    }

    @GetMapping("/strategies/{strategyId}/monitor-rules")
    public ApiResponse<List<StrategyMonitorRuleResponse>> listMonitorRules(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId) {
        return ApiResponse.ok(strategyWarningService.listMonitorRules(strategyId));
    }

    @PostMapping("/strategies/{strategyId}/monitor-rules")
    public ApiResponse<Map<String, Long>> createMonitorRule(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId,
            @Valid @RequestBody StrategyMonitorRuleRequest request) {
        return ApiResponse.ok(Map.of("ruleId", strategyWarningService.createMonitorRule(strategyId, request)));
    }

    @PutMapping("/monitor-rules/{ruleId}")
    public ApiResponse<Void> updateMonitorRule(
            @PathVariable @Min(value = 1, message = "ruleId must be greater than 0") Long ruleId,
            @Valid @RequestBody StrategyMonitorRuleRequest request) {
        strategyWarningService.updateMonitorRule(ruleId, request);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/monitor-rules/{ruleId}")
    public ApiResponse<Void> deleteMonitorRule(
            @PathVariable @Min(value = 1, message = "ruleId must be greater than 0") Long ruleId) {
        strategyWarningService.deleteMonitorRule(ruleId);
        return ApiResponse.ok(null);
    }

    @PostMapping("/strategies/{strategyId}/monitor-check")
    public ApiResponse<StrategyMonitorCheckResponse> checkStrategy(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId) {
        return ApiResponse.ok(strategyWarningService.checkStrategy(strategyId));
    }

    @PostMapping("/strategy-monitor/check-all")
    public ApiResponse<StrategyMonitorCheckResponse> checkAll() {
        return ApiResponse.ok(strategyWarningService.checkAllStrategies());
    }
}
