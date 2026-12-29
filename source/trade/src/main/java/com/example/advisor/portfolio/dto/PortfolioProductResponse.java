package com.example.advisor.portfolio.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class PortfolioProductResponse {

    private Long productId;
    private String productCode;
    private String productName;
    private Long strategyId;
    private String strategyName;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Integer strategyVersion;
    private String riskLevel;
    private BigDecimal targetReturn;
    private String investmentHorizon;
    private Integer minHoldingDays;
    private String suitableCustomer;
    private String productTags;
    private String productSummary;
    private String investPeriod;
    private String productType;
    private String description;
    private String status;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Integer version;
    private BigDecimal currentScale;
    private BigDecimal scaleLimit;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String creatorName;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private LocalDateTime createdAt;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private LocalDateTime updatedAt;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private LocalDateTime listedTime;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private LocalDateTime terminatedTime;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private PortfolioPerformanceSummaryResponse summary;
}
