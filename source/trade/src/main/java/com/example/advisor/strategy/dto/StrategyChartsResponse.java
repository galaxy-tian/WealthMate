package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class StrategyChartsResponse {

    private StrategyResponse strategyInfo;
    private List<NameValueItem> assetAllocationPie = new ArrayList<>();
    private List<NameValueItem> holdingWeightPie = new ArrayList<>();
    private List<NameValueItem> holdingContributionBar = new ArrayList<>();
    private StrategyBacktestMetricsResponse latestBacktestMetrics;
    private List<NavPoint> backtestNavLine = new ArrayList<>();
    private List<NavPoint> cumulativeReturnLine = new ArrayList<>();
    private List<NavPoint> benchmarkNavLine = new ArrayList<>();
    private List<NavPoint> drawdownLine = new ArrayList<>();
    private List<TimelineItem> rebalanceTimeline = new ArrayList<>();
    private List<NameValueItem> warningTrend = new ArrayList<>();
    private List<NameValueItem> warningLevelDistribution = new ArrayList<>();

    @Data
    public static class NameValueItem {
        private String name;
        private BigDecimal value;
    }

    @Data
    public static class NavPoint {
        private LocalDate date;
        private BigDecimal value;
    }

    @Data
    public static class TimelineItem {
        private Long id;
        private String name;
        private String status;
        private LocalDateTime time;
    }
}
