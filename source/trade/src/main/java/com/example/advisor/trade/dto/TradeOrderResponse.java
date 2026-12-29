package com.example.advisor.trade.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class TradeOrderResponse {

    private Long orderId;
    private String orderNo;
    private String direction;
    private String settlementStatus;
    private int itemCount;
    private int pendingCount;
    private int openErrorCount;
    private String originalOrderNo;
    private Long taskId;
    private Long productId;
    private String productName;
    private Long wealthAccountId;
    private Long accountRebalanceId;
    private Long originalOrderId;
    private Long originalDeliveryId;
    private Long errorRecordId;
    private Long originalFundId;
    private Long replacementFundId;
    private String accountNo;
    private String customerNo;
    private String customerName;
    private String accountName;
    private String accountDisplayName;
    private String orderType;
    private String sourceType;
    private String status;
    private String rejectReason;
    private LocalDateTime submittedAt;
    private LocalDateTime createdAt;
}
