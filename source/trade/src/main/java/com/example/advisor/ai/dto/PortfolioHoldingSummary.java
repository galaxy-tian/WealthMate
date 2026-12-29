package com.example.advisor.ai.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class PortfolioHoldingSummary {

    private String productName;
    private String productType;
    private String productRiskLevel;
    private BigDecimal marketValue;
    private BigDecimal weight;
    private BigDecimal floatingProfitLoss;
    private BigDecimal returnRate;
}
