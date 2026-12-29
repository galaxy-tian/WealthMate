package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class WealthAccountListMetric {

    private Long wealthAccountId;
    private Integer holdingFundCount;
    private BigDecimal maxDeviation;
}
