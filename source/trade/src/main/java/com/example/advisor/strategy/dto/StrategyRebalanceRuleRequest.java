package com.example.advisor.strategy.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class StrategyRebalanceRuleRequest {

    private String ruleName;

    private String rebalanceMode;

    @DecimalMin(value = "0", message = "threshold must be greater than or equal to 0")
    private BigDecimal threshold;

    @NotBlank(message = "cycle cannot be blank")
    private String cycle;

    @DecimalMin(value = "0", message = "deviationThreshold must be greater than or equal to 0")
    private BigDecimal deviationThreshold;

    @DecimalMin(value = "0", message = "singleFundThreshold must be greater than or equal to 0")
    private BigDecimal singleFundThreshold;

    @DecimalMin(value = "0", message = "assetClassThreshold must be greater than or equal to 0")
    private BigDecimal assetClassThreshold;

    @DecimalMin(value = "0", message = "minTradeAmount must be greater than or equal to 0")
    private BigDecimal minTradeAmount;

    @DecimalMin(value = "0", message = "minTradeRatio must be greater than or equal to 0")
    private BigDecimal minTradeRatio;

    @DecimalMin(value = "0", message = "maxSingleFundWeight must be greater than or equal to 0")
    private BigDecimal maxSingleFundWeight;

    @DecimalMin(value = "0", message = "maxCompanyConcentration must be greater than or equal to 0")
    private BigDecimal maxCompanyConcentration;

    @DecimalMin(value = "0", message = "maxIndustryConcentration must be greater than or equal to 0")
    private BigDecimal maxIndustryConcentration;

    @DecimalMin(value = "0", message = "cashReserveRatio must be greater than or equal to 0")
    private BigDecimal cashReserveRatio;

    private Boolean enabled;

    private LocalDateTime nextCheckTime;

    private String status;
}
