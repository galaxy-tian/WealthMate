package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class StrategyPerformanceResponse {

    private Long id;
    private Long strategyId;
    private LocalDate performanceDate;
    private BigDecimal navValue;
    private BigDecimal dailyReturn;
    private BigDecimal cumulativeReturn;
    private BigDecimal benchmarkNav;
}
