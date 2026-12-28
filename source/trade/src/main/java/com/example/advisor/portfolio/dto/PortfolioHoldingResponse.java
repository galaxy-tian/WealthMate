package com.example.advisor.portfolio.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class PortfolioHoldingResponse {

    private Long holdingId;
    private Long productId;
    private Long fundId;
    private String fundCode;
    private String fundName;
    private String fundType;
    private Integer riskLevel;
    private String companyName;
    private BigDecimal targetWeight;
    private BigDecimal minWeight;
    private BigDecimal maxWeight;
    private Integer sortNo;
}
