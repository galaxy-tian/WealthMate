package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ClientRedemptionSubmitRequest {
    private Integer ruleRevision;

    private Long positionId;
    private BigDecimal shares;
    private String clientRequestId;
}
