package com.example.advisor.factor.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class DerivedFactorResponse {

    private Long derivedFactorId;
    private String factorCode;
    private String factorName;
    private String factorDesc;
    private String factorCategory;
    private String normalizationMethod;
    private String missingValueMethod;
    private String outlierMethod;
    private String calculationFrequency;
    private String status;
    private Integer version;
    private Long creatorId;
    private String creatorName;
    private Integer itemCount;
    private LocalDateTime latestCalculatedAt;
    private String latestCalculationStatus;
    private BigDecimal averageScore;
    private BigDecimal maxScore;
    private BigDecimal minScore;
    private List<Integer> scoreDistribution;
    private List<DerivedFactorResultResponse> topFunds;
    private java.time.LocalDate scoreDate;
    private List<DerivedFactorItemResponse> items;
    private List<DerivedFactorCalculationResponse> calculations;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
