package com.example.advisor.factor.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class FactorQueryRequest {

    private String keyword;
    private String factorCode;
    private String factorName;
    private String factorType;
    private String category;
    private String factorCategory;
    private String targetType;
    private String dataSource;
    private String sourceType;
    private String status;

    @Min(value = 1, message = "pageNo must be greater than or equal to 1")
    private long pageNo = 1;

    @Min(value = 1, message = "pageSize must be greater than or equal to 1")
    @Max(value = 200, message = "pageSize must be less than or equal to 200")
    private long pageSize = 10;
}
