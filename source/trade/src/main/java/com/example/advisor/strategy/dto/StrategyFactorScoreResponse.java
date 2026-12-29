package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class StrategyFactorScoreResponse {

    private Long scoreId;
    private Long strategyId;
    private Long fundId;
    private String fundCode;
    private String fundName;
    private LocalDate scoreDate;
    private BigDecimal totalScore;
    private String detailJson;
}
