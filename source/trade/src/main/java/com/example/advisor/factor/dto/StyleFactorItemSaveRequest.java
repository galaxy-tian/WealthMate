package com.example.advisor.factor.dto;

import jakarta.validation.constraints.DecimalMin;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class StyleFactorItemSaveRequest {

    private Long baseFactorId;
    private Long derivedFactorId;
    private String sourceType;
    private String direction;

    @DecimalMin(value = "0.000001", message = "weight must be greater than 0")
    private BigDecimal weight;
}
