package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class StrategyBacktestResponse {

    private Long backtestId;
    private String backtestNo;
    private String backtestName;
    private Long strategyId;
    private String strategyCode;
    private String strategyName;
    private Integer strategyVersion;
    private LocalDate startDate;
    private LocalDate endDate;
    private BigDecimal initialAmount;
    private String benchmarkType;
    private String benchmarkName;
    private String rebalanceCycle;
    private Boolean enableRebalance;
    private BigDecimal buyFeeRate;
    private BigDecimal sellFeeRate;
    private BigDecimal managementFeeRate;
    private BigDecimal slippageRate;
    private BigDecimal riskFreeRate;
    private String missingNavMethod;
    private Integer minFundCount;
    private String initialBuildDay;
    private BigDecimal annualReturn;
    private BigDecimal maxDrawdown;
    private BigDecimal volatility;
    private BigDecimal sharpeRatio;
    private BigDecimal cumulativeReturn;
    private BigDecimal benchmarkReturn;
    private BigDecimal excessReturn;
    private BigDecimal totalFee;
    private BigDecimal turnoverRate;
    private Integer navCount;
    private Integer rebalanceCount;
    private Integer tradeCount;
    private String status;
    private Integer progress;
    private String currentStep;
    private String errorMessage;
    private Long creatorId;
    private String creatorName;
    private String description;
    private LocalDateTime createdAt;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private LocalDateTime updatedAt;
}
