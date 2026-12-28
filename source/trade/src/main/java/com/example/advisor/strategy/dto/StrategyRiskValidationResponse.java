package com.example.advisor.strategy.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class StrategyRiskValidationResponse {

    private String status;
    private String strategyRiskLevel;
    private String fundRiskExposure;
    private String concentrationRisk;
    private String liquidityRisk;
    private List<String> warnings = new ArrayList<>();
    private List<String> blockedReasons = new ArrayList<>();
}
