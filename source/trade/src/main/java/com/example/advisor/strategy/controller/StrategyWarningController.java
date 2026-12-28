package com.example.advisor.strategy.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.strategy.dto.StrategyWarningActionRequest;
import com.example.advisor.strategy.dto.StrategyWarningCreateRequest;
import com.example.advisor.strategy.dto.StrategyWarningDistributionResponse;
import com.example.advisor.strategy.dto.StrategyWarningHandleRequest;
import com.example.advisor.strategy.dto.StrategyWarningQueryRequest;
import com.example.advisor.strategy.dto.StrategyWarningResponse;
import com.example.advisor.strategy.dto.StrategyWarningTrendResponse;
import com.example.advisor.strategy.service.StrategyWarningService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.List;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/strategy-warnings")
public class StrategyWarningController {

    private final StrategyWarningService strategyWarningService;

    @GetMapping
    public ApiResponse<PageResult<StrategyWarningResponse>> searchWarnings(@Valid StrategyWarningQueryRequest request) {
        return ApiResponse.ok(strategyWarningService.searchWarnings(request));
    }

    @GetMapping("/{id}")
    public ApiResponse<StrategyWarningResponse> getWarning(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id) {
        return ApiResponse.ok(strategyWarningService.getWarning(id));
    }

    @PostMapping
    public ApiResponse<Map<String, Long>> createWarning(@Valid @RequestBody StrategyWarningCreateRequest request) {
        return ApiResponse.ok(Map.of("warningId", strategyWarningService.createWarning(request)));
    }

    @PostMapping("/{id}/handle")
    public ApiResponse<Void> handleWarning(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
            @Valid @RequestBody StrategyWarningHandleRequest request) {
        strategyWarningService.handleWarning(id, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/acknowledge")
    public ApiResponse<Void> acknowledgeWarning(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
            @RequestBody(required = false) StrategyWarningActionRequest request) {
        strategyWarningService.actionWarning(id, "acknowledge", request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/process")
    public ApiResponse<Void> processWarning(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
            @RequestBody(required = false) StrategyWarningActionRequest request) {
        strategyWarningService.actionWarning(id, "process", request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/resolve")
    public ApiResponse<Void> resolveWarning(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
            @RequestBody StrategyWarningActionRequest request) {
        strategyWarningService.actionWarning(id, "resolve", request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/ignore")
    public ApiResponse<Void> ignoreWarning(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
            @RequestBody StrategyWarningActionRequest request) {
        strategyWarningService.actionWarning(id, "ignore", request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/close")
    public ApiResponse<Void> closeWarning(
            @PathVariable @Min(value = 1, message = "id must be greater than 0") Long id,
            @RequestBody StrategyWarningActionRequest request) {
        strategyWarningService.actionWarning(id, "close", request);
        return ApiResponse.ok(null);
    }

    @GetMapping("/trend")
    public ApiResponse<List<StrategyWarningTrendResponse>> getTrend() {
        return ApiResponse.ok(strategyWarningService.getWarningTrend());
    }

    @GetMapping("/distribution")
    public ApiResponse<List<StrategyWarningDistributionResponse>> getDistribution() {
        return ApiResponse.ok(strategyWarningService.getWarningDistribution());
    }
}
