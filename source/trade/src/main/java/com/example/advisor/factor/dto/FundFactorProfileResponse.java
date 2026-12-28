package com.example.advisor.factor.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class FundFactorProfileResponse {

    private Long factorId;
    private String factorCode;
    private String factorName;
    private String factorCategory;
    private String valueUnit;
    private LocalDate valueDate;
    private BigDecimal factorValue;
}
