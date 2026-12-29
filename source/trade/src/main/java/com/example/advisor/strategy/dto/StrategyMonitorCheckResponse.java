package com.example.advisor.strategy.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class StrategyMonitorCheckResponse {

    private Long strategyId;
    private int generatedCount;
    private List<StrategyWarningResponse> warnings = new ArrayList<>();
}
