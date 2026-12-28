package com.example.advisor.client.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ClientReportItemResponse {

    private Long reportId;
    private String reportNo;
    private String reportTitle;
    private String reportType;
    private String reportTypeLabel;
    private String reportPeriod;
    private String reportPeriodLabel;
    private LocalDateTime publishTime;
    private BigDecimal closingAsset;
    private BigDecimal periodIncome;
    private BigDecimal periodReturn;
    private String riskLevel;
    private String riskLevelLabel;
}
