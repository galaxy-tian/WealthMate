package com.example.advisor.strategy.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class StrategyMonitorRuleRequest {

    @NotBlank(message = "ruleName cannot be blank")
    private String ruleName;

    @NotBlank(message = "monitorType cannot be blank")
    private String monitorType;

    @NotBlank(message = "warningLevel cannot be blank")
    private String warningLevel;

    @DecimalMin(value = "0", message = "thresholdValue must be greater than or equal to 0")
    private BigDecimal thresholdValue;

    @NotBlank(message = "comparisonOperator cannot be blank")
    private String comparisonOperator;

    private Integer consecutiveDays;

    private Boolean enabled;
}
