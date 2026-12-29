package com.example.advisor.strategy.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class StrategyBacktestRunRequest {

    @NotNull(message = "startDate cannot be null")
    private LocalDate startDate;

    @NotNull(message = "endDate cannot be null")
    private LocalDate endDate;

    @DecimalMin(value = "0", inclusive = false, message = "initialAmount must be greater than 0")
    private BigDecimal initialAmount;

    private BigDecimal initialCapital;

    @Size(max = 32, message = "rebalanceFrequency length must be less than or equal to 32")
    private String rebalanceFrequency;

    private String rebalanceCycle;
    private String benchmarkType;
    private String benchmarkCode;
    private Boolean enableRebalance;
    private BigDecimal buyFeeRate;
    private BigDecimal sellFeeRate;
    private BigDecimal managementFeeRate;
    private BigDecimal feeRate;
    private BigDecimal slippageRate;
    private BigDecimal riskFreeRate;
    private String missingNavMethod;
    private Integer minFundCount;
    private String initialBuildDay;
    private String backtestName;
    private String description;
}
