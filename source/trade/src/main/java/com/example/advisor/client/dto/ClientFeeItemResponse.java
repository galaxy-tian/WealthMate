package com.example.advisor.client.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class ClientFeeItemResponse {

    private Long feeId;
    private String feeNo;
    private String feeType;
    private String feeTypeLabel;
    private Long productId;
    private String productName;
    private Long orderId;
    private String orderNo;
    private BigDecimal calculationBase;
    private BigDecimal feeRate;
    private BigDecimal feeAmount;
    private String status;
    private String statusLabel;
    private LocalDate chargeDate;
    private String description;
}
