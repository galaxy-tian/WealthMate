package com.example.advisor.client.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ClientReportRiskMetricResponse {

    private BigDecimal annualVolatility;
    private BigDecimal maxDrawdown;
    private BigDecimal sharpeRatio;
    private BigDecimal concentration;
    private String riskLevel;
    private String riskLevelLabel;
    private String riskChange;
}
