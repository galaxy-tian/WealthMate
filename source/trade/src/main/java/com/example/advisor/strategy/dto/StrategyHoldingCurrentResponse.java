package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Data
public class StrategyHoldingCurrentResponse {

    private Long strategyId;
    private String strategyCode;
    private String strategyName;
    private String sourceType;
    private String sourceLabel;
    private LocalDate snapshotDate;
    private BigDecimal totalAsset;
    private BigDecimal cashAmount;
    private BigDecimal cashRatio;
    private List<HoldingItem> holdings = new ArrayList<>();
    private List<AssetItem> assetAllocations = new ArrayList<>();

    @Data
    public static class HoldingItem {
        private Long fundId;
        private String fundCode;
        private String fundName;
        private String fundType;
        private String assetClass;
        private String companyName;
        private String industryName;
        private BigDecimal fundNav;
        private BigDecimal fundShare;
        private BigDecimal marketValue;
        private BigDecimal currentWeight;
        private BigDecimal actualWeight;
        private BigDecimal targetWeight;
        private BigDecimal deviation;
        private BigDecimal absDeviation;
        private String riskStatus;
    }

    @Data
    public static class AssetItem {
        private String assetType;
        private String assetName;
        private BigDecimal currentWeight;
        private BigDecimal targetWeight;
        private BigDecimal deviation;
        private BigDecimal marketValue;
    }
}
