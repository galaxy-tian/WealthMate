package com.example.advisor.fund.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class FundListResponse {

    private Long fundId;
    private String fundCode;
    private String fundName;
    private String fundType;
    private java.math.BigDecimal latestNav;
    private Integer riskLevel;
    private String companyName;
    private LocalDateTime inceptionDate;
}
