package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
public class StrategyMonitorDetailResponse {

    private Long strategyId;
    private String strategyCode;
    private String strategyName;
    private String status;
    public record Backtest(Long id, BigDecimal annualReturn, BigDecimal maxDrawdown, BigDecimal annualVolatility, BigDecimal sharpeRatio) {}
    private Backtest backtest;
    private ReturnMetrics returnMetrics = new ReturnMetrics();
    private RiskMetrics riskMetrics = new RiskMetrics();
    private StrategyWeightDeviationResponse weightDeviation;
    private ConcentrationMetrics concentration = new ConcentrationMetrics();
    private List<StrategyMonitorRuleResponse> monitorRules = new ArrayList<>();
    private List<StrategyWarningResponse> currentWarnings = new ArrayList<>();
    private List<StrategyMonitorSummaryResponse.TrendItem> metricTrend = new ArrayList<>();

    @Data
    public static class ReturnMetrics {
        private BigDecimal cumulativeReturn;
        private BigDecimal dailyReturn;
        private String asOf;
        private BigDecimal return1m;
        private BigDecimal annualReturn;
        private BigDecimal sharpeRatio;
    }

    @Data
    public static class RiskMetrics {
        private BigDecimal maxDrawdown;
        private BigDecimal annualVolatility;
        private BigDecimal cashRatio;
        private String riskLevel;
    }

    @Data
    public static class ConcentrationMetrics {
        private BigDecimal maxSingleFundWeight;
        private BigDecimal companyConcentration;
        private BigDecimal industryConcentration;
    }
}
