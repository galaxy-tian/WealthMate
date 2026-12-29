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
public class FundDiagnosisResult {

    private String status;
    private OffsetDateTime dataTime;
    private String summary;
    private Map<String, Object> metrics = new LinkedHashMap<>();
    private List<String> warnings = new ArrayList<>();
    private List<String> dataQualityWarnings = new ArrayList<>();

    private String fundCode;
    private String fundName;
    private String fundType;
    private String companyName;
    private List<String> managerNames = new ArrayList<>();
    private LocalDate dataDate;
    private Integer navHistoryLength;
    private BigDecimal return1m;
    private BigDecimal return3m;
    private BigDecimal return6m;
    private BigDecimal return1y;
    private BigDecimal annualizedVolatility;
    private BigDecimal maxDrawdown;
    private Integer peerRank;
    private Integer peerSampleCount;
    private BigDecimal peerPercentile;
    private String peerRankingStatus;
    private String currentRiskLevel;
    private BigDecimal fundScale;
    private BigDecimal holdingConcentration;
    private Boolean historySufficient;
    private Boolean navStale;
    private List<String> missingItems = new ArrayList<>();
}
