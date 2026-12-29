package com.example.advisor.factor.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class StyleFactorSaveRequest {

    @NotBlank(message = "styleCode cannot be blank")
    private String styleCode;

    @NotBlank(message = "styleName cannot be blank")
    private String styleName;

    private Long factorId;

    @DecimalMin(value = "0.000000", message = "weight must be greater than or equal to 0")
    private BigDecimal weight;

    private String styleDesc;
    private Integer displayOrder;
    private BigDecimal thresholdValue;
    private String status;
    private java.util.List<@jakarta.validation.Valid StyleFactorItemSaveRequest> items;
}
