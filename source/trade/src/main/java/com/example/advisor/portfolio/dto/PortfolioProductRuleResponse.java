package com.example.advisor.portfolio.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class PortfolioProductRuleResponse {

    private Long ruleId;
    private Long productId;
    private BigDecimal minBuyAmount;
    private BigDecimal minAppendAmount;
    private BigDecimal minRedeemAmount;
    private Integer lockPeriodDays;
    private String feeRule;
    private String redeemRule;
    private String status;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private LocalDateTime createdAt;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private LocalDateTime updatedAt;
}
