package com.example.advisor.strategy.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.strategy.dto.StrategyBacktestResponse;
import com.example.advisor.strategy.dto.StrategyBacktestRunRequest;
import com.example.advisor.strategy.dto.StrategyAssetAllocationRequest;
import com.example.advisor.strategy.dto.StrategyAssetAllocationResponse;
import com.example.advisor.strategy.dto.StrategyChartsResponse;
import com.example.advisor.strategy.dto.StrategyCreateRequest;
import com.example.advisor.strategy.dto.StrategyDetailResponse;
import com.example.advisor.strategy.dto.StrategyHoldingResponse;
import com.example.advisor.strategy.dto.StrategyHoldingSaveRequest;
import com.example.advisor.strategy.dto.StrategyMonitorCheckResponse;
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
import com.example.advisor.strategy.service.StrategyBacktestService;
import com.example.advisor.strategy.service.StrategyService;
import com.example.advisor.strategy.service.StrategyWarningService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RequestMapping("/api/strategies")
public class StrategyController {

    private final StrategyService strategyService;
    private final StrategyBacktestService strategyBacktestService;
    private final StrategyWarningService strategyWarningService;

    @GetMapping
    public ApiResponse<PageResult<StrategyResponse>> searchStrategies(@Valid StrategyQueryRequest request) {
        return ApiResponse.ok(strategyService.searchStrategies(request));
    }

    @GetMapping("/{strategyId}")
    public ApiResponse<StrategyDetailResponse> getStrategyDetail(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId) {
        return ApiResponse.ok(strategyService.getStrategyDetail(strategyId));
    }

    @PostMapping
    public ApiResponse<Map<String, Long>> createStrategy(@Valid @RequestBody StrategyCreateRequest request) {
        return ApiResponse.ok(Map.of("strategyId", strategyService.createStrategy(request)));
    }

    @PutMapping("/{strategyId}")
    public ApiResponse<Void> updateStrategy(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId,
            @Valid @RequestBody StrategyUpdateRequest request) {
        strategyService.updateStrategy(strategyId, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{strategyId}/status")
    public ApiResponse<Void> updateStatus(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId,
            @Valid @RequestBody StrategyStatusUpdateRequest request) {
        strategyService.updateStatus(strategyId, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{strategyId}/backtests/run")
    public ApiResponse<StrategyBacktestResponse> runBacktest(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId,
            @Valid @RequestBody StrategyBacktestRunRequest request) {
        return ApiResponse.ok(strategyBacktestService.runBacktest(strategyId, request));
    }

    @PostMapping("/{strategyId}/monitor/check")
    public ApiResponse<StrategyMonitorCheckResponse> checkMonitor(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId) {
        return ApiResponse.ok(strategyWarningService.checkStrategy(strategyId));
    }

    @GetMapping("/{strategyId}/charts")
    public ApiResponse<StrategyChartsResponse> getStrategyCharts(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId) {
        return ApiResponse.ok(strategyService.getStrategyCharts(strategyId));
    }

    @GetMapping("/{strategyId}/funds")
    public ApiResponse<List<StrategyHoldingResponse>> listFunds(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId) {
        return ApiResponse.ok(strategyService.listFunds(strategyId));
    }

    @PostMapping("/{strategyId}/funds")
    public ApiResponse<Void> saveFunds(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId,
            @Valid @RequestBody StrategyHoldingSaveRequest request) {
        strategyService.saveFunds(strategyId, request);
        return ApiResponse.ok(null);
    }

    @PutMapping("/{strategyId}/funds")
    public ApiResponse<Void> updateFunds(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId,
            @Valid @RequestBody StrategyHoldingSaveRequest request) {
        strategyService.saveFunds(strategyId, request);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{strategyId}/funds/{fundId}")
    public ApiResponse<Void> deleteFund(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId,
            @PathVariable @Min(value = 1, message = "fundId must be greater than 0") Long fundId) {
        strategyService.deleteFund(strategyId, fundId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/{strategyId}/asset-allocation")
    public ApiResponse<List<StrategyAssetAllocationResponse>> listAssetAllocation(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId) {
        return ApiResponse.ok(strategyService.listAssetAllocation(strategyId));
    }

    @PutMapping("/{strategyId}/asset-allocation")
    public ApiResponse<Void> saveAssetAllocation(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId,
            @Valid @RequestBody List<StrategyAssetAllocationRequest> requests) {
        strategyService.saveAssetAllocation(strategyId, requests);
        return ApiResponse.ok(null);
    }

    @PostMapping("/validate-weights")
    public ApiResponse<StrategyWeightValidationResponse> validateWeights(
            @Valid @RequestBody StrategyWeightValidationRequest request) {
        return ApiResponse.ok(strategyService.validateWeights(request));
    }

    @PostMapping("/validate-risk")
    public ApiResponse<StrategyRiskValidationResponse> validateRisk(
            @Valid @RequestBody StrategyRiskValidationRequest request) {
        return ApiResponse.ok(strategyService.validateRisk(request));
    }

    @GetMapping("/{strategyId}/performance")
    public ApiResponse<List<StrategyPerformanceResponse>> getPerformance(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId) {
        return ApiResponse.ok(strategyService.listPerformance(strategyId));
    }

    @GetMapping("/{strategyId}/risk")
    public ApiResponse<StrategyRiskMetricResponse> getRisk(
            @PathVariable @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId) {
        return ApiResponse.ok(strategyService.getRiskMetric(strategyId));
    }
}
