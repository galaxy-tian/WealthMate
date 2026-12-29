package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class StrategyRebalanceSuggestionRequest {

    private BigDecimal totalAsset;
    private BigDecimal availableCash;
    private BigDecimal deviationThreshold;
    private BigDecimal minTradeAmount;
    private BigDecimal minTradeRatio;
}
