package com.example.advisor.factor.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class FactorValueResponse {

    private Long factorValueId;
    private Long factorId;
    private String factorCode;
    private String factorName;
    private String targetType;
    private Long targetId;
    private String targetCode;
    private String targetName;
    private LocalDate valueDate;
    private BigDecimal factorValue;
    private String sourceBatch;
}
