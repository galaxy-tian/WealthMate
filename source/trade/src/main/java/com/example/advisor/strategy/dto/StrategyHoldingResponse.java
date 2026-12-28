package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class StrategyHoldingResponse {

    private Long holdingId;
    private Long strategyId;
    private Long fundId;
    private String fundCode;
    private String fundName;
    private String fundType;
    private Integer riskLevel;
    private String companyName;
    private BigDecimal targetWeight;
    private BigDecimal lowerLimit;
    private BigDecimal upperLimit;
    private String roleType;
    private String selectionReason;
    private BigDecimal factorScore;
    private java.time.LocalDate metricDate;
    private BigDecimal return1y;
    private BigDecimal maxDrawdown;
    private BigDecimal sharpeRatio;
    private String primaryStyle;
    private Integer sortNo;
}
