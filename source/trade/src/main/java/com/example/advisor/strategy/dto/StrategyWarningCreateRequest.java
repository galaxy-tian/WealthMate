package com.example.advisor.strategy.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class StrategyWarningCreateRequest {

    @NotNull(message = "strategyId cannot be null")
    private Long strategyId;

    @NotBlank(message = "warningType cannot be blank")
    private String warningType;

    @NotBlank(message = "warningLevel cannot be blank")
    private String warningLevel;

    @Size(max = 500, message = "warningMessage length must be less than or equal to 500")
    private String warningMessage;
}
