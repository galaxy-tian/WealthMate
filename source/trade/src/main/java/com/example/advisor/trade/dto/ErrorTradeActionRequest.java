package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ErrorTradeActionRequest {
    private BigDecimal adjustedShare;

    private String handleMethod;
    private Long replacementFundId;
    private BigDecimal adjustedAmount;
    private Long operatorId;
    private String operatorName;
    private String opinion;
    private String reason;
}
