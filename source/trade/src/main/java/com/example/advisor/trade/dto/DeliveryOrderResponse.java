package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class DeliveryOrderResponse {
    private java.time.LocalDate tradeDate;
    private BigDecimal executionNav;
    private BigDecimal publishedNav;
    private BigDecimal latestNav;

    private Long deliveryId;
    private String deliveryNo;
    private Long orderId;
    private String orderNo;
    private Long taskId;
    private Long productId;
    private String productName;
    private Long orderItemId;
    private Long wealthAccountId;
    private String accountNo;
    private Long fundId;
    private String fundCode;
    private String fundName;
    private String direction;
    private String orderStatus;
    private BigDecimal applyAmount;
    private BigDecimal applyShare;
    private BigDecimal referenceNav;
    private Long errorId;
    private String errorNo;
    private BigDecimal failedAmount;
    private BigDecimal beforeQuantity;
    private BigDecimal changeQuantity;
    private BigDecimal afterQuantity;
    private String flowNo;
    private BigDecimal cashChange;
    private BigDecimal availableCash;
    private BigDecimal frozenAmount;
    private BigDecimal totalAsset;
    private BigDecimal snapshotCash;
    private BigDecimal snapshotFrozen;
    private BigDecimal snapshotTotal;
    private java.time.LocalDate snapshotDate;
    private BigDecimal confirmedAmount;
    private BigDecimal confirmedShare;
    private BigDecimal feeAmount;
    private String result;
    private String errorCode;
    private String errorReason;
    private LocalDateTime confirmedAt;
}
