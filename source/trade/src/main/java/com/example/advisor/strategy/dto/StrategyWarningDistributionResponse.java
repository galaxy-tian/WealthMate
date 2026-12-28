package com.example.advisor.strategy.dto;

import lombok.Data;

@Data
public class StrategyWarningDistributionResponse {

    private String dimension;
    private String code;
    private String name;
    private long count;
}
