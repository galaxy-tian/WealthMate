package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
public class StrategyRebalanceSuggestionResponse {

    private Long strategyId;
    private String sourceType;
    private String sourceLabel;
    private BigDecimal totalAsset;
    private BigDecimal availableCash;
    private BigDecimal estimatedBuyAmount;
    private BigDecimal estimatedSellAmount;
    private BigDecimal estimatedFee;
    private Boolean cashShortage;
    private List<String> messages = new ArrayList<>();
    private List<TradeSuggestion> trades = new ArrayList<>();
    private List<StrategyHoldingCurrentResponse.HoldingItem> beforeHoldings = new ArrayList<>();
    private List<StrategyHoldingCurrentResponse.HoldingItem> afterHoldings = new ArrayList<>();
    private List<ComparisonItem> comparisons = new ArrayList<>();
    private List<String> validations = new ArrayList<>();
    private RiskChange riskBefore = new RiskChange();
    private RiskChange riskAfter = new RiskChange();

    @Data
    public static class TradeSuggestion {
        private Long fundId;
        private String fundCode;
        private String fundName;
        private BigDecimal currentWeight;
        private BigDecimal targetWeight;
        private BigDecimal weightDeviation;
        private BigDecimal currentMarketValue;
        private BigDecimal targetMarketValue;
        private String direction;
        private BigDecimal adjustmentAmount;
        private BigDecimal estimatedShare;
        private BigDecimal feeAmount;
        private String reason;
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

    @Data
    public static class RiskChange {
        private BigDecimal maxSingleFundWeight;
        private BigDecimal companyConcentration;
        private BigDecimal industryConcentration;
        private BigDecimal cashRatio;
        private BigDecimal maxDeviation;
        private String riskLevel;
    }
}
