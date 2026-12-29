package com.example.advisor.client.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ClientPositionListResponse {

    private Long positionId;
    private Long accountId;
    private Long productId;
    private String positionType;
    private String positionTypeLabel;
    private String productCode;
    private String productName;
    private String riskLevel;
    private String riskLevelLabel;
    private BigDecimal holdingAmount;
    private BigDecimal holdingShare;
    private BigDecimal marketValue;
    private BigDecimal costAmount;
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
