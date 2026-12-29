package com.example.advisor.fund.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class FundManagerDetailResponse {

    private Long managerId;
    private String managerCode;
    private String managerName;
    private String education;
    private String profile;
    private LocalDateTime qualificationDate;
    private String introduction;
    private Long managedFundCount;
    private LocalDateTime earliestStartDate;
    private LocalDateTime latestEndDate;
    private List<FundListResponse> currentFunds;
    private List<FundListResponse> historicalFunds;
    private BigDecimal averageReturn1y;
    private BigDecimal averageMaxDrawdown;
    private BigDecimal averageSharpeRatio;
}
