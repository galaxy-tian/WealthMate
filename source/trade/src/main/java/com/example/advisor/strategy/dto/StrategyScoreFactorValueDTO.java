package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class StrategyScoreFactorValueDTO {

    private Long factorId;
    private String factorCode;
    private String factorName;
    private BigDecimal factorValue;
}
