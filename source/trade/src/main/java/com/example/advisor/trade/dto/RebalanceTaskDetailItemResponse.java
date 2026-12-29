package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class RebalanceTaskDetailItemResponse {

    private Long detailId;
    private Long taskId;
    private Long fundId;
    private String fundCode;
    private String fundName;
    private BigDecimal currentWeight;
    private BigDecimal targetWeight;
    private BigDecimal weightDeviation;
    private BigDecimal currentMarketValue;
    private BigDecimal targetMarketValue;
    private String adjustmentDirection;
    private BigDecimal adjustmentAmount;
    private BigDecimal estimatedShare;
    private String reason;
    private BigDecimal oldWeight;
    private BigDecimal newWeight;
    private BigDecimal diffWeight;
    private String tradeDirection;
    private BigDecimal estimateAmount;
}
