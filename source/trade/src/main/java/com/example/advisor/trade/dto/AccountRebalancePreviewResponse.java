package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
public class AccountRebalancePreviewResponse {

    private Long accountRebalanceId;
    private Long accountId;
    private String status;
    private BigDecimal estimatedBuyAmount;
    private BigDecimal estimatedSellAmount;
    private BigDecimal estimatedFee;
    private BigDecimal maxDeviation;
    private ValidationResultResponse validation;
    private List<AccountDeviationItemResponse> beforeHoldings = new ArrayList<>();
    private List<AccountDeviationItemResponse> standardHoldings = new ArrayList<>();
    private List<AccountDeviationItemResponse> suggestions = new ArrayList<>();
    private List<AccountDeviationItemResponse> afterHoldings = new ArrayList<>();
    private List<String> assetAllocationChanges = new ArrayList<>();
    private List<String> riskChanges = new ArrayList<>();
}
