package com.example.advisor.client.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class ClientAssetTrendPointResponse {

    private LocalDate date;
    private BigDecimal totalAsset = BigDecimal.ZERO;
    private BigDecimal dailyIncome = BigDecimal.ZERO;
    private BigDecimal accumulatedIncome = BigDecimal.ZERO;
}
