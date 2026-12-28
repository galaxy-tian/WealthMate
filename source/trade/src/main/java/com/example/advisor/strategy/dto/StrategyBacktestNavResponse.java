package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class StrategyBacktestNavResponse {

    private Long backtestId;
    private LocalDate navDate;
    private BigDecimal navValue;
    private BigDecimal cumulativeReturn;
    private BigDecimal benchmarkNav;
    private BigDecimal benchmarkReturn;
    private BigDecimal dailyReturn;
    private BigDecimal drawdown;
    private BigDecimal cashAmount;
    private BigDecimal totalAsset;
}
