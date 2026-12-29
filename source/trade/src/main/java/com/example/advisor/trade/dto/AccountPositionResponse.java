package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class AccountPositionResponse {

    private Long positionId;
    private Long wealthAccountId;
    private Long fundId;
    private String fundCode;
    private String fundName;
    private BigDecimal shareAmount;
    private BigDecimal marketValue;
    private BigDecimal costAmount;
}
