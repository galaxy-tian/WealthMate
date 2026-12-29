package com.example.advisor.strategy.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class StrategyBacktestStatusResponse {

    private Long backtestId;
    private String status;
    private Integer progress;
    private String currentStep;
    private String errorMessage;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
}
