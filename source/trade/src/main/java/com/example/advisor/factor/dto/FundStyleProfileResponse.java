package com.example.advisor.factor.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class FundStyleProfileResponse {

    private Long profileId;
    private Long fundId;
    private String fundCode;
    private String fundName;
    private LocalDate profileDate;
    private BigDecimal growthScore;
    private BigDecimal valueScore;
    private BigDecimal balancedScore;
    private BigDecimal defensiveScore;
    private BigDecimal aggressiveScore;
    private String primaryStyle;
    private String secondaryStyle;
    private BigDecimal comprehensiveScore;
    private Integer peerRanking;
    private String strengthText;
    private String riskText;
}
