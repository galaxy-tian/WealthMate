package com.example.advisor.fund.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.util.List;

@Data
public class FundQueryRequest {

    private String keyword;
    private String fundCode;
    private String fundName;
    private String fundType;
    private Integer riskLevel;
    private List<String> tagCodes;
    private Integer tagCodeCount;

    @Min(value = 1, message = "pageNo must be greater than or equal to 1")
    private long pageNo = 1;

    @Min(value = 1, message = "pageSize must be greater than or equal to 1")
    @Max(value = 200, message = "pageSize must be less than or equal to 200")
    private long pageSize = 10;
}
