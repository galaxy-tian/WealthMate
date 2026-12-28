package com.example.advisor.fund.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class FundCompanyResponse {

    private Long companyId;
    private String companyCode;
    private String companyName;
    private LocalDateTime establishDate;
    private BigDecimal manageScale;
    private String description;
}
