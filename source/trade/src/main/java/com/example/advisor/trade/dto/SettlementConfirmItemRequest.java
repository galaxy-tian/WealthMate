package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class SettlementConfirmItemRequest {

    private BigDecimal executionNav;
    private java.time.LocalDate tradeDate;
    private Long deliveryId;
    private Long orderItemId;
    private String result;
    private BigDecimal confirmedAmount;
    private BigDecimal confirmedShare;
    private String errorCode;
    private String errorReason;
}
