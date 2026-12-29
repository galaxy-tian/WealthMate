package com.example.advisor.ai.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class AiContextSummary {

    private Boolean hasValidRiskAssessment;
    private String riskLevel;
    private String riskLevelLabel;
    private BigDecimal riskScore;
    private String dataAsOf;
    private String message;
}
