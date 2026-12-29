package com.example.advisor.ai.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
public class StrategyAdviceResult {

    private String status;
    private OffsetDateTime dataTime;
    private String summary;
    private Map<String, Object> metrics = new LinkedHashMap<>();
    private List<String> warnings = new ArrayList<>();
    private List<String> dataQualityWarnings = new ArrayList<>();

    private String officialRiskLevel;
    private String officialRiskLevelLabel;
    private BigDecimal riskScore;
    private String riskAssessmentStatus;
    private List<AllocationItem> currentAllocation = new ArrayList<>();
    private List<TargetRange> targetRanges = new ArrayList<>();
    private List<AllocationDeviation> deviations = new ArrayList<>();
    private List<String> constraints = new ArrayList<>();
    private List<String> mainObjectives = new ArrayList<>();

    @Data
    public static class AllocationItem {
        private String assetClass;
        private BigDecimal weight;
    }

    @Data
    public static class TargetRange {
        private String assetClass;
        private BigDecimal lower;
        private BigDecimal upper;
    }

    @Data
    public static class AllocationDeviation {
        private String assetClass;
        private BigDecimal currentWeight;
        private BigDecimal targetLower;
        private BigDecimal targetUpper;
        private BigDecimal deviation;
        private String status;
    }
}
