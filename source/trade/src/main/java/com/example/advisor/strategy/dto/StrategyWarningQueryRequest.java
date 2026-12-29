package com.example.advisor.strategy.dto;

import jakarta.validation.constraints.Min;
import lombok.Data;

import java.time.LocalDate;

@Data
public class StrategyWarningQueryRequest {

    private String keyword;
    private Long strategyId;
    private String warningType;
    private String warningLevel;
    private String warningStatus;
    private String status;
    private LocalDate startDate;
    private LocalDate endDate;

    @Min(value = 1, message = "pageNo must be greater than 0")
    private Integer pageNo = 1;

    @Min(value = 1, message = "pageSize must be greater than 0")
    private Integer pageSize = 10;
}
