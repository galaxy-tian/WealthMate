package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class StrategyAssetAllocationResponse {

    private Long id;
    private Long strategyId;
    private String assetType;
    private BigDecimal targetRatio;
    private BigDecimal lowerLimit;
    private BigDecimal upperLimit;
    private Integer sortNo;
}
