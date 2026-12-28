package com.example.advisor.client.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ClientOrderListResponse {

    private Long orderId;
    private String orderNo;
    private String orderType;
    private String orderTypeLabel;
    private Long productId;
    private String productName;
    private BigDecimal applyAmount;
    private BigDecimal applyShare;
    private BigDecimal confirmedAmount;
    private BigDecimal confirmedShare;
    private BigDecimal feeAmount;
    private String status;
    private String statusLabel;
    private LocalDateTime applyTime;
    private LocalDateTime confirmedTime;
}
