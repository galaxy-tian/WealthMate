package com.example.advisor.client.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class ClientPositionDetailResponse {

    private PositionOverview overview = new PositionOverview();
    private List<CurvePoint> incomeTrend = new ArrayList<>();
    private List<ComponentFund> componentFunds = new ArrayList<>();
    private List<AssetAllocation> assetAllocation = new ArrayList<>();
    private List<HistoryTrade> historyTrades = new ArrayList<>();
    private List<ClientFeeItemResponse> fees = new ArrayList<>();
    private DisclosureReport disclosureReport = new DisclosureReport();
    private RiskInfo risk = new RiskInfo();

    @Data
    public static class PositionOverview {
        private Long positionId;
        private Long accountId;
        private Long productId;
        private String positionType;
        private String positionTypeLabel;
        private String productCode;
        private String productName;
        private String riskLevel;
        private String riskLevelLabel;
        private BigDecimal availableCash;
        private BigDecimal frozenAmount;
        private BigDecimal holdingAmount;
        private BigDecimal holdingShare;
        private BigDecimal costAmount;
        private BigDecimal marketValue;
        private BigDecimal availableShare;
        private BigDecimal frozenShare;
        private BigDecimal redeemingShare;
        private BigDecimal todayIncome;
        private BigDecimal accumulatedIncome;
        private BigDecimal returnRate;
        private String status;
        private String statusLabel;
        private Boolean redemptionPending;
        private String statusNote;
        private LocalDateTime startTime;
    }

    @Data
    public static class CurvePoint {
        private LocalDate date;
        private BigDecimal marketValue;
        private BigDecimal dailyIncome;
        private BigDecimal accumulatedIncome;
        private BigDecimal returnRate;
        private BigDecimal productNav;
    }

    @Data
    public static class ComponentFund {
        private Long fundId;
        private String fundCode;
        private String fundName;
        private String fundType;
        private String fundTypeLabel;
        private BigDecimal targetWeight;
        private BigDecimal currentWeight;
        private BigDecimal marketValue;
        private BigDecimal incomeContribution;
    }

    @Data
    public static class AssetAllocation {
        private String assetType;
        private String assetTypeLabel;
        private BigDecimal ratio;
        private BigDecimal amount;
    }

    @Data
    public static class HistoryTrade {
        private Long orderId;
        private String orderNo;
        private String tradeType;
        private String tradeTypeLabel;
        private BigDecimal amount;
        private BigDecimal confirmedAmount;
        private String status;
        private String statusLabel;
        private LocalDateTime tradeTime;
    }

    @Data
    public static class DisclosureLink {
        private Long id;
        private String title;
        private String typeLabel;
        private LocalDateTime publishTime;
        private String path;
    }

    @Data
    public static class ReportLink {
        private Long id;
        private String title;
        private String typeLabel;
        private LocalDateTime publishTime;
        private String path;
    }

    @Data
    public static class DisclosureReport {
        private DisclosureLink latestDisclosure;
        private ReportLink latestMonthlyReport;
        private ReportLink latestQuarterlyReport;
        private List<String> riskNotices = new ArrayList<>();
    }

    @Data
    public static class RiskInfo {
        private String productRiskLevel;
        private String productRiskLevelLabel;
        private String customerRiskLevel;
        private String customerRiskLevelLabel;
        private BigDecimal maxDrawdown;
        private BigDecimal volatility;
        private BigDecimal concentration;
        private List<String> riskTips = new ArrayList<>();
    }
}
