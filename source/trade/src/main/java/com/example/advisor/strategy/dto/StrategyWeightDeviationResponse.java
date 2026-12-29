package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
public class StrategyWeightDeviationResponse {

    private Long strategyId;
    private BigDecimal totalAsset;
    private BigDecimal maxDeviation;
    private BigDecimal maxAssetDeviation;
    private BigDecimal cashRatio;
    private String riskStatus;
    private List<String> triggerReasons = new ArrayList<>();
    private List<StrategyHoldingCurrentResponse.HoldingItem> fundDeviations = new ArrayList<>();
    private List<StrategyHoldingCurrentResponse.AssetItem> assetDeviations = new ArrayList<>();
}
