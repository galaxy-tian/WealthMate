package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class AccountRebalanceResponse {

    private Long accountRebalanceId;
    private String rebalanceNo;
    private Long approvalTaskId;
    private String approvalTaskNo;
    private String approvalStatus;
    private Long accountId;
    private String accountNo;
    private String customerNo;
    private String customerName;
    private Long customerId;
    private Long productId;
    private String productCode;
    private String productName;
    private Long strategyId;
    private Long tradeOrderId;
    private String tradeOrderNo;
    private String tradeOrderStatus;
    private String rebalanceReason;
    private BigDecimal totalAsset;
    private BigDecimal availableAmount;
    private String beforeRiskLevel;
    private String afterRiskLevel;
    private BigDecimal maxDeviation;
    private BigDecimal estimatedBuyAmount;
    private BigDecimal estimatedSellAmount;
    private BigDecimal estimatedFee;
    private String creatorName;
    private String confirmerName;
    private String confirmOpinion;
    private Long approvedBy;
    private LocalDateTime approvedAt;
    private String rejectReason;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime confirmedAt;
    private LocalDateTime completedAt;
    private List<AccountDeviationItemResponse> details = new ArrayList<>();
    private List<AccountDeviationItemResponse> beforeHoldings = new ArrayList<>();
    private List<AccountDeviationItemResponse> standardHoldings = new ArrayList<>();
    private List<AccountDeviationItemResponse> afterHoldings = new ArrayList<>();
    private List<TradeOrderResponse> orders = new ArrayList<>();
    private List<DeliveryOrderResponse> settlements = new ArrayList<>();
}
