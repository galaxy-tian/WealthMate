package com.example.advisor.client.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class ClientRiskAssessmentResponse {

    private Long assessmentId;
    private String batchNo;
    private BigDecimal totalScore;
    private String riskLevel;
    private String riskLevelLabel;
    private LocalDateTime assessTime;
    private LocalDateTime expireTime;
    private String status;
    private Boolean valid;
    private List<DimensionScore> dimensionScores = new ArrayList<>();

    @Data
    public static class DimensionScore {
        private String dimensionCode;
        private String dimensionName;
        private BigDecimal score;
    }
}
