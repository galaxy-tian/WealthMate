package com.example.advisor.portfolio.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class PortfolioProductAssetAllocationRequest {

    @NotBlank(message = "assetType cannot be blank")
    private String assetType;

    @DecimalMin(value = "0", inclusive = false, message = "targetRatio must be greater than 0")
    private BigDecimal targetRatio;

    private BigDecimal lowerLimit;
    private BigDecimal upperLimit;
    private Integer sortNo;
}
