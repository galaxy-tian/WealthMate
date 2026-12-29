package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class StrategyRebalanceTaskCreateRequest {

    private String sourceType;
    private String triggerReason;
    private String operatorName;
    private BigDecimal totalAsset;
    private BigDecimal availableCash;
}
