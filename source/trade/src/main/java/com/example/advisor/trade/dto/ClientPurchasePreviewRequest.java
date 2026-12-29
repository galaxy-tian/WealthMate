package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ClientPurchasePreviewRequest {

    private Long productId;
    private Long accountId;
    private BigDecimal amount;
}
