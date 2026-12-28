package com.example.advisor.strategy.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class StrategyBacktestCompareResponse {

    private List<StrategyBacktestResponse> backtests = new ArrayList<>();
    private List<StrategyBacktestMetricsResponse> metrics = new ArrayList<>();
    private List<CompareNavSeries> navSeries = new ArrayList<>();

    @Data
    public static class CompareNavSeries {
        private Long backtestId;
        private String backtestName;
        private List<StrategyBacktestNavResponse> points = new ArrayList<>();
    }
}
