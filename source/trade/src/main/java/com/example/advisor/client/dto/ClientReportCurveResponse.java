package com.example.advisor.client.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class ClientReportCurveResponse {

    private LocalDate date;
    private BigDecimal assetValue;
    private BigDecimal cumulativeIncome;
    private BigDecimal benchmarkReturn;
    private BigDecimal periodIncome;
}
