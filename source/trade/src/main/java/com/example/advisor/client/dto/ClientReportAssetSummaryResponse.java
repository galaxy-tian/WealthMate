package com.example.advisor.client.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ClientReportAssetSummaryResponse {

    private BigDecimal openingAsset;
    private BigDecimal closingAsset;
    private BigDecimal availableAmount;
    private BigDecimal investedAmount;
    private BigDecimal periodIncome;
    private BigDecimal cumulativeIncome;
    private BigDecimal periodReturn;
    private BigDecimal cumulativeReturn;
    private BigDecimal benchmarkReturn;
    private BigDecimal netCashFlow;
}
