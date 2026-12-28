package com.example.advisor.fund.dto;

import lombok.Data;

import java.util.List;

@Data
public class FundCompanyDetailResponse {

    private FundCompanyResponse company;
    private Long fundCount;
    private List<FundListResponse> funds;
    private List<DistributionItemResponse> riskLevelDistribution;
    private List<DistributionItemResponse> fundTypeDistribution;
}
