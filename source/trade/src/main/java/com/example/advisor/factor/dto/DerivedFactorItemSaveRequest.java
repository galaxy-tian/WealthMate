package com.example.advisor.factor.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class DerivedFactorItemSaveRequest {

    private Long factorId;

    private Long baseFactorId;

    private String direction;

    private String factorDirection;

    private BigDecimal targetValue;

    @NotNull(message = "weight cannot be null")
    @DecimalMin(value = "0.000001", message = "weight must be greater than 0")
    private BigDecimal weight;

    private Integer sortNo;
}
