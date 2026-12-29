package com.example.advisor.ai.dto;

import lombok.Data;

@Data
public class PortfolioRiskSummary {

    private String customerRiskLevel;
    private String portfolioRiskLevel;
    private Boolean matched;
    private String reason;
}
