package com.example.advisor.strategy.service.impl;

import com.example.advisor.strategy.dto.StrategyAssetAllocationRequest;
import com.example.advisor.strategy.dto.StrategyHoldingItemRequest;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Legacy clients send targets summing to either 100 or 1. Resolve units once
 * for the entire list, including its bounds. Never infer them from one row.
 */
enum StrategyWeights {
    PERCENT, RATIO;

    static StrategyWeights holdings(List<StrategyHoldingItemRequest> items) {
        return units(items.stream().map(StrategyHoldingItemRequest::getTargetWeight));
    }

    static StrategyWeights assets(List<StrategyAssetAllocationRequest> items) {
        return units(items.stream().map(StrategyAssetAllocationRequest::getTargetRatio));
    }

    private static StrategyWeights units(Stream<BigDecimal> values) {
        var sum=values.filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.compareTo(new BigDecimal("1.0001")) > 0 ? PERCENT : RATIO;
    }

    BigDecimal percent(BigDecimal value) {
        if (value==null) return BigDecimal.ZERO;
        return this==PERCENT ? value : value.movePointRight(2);
    }

    BigDecimal ratio(BigDecimal value) {
        return value==null || this==RATIO ? value : value.movePointLeft(2);
    }
}
