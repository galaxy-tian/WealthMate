package com.example.advisor.ai.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Data
public class AiRiskContext {

    private Long assessmentId;
    private String questionnaireId;
    private Integer questionnaireVersion;
    private String riskLevel;
    private String riskLevelLabel;
    private BigDecimal totalScore;
    private Map<String, BigDecimal> dimensionScores = new LinkedHashMap<>();
    private LocalDateTime assessedAt;
    private LocalDateTime validUntil;
    private String status;
    private OffsetDateTime dataAsOf;
    private LocalDateTime assessmentUpdatedAt;
    private boolean valid;
    private String unavailableReason;
}
