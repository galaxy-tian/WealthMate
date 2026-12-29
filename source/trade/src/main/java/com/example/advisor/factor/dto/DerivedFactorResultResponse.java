package com.example.advisor.factor.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
public class DerivedFactorResultResponse {

    private Long resultId;
    private Long derivedFactorId;
    private Long fundId;
    private String fundCode;
    private String fundName;
    private String fundType;
    private Integer riskLevel;
    private LocalDate calculationDate;
    private BigDecimal rawScore;
    private BigDecimal normalizedScore;
    private BigDecimal percentileRank;
    private Integer ranking;
    private Integer sampleCount;
    private String primaryContribution;
    private List<DerivedFactorResultDetailResponse> details;
}
