package com.example.advisor.fund.dto;

import com.example.advisor.fund.entity.FundReturn;
import com.example.advisor.fund.entity.FundRiskMetric;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class FundChartsResponse {

    private List<FundNavDTO> navChart;
    private FundReturn returnMetrics;
    private FundRiskMetric riskMetrics;
    private List<DistributionItemResponse> holdingPie;
    private List<DistributionItemResponse> industryPie;
    private List<ManagerTimelineItemResponse> managerTimeline;
    private Map<String, String> dataSource;
}
