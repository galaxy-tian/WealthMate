package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;

/** One order in a client purchase, not one row per fund or fee. */
@Data
public class PurchasePosting {
    private Long originId;
    private Long orderId;
    private String orderNo;
    private String status;
    private Long errorId;
    private String errorNo;
    private String handleStatus;
    private BigDecimal requested;
    private BigDecimal filled;
    private BigDecimal reserved;
    private BigDecimal released;
    private BigDecimal charged;
    private BigDecimal refunded;
    private String releaseNos;
    private String refundNos;
    private Boolean pending;
    private Boolean feeMismatch;
}
