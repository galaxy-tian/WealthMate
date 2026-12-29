package com.example.advisor.portfolio.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class ProductPerformanceResponse {

    private Long performanceId;
    private Long productId;
    private LocalDate performanceDate;
    private BigDecimal nav;
    private BigDecimal dailyReturn;
    private BigDecimal cumulativeReturn;
}
