package com.example.advisor.ai.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
public class MarketAnalysisResult {

    private String status;
    private OffsetDateTime dataTime;
    private String summary;
    private Map<String, Object> metrics = new LinkedHashMap<>();
    private List<String> warnings = new ArrayList<>();
    private List<String> dataQualityWarnings = new ArrayList<>();

    private LocalDate dataStartDate;
    private LocalDate dataEndDate;
    private String dataCoverage;
    private Integer fundSampleCount;
    private Integer fundCategoryCount;
    private BigDecimal return1mMedian;
    private BigDecimal return3mMedian;
    private BigDecimal risingFundRatio;
    private BigDecimal fallingFundRatio;
    private BigDecimal returnDispersion;
    private BigDecimal volatilityMedian;
    private BigDecimal maxDrawdownMedian;
    private List<CategorySignal> strongCategories = new ArrayList<>();
    private List<CategorySignal> riskCategories = new ArrayList<>();

    @Data
    public static class CategorySignal {
        private String category;
        private Integer sampleCount;
        private BigDecimal return1mMedian;
        private BigDecimal return3mMedian;
        private BigDecimal volatilityMedian;
        private BigDecimal maxDrawdownMedian;
        private String reason;
    }
}
