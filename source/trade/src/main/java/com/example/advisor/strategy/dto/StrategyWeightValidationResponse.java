package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
public class StrategyWeightValidationResponse {

    private boolean valid;
    private BigDecimal totalWeight;
    private List<AllocationDifference> assetAllocationDifference = new ArrayList<>();
    private List<String> errors = new ArrayList<>();
    private List<String> warnings = new ArrayList<>();

    @Data
    public static class AllocationDifference {
        private String assetType;
        private BigDecimal targetRatio;
        private BigDecimal fundWeight;
        private BigDecimal difference;
    }
}
