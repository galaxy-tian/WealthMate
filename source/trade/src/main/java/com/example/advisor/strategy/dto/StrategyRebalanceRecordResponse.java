package com.example.advisor.strategy.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class StrategyRebalanceRecordResponse {

    private Long recordId;
    private Long strategyId;
    private String beforeSnapshot;
    private String afterSnapshot;
    private String reason;
    private String status;
    private Long createdBy;
    private LocalDateTime createdAt;
}
