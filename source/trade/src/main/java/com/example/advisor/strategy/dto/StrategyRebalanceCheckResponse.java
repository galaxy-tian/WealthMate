package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class StrategyRebalanceCheckResponse {

    private Long checkId;
    private Long strategyId;
    private Long ruleId;
    private Boolean triggered;
    private String triggerStatus;
    private String triggerType;
    private List<String> triggerReasons = new ArrayList<>();
    private BigDecimal maxDeviation;
    private BigDecimal totalAsset;
    private BigDecimal currentCashRatio;
    private String suggestedAction;
    private LocalDateTime checkTime;
    private List<StrategyHoldingCurrentResponse.HoldingItem> fundDeviations = new ArrayList<>();
    private List<StrategyHoldingCurrentResponse.AssetItem> assetDeviations = new ArrayList<>();
    private List<String> concentrationRisks = new ArrayList<>();
}
