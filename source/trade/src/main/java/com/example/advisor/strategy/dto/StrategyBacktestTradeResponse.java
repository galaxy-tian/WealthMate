package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class StrategyBacktestTradeResponse {

    private Long tradeId;
    private Long backtestId;
    private String tradeNo;
    private LocalDate tradeDate;
    private Long fundId;
    private String fundCode;
    private String fundName;
    private String tradeDirection;
    private String tradeReason;
    private BigDecimal tradeNav;
    private BigDecimal beforeWeight;
    private BigDecimal targetWeight;
    private BigDecimal afterWeight;
    private BigDecimal tradeAmount;
    private BigDecimal tradeUnits;
    private BigDecimal feeAmount;
    private BigDecimal slippageAmount;
    private BigDecimal turnoverRate;
}
