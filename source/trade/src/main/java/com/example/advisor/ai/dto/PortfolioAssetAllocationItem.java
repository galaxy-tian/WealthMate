package com.example.advisor.ai.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class PortfolioAssetAllocationItem {

    private String category;
    private BigDecimal marketValue;
    private BigDecimal weight;
}
