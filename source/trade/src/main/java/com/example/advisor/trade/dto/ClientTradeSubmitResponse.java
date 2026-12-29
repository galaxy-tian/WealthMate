package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ClientTradeSubmitResponse {

    private Long orderId;
    private String orderNo;
    private String orderType;
    private String orderTypeLabel;
    private String status;
    private String statusLabel;
    private Long productId;
    private String productName;
    private BigDecimal amount;
    private BigDecimal shares;
    private BigDecimal feeRate;
    private BigDecimal estimatedFee;
    private BigDecimal estimatedTotalDebit;
    private String feeDescription;
    private String clientRequestId;
    private Boolean duplicated;
    private LocalDateTime submittedAt;
}
