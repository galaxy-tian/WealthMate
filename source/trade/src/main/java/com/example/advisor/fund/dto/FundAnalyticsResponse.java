package com.example.advisor.fund.dto;

import com.example.advisor.fund.entity.FundHolding;
import com.example.advisor.fund.entity.FundIndustryAllocation;
import com.example.advisor.fund.entity.FundReturn;
import com.example.advisor.fund.entity.FundRiskMetric;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class FundAnalyticsResponse {

    private FundListResponse fund;
    private FundCompanyResponse company;
    private List<FundManagerResponse> managers;
    private List<FundTagDTO> tags;
    private FundNavDTO latestNav;
    private List<FundNavDTO> navSeries;
    private FundReturn returnMetrics;
    private FundRiskMetric riskMetrics;
    private List<FundHolding> holdings;
    private List<FundIndustryAllocation> industryAllocation;
    private List<FundAnnouncementResponse> announcements;
    private Map<String, String> dataSource;
}
