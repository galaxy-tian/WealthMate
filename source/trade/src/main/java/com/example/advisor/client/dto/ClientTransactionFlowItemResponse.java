package com.example.advisor.client.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ClientTransactionFlowItemResponse {

    private Long flowId;
    private String flowNo;
    private String flowType;
    private String flowTypeLabel;
    private Long productId;
    private String productName;
    private Long orderId;
    private String orderNo;
    private BigDecimal amount = BigDecimal.ZERO;
    private BigDecimal beforeAmount = BigDecimal.ZERO;
    private BigDecimal afterAmount = BigDecimal.ZERO;
    private String status;
    private String statusLabel;
    private LocalDateTime flowTime;
    private String summary;
}
