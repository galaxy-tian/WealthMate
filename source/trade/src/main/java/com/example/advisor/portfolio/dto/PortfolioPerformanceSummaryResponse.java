package com.example.advisor.portfolio.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class PortfolioPerformanceSummaryResponse {

    private Long productId;
    private LocalDate latestDate;
    private BigDecimal latestNav;
    private BigDecimal return1w;
    private BigDecimal return1m;
    private BigDecimal return3m;
    private BigDecimal return6m;
    private BigDecimal return1y;
    private BigDecimal returnSinceInception;
    private BigDecimal maxDrawdown;
    private BigDecimal volatility;
    private BigDecimal sharpeRatio;
}
