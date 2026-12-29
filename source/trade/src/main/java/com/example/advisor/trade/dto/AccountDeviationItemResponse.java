package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class AccountDeviationItemResponse {

    private Long fundId;
    private String fundCode;
    private String fundName;
    private BigDecimal standardWeight;
    private BigDecimal currentWeight;
    private BigDecimal weightDeviation;
    private BigDecimal currentMarketValue;
    private BigDecimal targetMarketValue;
    private String deviationStatus;
    private String adjustmentDirection;
    private BigDecimal adjustmentAmount;
    private BigDecimal estimatedShare;
    private BigDecimal currentShare;
    private String adjustmentReason;
}
