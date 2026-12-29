package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ClientTradeRequest {

    private Long customerId;
    private Long productId;
    private Long wealthAccountId;
    private BigDecimal amount;
    private String clientRequestId;
}
