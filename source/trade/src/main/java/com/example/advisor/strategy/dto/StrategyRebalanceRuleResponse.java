package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class StrategyRebalanceRuleResponse {

    private Long ruleId;
    private Long strategyId;
    private String ruleName;
    private String rebalanceMode;
    private BigDecimal threshold;
    private String cycle;
    private BigDecimal deviationThreshold;
    private BigDecimal singleFundThreshold;
    private BigDecimal assetClassThreshold;
    private BigDecimal minTradeAmount;
    private BigDecimal minTradeRatio;
    private BigDecimal maxSingleFundWeight;
    private BigDecimal maxCompanyConcentration;
    private BigDecimal maxIndustryConcentration;
    private BigDecimal cashReserveRatio;
    private Boolean enabled;
    private LocalDateTime lastCheckTime;
    private LocalDateTime nextCheckTime;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
