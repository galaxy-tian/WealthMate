package com.example.advisor.strategy.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
public class StrategyBacktestCompareRequest {

    @NotEmpty(message = "backtestIds cannot be empty")
    private List<Long> backtestIds;
}
