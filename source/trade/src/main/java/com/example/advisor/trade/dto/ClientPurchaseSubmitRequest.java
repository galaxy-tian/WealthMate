package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ClientPurchaseSubmitRequest {
    private Integer ruleRevision;

    private Long productId;
    private Long accountId;
    private BigDecimal amount;
    private String clientRequestId;
}
