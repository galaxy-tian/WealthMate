package com.example.advisor.factor.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
public class FactorValueBatchSaveRequest {

    @NotBlank(message = "factorCode cannot be blank")
    private String factorCode;

    @NotBlank(message = "targetType cannot be blank")
    private String targetType;

    @Valid
    @NotEmpty(message = "items cannot be empty")
    private List<Item> items;

    @Data
    public static class Item {
        @NotBlank(message = "targetCode cannot be blank")
        private String targetCode;

        @NotNull(message = "valueDate cannot be null")
        private LocalDate valueDate;

        @NotNull(message = "factorValue cannot be null")
        private BigDecimal factorValue;
    }
}
