package com.example.advisor.trade.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ErrorTradeCandidateResponse {

    private Long candidateId;
    private Long fundId;
    private String fundCode;
    private String fundName;
    private String fundType;
    private Integer riskLevel;
    private String companyName;
    private BigDecimal return1y;
    private BigDecimal maxDrawdown;
    private BigDecimal sharpeRatio;
    private BigDecimal factorScore;
    private String primaryStyle;
    private BigDecimal similarityScore;
    private Boolean riskMatch;
    private Boolean typeMatch;
    private BigDecimal liquidityScore;
    private String selectionReason;
    private Boolean recommended;
    private LocalDateTime createTime;
}
