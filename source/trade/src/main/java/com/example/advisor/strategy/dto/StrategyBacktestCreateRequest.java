package com.example.advisor.strategy.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class StrategyBacktestCreateRequest {

    @NotNull(message = "strategyId cannot be null")
    @Min(value = 1, message = "strategyId must be greater than 0")
    private Long strategyId;

    @NotNull(message = "startDate cannot be null")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    @NotNull(message = "endDate cannot be null")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    @Size(max = 120, message = "backtestName length must be less than or equal to 120")
    private String backtestName;

    @DecimalMin(value = "0", inclusive = false, message = "initialAmount must be greater than 0")
    private BigDecimal initialAmount;

    @Size(max = 32, message = "benchmarkType length must be less than or equal to 32")
    private String benchmarkType;

    @Size(max = 32, message = "rebalanceCycle length must be less than or equal to 32")
    private String rebalanceCycle;

    private Boolean enableRebalance;

    private BigDecimal buyFeeRate;
    private BigDecimal sellFeeRate;
    private BigDecimal managementFeeRate;
    private BigDecimal slippageRate;
    private BigDecimal riskFreeRate;

    @Size(max = 32, message = "missingNavMethod length must be less than or equal to 32")
    private String missingNavMethod;

    private Integer minFundCount;
    private String initialBuildDay;
    private Boolean executeNow;

    private BigDecimal annualReturn;
    private BigDecimal maxDrawdown;
    private BigDecimal volatility;
    private BigDecimal sharpeRatio;

    @Size(max = 500, message = "description length must be less than or equal to 500")
    private String description;
}
