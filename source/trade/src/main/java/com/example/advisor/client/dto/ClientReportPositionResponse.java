package com.example.advisor.client.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ClientReportPositionResponse {

    private Long productId;
    private String productName;
    private BigDecimal openingMarketValue;
    private BigDecimal closingMarketValue;
    private BigDecimal holdingRatio;
    private BigDecimal periodIncome;
    private BigDecimal incomeContribution;
    private BigDecimal buyAmount;
    private BigDecimal redeemAmount;
}
