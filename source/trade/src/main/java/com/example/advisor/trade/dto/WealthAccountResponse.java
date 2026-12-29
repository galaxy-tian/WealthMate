package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class WealthAccountResponse {

    private Long wealthAccountId;
    private Long customerId;
    private String accountNo;
    private String customerNo;
    private String customerName;
    private Long productId;
    private String productCode;
    private String productName;
    private String status;
    private Boolean isTestData;
    private BigDecimal availableCash;
    private BigDecimal frozenAmount;
    private BigDecimal totalAsset;
    private Integer holdingFundCount;
    private BigDecimal maxDeviation;
    private String riskLevel;
    private String deviationStatus;
    private LocalDateTime createdAt;
}
