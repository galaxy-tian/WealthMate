package com.example.advisor.strategy.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class StrategyHoldingItemRequest {

    @NotNull(message = "fundId cannot be null")
    @Min(value = 1, message = "fundId must be greater than 0")
    private Long fundId;

    @NotNull(message = "targetWeight cannot be null")
    @DecimalMin(value = "0", inclusive = false, message = "targetWeight must be greater than 0")
    private BigDecimal targetWeight;

    private BigDecimal lowerLimit;
    private BigDecimal upperLimit;
    private String roleType;
    private String selectionReason;
    private BigDecimal factorScore;

    @NotNull(message = "sortNo cannot be null")
    private Integer sortNo = 0;
}
