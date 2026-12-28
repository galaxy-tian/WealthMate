package com.example.advisor.strategy.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.List;

@Data
public class StrategyScoreRequest {

    @NotNull(message = "strategyId cannot be null")
    @Min(value = 1, message = "strategyId must be greater than 0")
    private Long strategyId;

    @NotNull(message = "scoreDate cannot be null")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate scoreDate;

    @NotEmpty(message = "factorIds cannot be empty")
    private List<@NotNull(message = "factorIds cannot contain null") Long> factorIds;
}
