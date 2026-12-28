package com.example.advisor.strategy.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class StrategyAssetAllocationRequest {

    @NotBlank(message = "assetType cannot be blank")
    private String assetType;

    @NotNull(message = "targetRatio cannot be null")
    @DecimalMin(value = "0", inclusive = false, message = "targetRatio must be greater than 0")
    private BigDecimal targetRatio;

    private BigDecimal lowerLimit;
    private BigDecimal upperLimit;
    private Integer sortNo = 0;
}
