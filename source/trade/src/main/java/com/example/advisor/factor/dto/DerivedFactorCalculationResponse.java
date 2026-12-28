package com.example.advisor.factor.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class DerivedFactorCalculationResponse {

    private Long calculationId;
    private Long derivedFactorId;
    private LocalDate calculationDate;
    private String calculationStatus;
    private Integer totalFundCount;
    private Integer successCount;
    private Integer failureCount;
    private String errorMessage;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private String operatorName;
}
