package com.example.advisor.strategy.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class StrategyQueryRequest {

    private String keyword;
    private String strategyCode;
    private String strategyName;
    private String strategyType;
    private String riskLevel;
    private String status;
    private String creator;

    @Min(value = 1, message = "pageNo must be greater than or equal to 1")
    private long pageNo = 1;

    @Min(value = 1, message = "pageSize must be greater than or equal to 1")
    @Max(value = 200, message = "pageSize must be less than or equal to 200")
    private long pageSize = 10;
}
