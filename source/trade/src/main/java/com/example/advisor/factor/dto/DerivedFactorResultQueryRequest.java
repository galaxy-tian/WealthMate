package com.example.advisor.factor.dto;

import jakarta.validation.constraints.Min;
import lombok.Data;

import java.time.LocalDate;

@Data
public class DerivedFactorResultQueryRequest {

    private LocalDate calculationDate;
    private String fundType;
    private Integer riskLevel;
    private String keyword;
    private String sort;

    @Min(value = 1, message = "pageNo must be greater than 0")
    private Integer pageNo = 1;

    @Min(value = 1, message = "pageSize must be greater than 0")
    private Integer pageSize = 10;
}
