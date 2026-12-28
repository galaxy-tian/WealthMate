package com.example.advisor.dashboard.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class DashboardChartsResponse {

    private List<TrendItemResponse> accountAssetTrend;
    private List<MetricItemResponse> strategyStatusDistribution;
    private List<MetricItemResponse> fundTypeDistribution;
    private List<MetricItemResponse> productRiskLevelDistribution;
    private List<MetricItemResponse> customerRiskLevelDistribution;
    private List<MetricItemResponse> tradeStatusDistribution;
    private List<TrendItemResponse> recentTradeCountTrend;
    private List<TrendItemResponse> recentTradeAmountTrend;
    private List<TrendItemResponse> productPerformanceTrend;
    private List<TrendItemResponse> warningTrend;
}
