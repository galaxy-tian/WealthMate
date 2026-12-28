package com.example.advisor.factor.dto;

import lombok.Data;

import java.util.List;

@Data
public class DerivedFactorPreviewResponse {

    private List<DerivedFactorResultResponse> topFunds;
    private List<DerivedFactorResultResponse> bottomFunds;
    private List<FactorDistributionResponse.Bucket> scoreDistribution;
    private Integer sampleCount;
    private Integer missingCount;
    private Integer excludedCount;
}
