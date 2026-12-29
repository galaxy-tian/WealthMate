package com.example.advisor.portfolio.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class AvailableStrategyResponse {

    private Long strategyId;
    private String strategyCode;
    private String strategyName;
    private String strategyType;
    private String riskLevel;
    private String investmentHorizon;
    private BigDecimal targetReturn;
    private Integer version;
    private Integer fundCount;
    private Integer assetAllocationCount;
}
