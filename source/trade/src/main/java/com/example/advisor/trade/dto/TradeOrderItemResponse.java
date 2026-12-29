package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class TradeOrderItemResponse {

    private Long orderItemId;
    private Long orderId;
    private Long fundId;
    private String fundCode;
    private String fundName;
    private String direction;
    private BigDecimal amount;
    private BigDecimal shareAmount;
    private String status;
}
