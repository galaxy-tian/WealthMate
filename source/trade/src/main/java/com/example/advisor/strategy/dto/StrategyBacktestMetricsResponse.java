package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class StrategyBacktestMetricsResponse {

    private Long backtestId;
    private Long strategyId;
    private String strategyName;
    private String backtestName;
    private LocalDate startDate;
    private LocalDate endDate;
    private BigDecimal cumulativeReturn;
    private BigDecimal annualReturn;
    private BigDecimal monthlyReturn;
    private BigDecimal return3m;
    private BigDecimal return6m;
    private BigDecimal return1y;
    private BigDecimal benchmarkReturn;
    private BigDecimal excessReturn;
    private BigDecimal maxDrawdown;
    private LocalDate maxDrawdownStart;
    private LocalDate maxDrawdownEnd;
    private BigDecimal volatility;
    private BigDecimal annualVolatility;
    private BigDecimal downsideVolatility;
    private BigDecimal var95;
    private BigDecimal sharpeRatio;
    private BigDecimal sortinoRatio;
    private BigDecimal calmarRatio;
    private BigDecimal informationRatio;
    private Integer rebalanceCount;
    private Integer tradeCount;
    private BigDecimal totalFee;
    private BigDecimal turnoverRate;
    private BigDecimal winRate;
    private BigDecimal positiveDayRatio;
    private Integer longestUpDays;
    private Integer longestDownDays;
    private Integer navCount;
    private String reportSummary;
    private String description;
}
