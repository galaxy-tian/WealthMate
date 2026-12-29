package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class RebalanceTaskDetailResponse {

    private Long taskId;
    private int revision;
    private String rejectReason;
    private String taskNo;
    private String taskName;
    private Long productId;
    private String productCode;
    private String productName;
    private String riskLevel;
    private Long strategyId;
    private String strategyCode;
    private String strategyName;
    private Long ruleId;
    private String sourceType;
    private String taskStatus;
    private String approvalStatus;
    private String executionStatus;
    private String triggerReason;
    private BigDecimal totalAsset;
    private BigDecimal estimatedBuyAmount;
    private BigDecimal estimatedSellAmount;
    private BigDecimal estimatedFee;
    private String operatorName;
    private LocalDateTime confirmTime;
    private LocalDateTime completeTime;
    private String status;
    private List<RebalanceTaskDetailItemResponse> details = new ArrayList<>();
    private List<ComparisonItem> comparisons = new ArrayList<>();
    private List<RebalanceTaskAccountResponse> accounts = new ArrayList<>();
    private AccountScreening accountScreening;
    private List<AccountRebalanceResponse> accountRebalances = new ArrayList<>();
    private List<TradeOrderResponse> orders = new ArrayList<>();
    private LocalDateTime createdAt;

    @Data
    public static class AccountScreening {
        private java.time.LocalDate businessDay;
        private List<String> standardFunds;
        private List<RebalanceTaskAccountResponse> matched = new ArrayList<>();
        private List<RebalanceTaskAccountResponse> excluded = new ArrayList<>();
        private BigDecimal matchedAsset = BigDecimal.ZERO;
        private String blockedReason;
    }

    @Data
    public static class ComparisonItem {
        private Long fundId;
        private String fundCode;
        private String fundName;
        private BigDecimal beforeWeight;
        private BigDecimal afterWeight;
        private BigDecimal targetWeight;
        private BigDecimal beforeMarketValue;
        private BigDecimal afterMarketValue;
    }
}
