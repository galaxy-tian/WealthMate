package com.example.advisor.portfolio.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class PortfolioProductAssetAllocationResponse {

    private Long id;
    private Long productId;
    private String assetType;
    private BigDecimal targetRatio;
    private BigDecimal lowerLimit;
    private BigDecimal upperLimit;
    private Integer sortNo;
}
