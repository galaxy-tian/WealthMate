package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class WealthAccountOpenRequest {

    private Long customerId;
    private Long productId;
    private Long agreementId;
    private BigDecimal initialAmount;
}
