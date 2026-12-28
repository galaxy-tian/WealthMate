package com.example.advisor.strategy.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
public class StrategyWeightValidationRequest {

    @Valid
    private List<StrategyAssetAllocationRequest> assetAllocations;

    @Valid
    @NotEmpty(message = "holdings cannot be empty")
    private List<StrategyHoldingItemRequest> holdings;
}
