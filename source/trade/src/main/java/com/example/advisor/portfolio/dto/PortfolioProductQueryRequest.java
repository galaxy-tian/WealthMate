package com.example.advisor.portfolio.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.util.List;

@Data
public class PortfolioProductQueryRequest {

    private String keyword;
    private String productCode;
    private String productName;
    private Long strategyId;
    private String riskLevel;
    private String riskCategory;
    private List<String> riskLevels;
    private String productType;
    private String status;

    @Min(value = 1, message = "pageNo must be greater than or equal to 1")
    private long pageNo = 1;

    @Min(value = 1, message = "pageSize must be greater than or equal to 1")
    @Max(value = 200, message = "pageSize must be less than or equal to 200")
    private long pageSize = 10;

    private boolean includeTestData;
}
