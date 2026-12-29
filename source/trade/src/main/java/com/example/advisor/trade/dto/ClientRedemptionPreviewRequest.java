package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ClientRedemptionPreviewRequest {

    private Long positionId;
    private BigDecimal shares;
}
