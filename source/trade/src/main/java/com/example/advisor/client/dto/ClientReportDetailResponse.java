package com.example.advisor.client.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class ClientReportDetailResponse {

    private Long reportId;
    private Long accountId;
    private Integer dataVersion;
    private String generatedBy;
    private Long viewCount;
    private String reportNo;
    private String reportTitle;
    private String reportType;
    private String reportTypeLabel;
    private String reportPeriod;
    private String reportPeriodLabel;
    private String customerName;
    private String accountNoMasked;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private LocalDateTime generatedAt;
    private LocalDateTime publishTime;
    private String summary;
    private String advisorSummary;
    private String riskNotice;
    private ClientReportAssetSummaryResponse assetSummary;
    private ClientReportRiskMetricResponse riskMetric;
    private List<ClientReportCurveResponse> curves = new ArrayList<>();
    private List<ClientReportPositionResponse> positions = new ArrayList<>();
    private List<ClientReportAllocationResponse> allocations = new ArrayList<>();
    private List<ClientReportFeeResponse> fees = new ArrayList<>();
    private List<ClientReportTradeResponse> trades = new ArrayList<>();
    private List<String> rebalanceRecords = new ArrayList<>();
}
