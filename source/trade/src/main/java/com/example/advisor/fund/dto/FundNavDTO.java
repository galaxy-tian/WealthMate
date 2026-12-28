package com.example.advisor.fund.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class FundNavDTO {

    private LocalDateTime navDate;
    private BigDecimal nav;
    private BigDecimal accumulatedNav;
    private BigDecimal dailyGrowthRate;
}
