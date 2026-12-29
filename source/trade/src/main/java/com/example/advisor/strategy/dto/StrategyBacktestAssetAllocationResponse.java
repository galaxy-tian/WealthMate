package com.example.advisor.strategy.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class StrategyBacktestAssetAllocationResponse {

    private Long snapshotId;
    private Long backtestId;
    private LocalDate snapshotDate;
    private String assetType;
    private String assetName;
    private BigDecimal targetRatio;
    private BigDecimal actualRatio;
    private BigDecimal deviation;
    private BigDecimal marketValue;
    private Integer sortNo;
}
