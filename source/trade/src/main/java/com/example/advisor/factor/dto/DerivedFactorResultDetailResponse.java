package com.example.advisor.factor.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class DerivedFactorResultDetailResponse {

    private Long detailId;
    private Long baseFactorId;
    private String factorCode;
    private String factorName;
    private BigDecimal rawValue;
    private BigDecimal processedValue;
    private BigDecimal standardizedValue;
    private BigDecimal weightedScore;
}
