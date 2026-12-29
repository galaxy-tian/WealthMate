package com.example.advisor.strategy.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.strategy.dto.StrategyHoldingResponse;
import com.example.advisor.strategy.dto.StrategyHoldingSaveRequest;
import com.example.advisor.strategy.service.StrategyHoldingService;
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
@RequestMapping("/api/strategy-holdings")
public class StrategyHoldingController {

    private final StrategyHoldingService strategyHoldingService;

    @PostMapping
    public ApiResponse<Void> saveHoldings(@Valid @RequestBody StrategyHoldingSaveRequest request) {
        strategyHoldingService.saveHoldings(request);
        return ApiResponse.ok(null);
    }

    @GetMapping
    public ApiResponse<List<StrategyHoldingResponse>> listHoldings(
            @RequestParam @Min(value = 1, message = "strategyId must be greater than 0") Long strategyId) {
        return ApiResponse.ok(strategyHoldingService.listHoldings(strategyId));
    }
}
