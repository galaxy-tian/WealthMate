package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class StrategyDetailResponse {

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
    private java.time.LocalDateTime createdAt;
    private java.time.LocalDateTime updatedAt;
    private List<StrategyAssetAllocationResponse> assetAllocations;
    private List<StrategyHoldingResponse> holdings;
    private List<StrategyBacktestResponse> backtests;
    private List<StrategyPerformanceResponse> performance;
    private StrategyRiskMetricResponse riskMetric;
}
