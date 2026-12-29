package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
public class AccountDeviationResponse {

    private Long accountId;
    private String accountNo;
    private Long productId;
    private String productName;
    private BigDecimal totalAsset;
    private BigDecimal availableAmount;
    private BigDecimal maxDeviation;
    private String riskStatus;
    private List<AccountDeviationItemResponse> currentHoldings = new ArrayList<>();
    private List<AccountDeviationItemResponse> standardHoldings = new ArrayList<>();
    private List<AccountDeviationItemResponse> deviations = new ArrayList<>();
    private List<String> riskMessages = new ArrayList<>();
}
