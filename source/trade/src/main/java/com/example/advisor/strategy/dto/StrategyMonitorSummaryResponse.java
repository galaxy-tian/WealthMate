package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Data
public class StrategyMonitorSummaryResponse {

    private long monitoredStrategyCount;
    private long normalStrategyCount;
    private long warningStrategyCount;
    private long criticalWarningCount;
    private long todayNewWarningCount;
    private long pendingWarningCount;
    private List<DistributionItem> levelDistribution = new ArrayList<>();
    private List<DistributionItem> typeDistribution = new ArrayList<>();
    private List<DistributionItem> riskStatusDistribution = new ArrayList<>();
    private List<TrendItem> warningTrend = new ArrayList<>();
    private List<TrendItem> drawdownTrend = new ArrayList<>();
    private List<TrendItem> deviationTrend = new ArrayList<>();
    private List<StrategyItem> strategies = new ArrayList<>();

    @Data
    public static class DistributionItem {
        private String name;
        private String code;
        private long value;
    }

    @Data
    public static class TrendItem {
        private LocalDate date;
        private String name;
        private BigDecimal value;
    }

    @Data
    public static class StrategyItem {
        private Long strategyId;
        private String strategyCode;
        private String strategyName;
        private BigDecimal annualReturn;
        private BigDecimal maxDrawdown;
        private BigDecimal volatility;
        private BigDecimal maxDeviation;
        private long openWarningCount;
        private String riskStatus;
    }
}
