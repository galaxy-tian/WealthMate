package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class RebalanceTaskResponse {

    private Long taskId;
    private String taskNo;
    private String taskName;
    private Long productId;
    private String productCode;
    private String productName;
    private String riskLevel;
    private Long strategyId;
    private String strategyCode;
    private String strategyName;
    private Long ruleId;
    private String sourceType;
    private String taskStatus;
    private String approvalStatus;
    private String executionStatus;
    private String triggerReason;
    private BigDecimal totalAsset;
    private BigDecimal estimatedBuyAmount;
    private BigDecimal estimatedSellAmount;
    private BigDecimal estimatedFee;
    private String operatorName;
    private LocalDateTime confirmTime;
    private LocalDateTime completeTime;
    private String status;
    private LocalDateTime createdAt;
}
