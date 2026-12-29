package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class StrategyBacktestHoldingResponse {

    private Long holdingId;
    private Long backtestId;
    private LocalDate snapshotDate;
    private Long fundId;
    private String fundCode;
    private String fundName;
    private String fundType;
    private BigDecimal holdingUnits;
    private BigDecimal nav;
    private BigDecimal marketValue;
    private BigDecimal weight;
    private BigDecimal targetWeight;
    private BigDecimal deviation;
    private BigDecimal costAmount;
    private BigDecimal floatingProfit;
    private Integer sortNo;
}
