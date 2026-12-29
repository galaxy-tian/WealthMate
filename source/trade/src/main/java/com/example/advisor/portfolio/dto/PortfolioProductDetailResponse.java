package com.example.advisor.portfolio.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.util.List;

@Data
public class PortfolioProductDetailResponse {

    private Long productId;
    private boolean investmentLocked;
    private String productCode;
    private String productName;
    private Long strategyId;
    private String strategyName;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Integer strategyVersion;
    private String riskLevel;
    private java.math.BigDecimal targetReturn;
    private String investmentHorizon;
    private Integer minHoldingDays;
    private String suitableCustomer;
    private String productTags;
    private String productSummary;
    private String investPeriod;
    private String productType;
    private String description;
    private String status;
    private java.time.LocalDateTime listedTime;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Integer version;
    private java.math.BigDecimal currentScale;
    private java.math.BigDecimal scaleLimit;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String creatorName;
    private List<PortfolioHoldingResponse> holdings;
    private List<PortfolioProductAssetAllocationResponse> assetAllocations;
    private List<ProductPerformanceResponse> performanceList;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<ProductApprovalResponse> approvals;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<ProductRiskRuleResponse> riskRules;
    private PortfolioProductRuleResponse rule;
    private List<ProductDisclosureResponse> disclosures;
    private List<PortfolioProductRiskMetricResponse> riskMetrics;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<PortfolioProductVersionResponse> versions;
    private com.fasterxml.jackson.databind.node.ObjectNode formMetadata;
}
