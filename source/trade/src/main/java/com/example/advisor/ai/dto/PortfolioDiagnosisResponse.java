package com.example.advisor.ai.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class PortfolioDiagnosisResponse {

    private OffsetDateTime dataTime;
    private AccountSummary accountSummary = new AccountSummary();
    private List<PortfolioAssetAllocationItem> assetAllocation = new ArrayList<>();
    private List<PortfolioHoldingSummary> holdings = new ArrayList<>();
    private Concentration concentration = new Concentration();
    private PortfolioRiskSummary riskSummary = new PortfolioRiskSummary();
    private List<PortfolioDiagnosisWarning> warnings = new ArrayList<>();
    private List<String> dataQualityWarnings = new ArrayList<>();

    @Data
    public static class AccountSummary {
        private BigDecimal totalAsset = BigDecimal.ZERO;
        private BigDecimal availableCash = BigDecimal.ZERO;
        private BigDecimal positionMarketValue = BigDecimal.ZERO;
        private int holdingCount;
        private BigDecimal totalFloatingProfitLoss = BigDecimal.ZERO;
        private BigDecimal totalReturnRate;
    }

    @Data
    public static class Concentration {
        private BigDecimal maxSingleHoldingWeight = BigDecimal.ZERO;
        private BigDecimal topThreeHoldingWeight = BigDecimal.ZERO;
    }
}
