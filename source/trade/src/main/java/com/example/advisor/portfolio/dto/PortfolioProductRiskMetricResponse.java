package com.example.advisor.portfolio.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class PortfolioProductRiskMetricResponse {

    private Long id;
    private Long productId;
    private LocalDate calculationDate;
    private BigDecimal annualReturn;
    private BigDecimal annualVolatility;
    private BigDecimal maxDrawdown;
    private BigDecimal sharpeRatio;
    private BigDecimal sortinoRatio;
    private BigDecimal calmarRatio;
}
