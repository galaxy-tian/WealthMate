package com.example.advisor.dashboard.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class DashboardSummaryResponse {

    private Long runningStrategyCount;
    private Long pendingRebalanceTaskCount;
    private Long pendingErrorCount;
    private java.math.BigDecimal totalAccountAsset;
    private java.time.LocalDate lastOrderDate;
    private Long latestOrderCount;
    private Long fundCount;
    private Long portfolioProductCount;
    private Long strategyCount;
    private Long customerCount;
    private Long wealthAccountCount;
    private Long tradeOrderCount;
    private Long todayTradeOrderCount;
    private Long pendingApprovalProductCount;
    private Long riskWarningCount;
    private Long failedDeliveryCount;
}
