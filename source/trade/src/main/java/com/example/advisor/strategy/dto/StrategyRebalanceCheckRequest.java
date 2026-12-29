package com.example.advisor.strategy.dto;

import lombok.Data;

@Data
public class StrategyRebalanceCheckRequest {

    private Boolean manual;
    private String triggerType;
}
