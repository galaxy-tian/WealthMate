package com.example.advisor.strategy.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.strategy.dto.StrategyFactorScoreResponse;
import com.example.advisor.strategy.dto.StrategyScoreRequest;
import com.example.advisor.strategy.service.StrategyScoreService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/strategy-scores")
public class StrategyScoreController {

    private final StrategyScoreService strategyScoreService;

    @PostMapping("/calculate")
    public ApiResponse<List<StrategyFactorScoreResponse>> calculateScores(@Valid @RequestBody StrategyScoreRequest request) {
        return ApiResponse.ok(strategyScoreService.calculateScores(request));
    }

    @GetMapping
    public ApiResponse<List<StrategyFactorScoreResponse>> listScores(
            @RequestParam @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId) {
        return ApiResponse.ok(strategyScoreService.listScores(strategyId));
    }
}
