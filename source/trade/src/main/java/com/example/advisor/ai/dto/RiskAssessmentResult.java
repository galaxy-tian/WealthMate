package com.example.advisor.ai.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
public class RiskAssessmentResult {

    private String status;
    private OffsetDateTime dataTime;
    private String summary;
    private Map<String, Object> metrics = new LinkedHashMap<>();
    private List<String> warnings = new ArrayList<>();
    private List<String> dataQualityWarnings = new ArrayList<>();

    private String assessmentStatus;
    private LocalDateTime assessmentDate;
    private LocalDateTime expireTime;
    private BigDecimal riskScore;
    private String officialRiskLevel;
    private String officialRiskLevelLabel;
    private String riskCapacityDescription;
    private String portfolioRiskLevel;
    private String highestProductRiskLevel;
    private String matchResult;
    private String concentrationRisk;
    private String volatilityRisk;
    private String drawdownRisk;
    private String liquidityRisk;
    private String dataQualityRisk;
    private List<String> reassessmentReasons = new ArrayList<>();
    private List<RiskDimension> dimensions = new ArrayList<>();

    @Data
    public static class RiskDimension {
        private String name;
        private String level;
        private String description;
    }
}
