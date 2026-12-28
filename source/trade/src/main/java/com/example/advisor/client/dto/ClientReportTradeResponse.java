package com.example.advisor.client.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ClientReportTradeResponse {

    private String tradeType;
    private String tradeTypeLabel;
    private Integer tradeCount;
    private BigDecimal totalAmount;
    private BigDecimal confirmedAmount;
    private Integer failedCount;
}
