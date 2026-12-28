package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class StrategyResponse {

    private Long strategyId;
    private String strategyCode;
    private String strategyName;
    private String strategyType;
    private String riskLevel;
    private String investmentObjective;
    private String investmentHorizon;
    private BigDecimal targetReturn;
    private BigDecimal maxDrawdownLimit;
    private String applicableCustomer;
    private String description;
    private String status;
    private Integer version;
    private String creatorName;
    private Integer fundCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
