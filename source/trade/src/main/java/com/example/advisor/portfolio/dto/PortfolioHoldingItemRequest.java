package com.example.advisor.portfolio.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class PortfolioHoldingItemRequest {

    @NotNull(message = "fundId cannot be null")
    @Min(value = 1, message = "fundId must be greater than 0")
    private Long fundId;

    @NotNull(message = "targetWeight cannot be null")
    @DecimalMin(value = "0", inclusive = false, message = "targetWeight must be greater than 0")
    private BigDecimal targetWeight;

    private BigDecimal minWeight;
    private BigDecimal maxWeight;

    @NotNull(message = "sortNo cannot be null")
    private Integer sortNo = 0;
}
