package com.example.advisor.strategy.dto;

import lombok.Data;

import java.time.LocalDate;

@Data
public class StrategyWarningTrendResponse {

    private LocalDate date;
    private String warningLevel;
    private long count;
}
