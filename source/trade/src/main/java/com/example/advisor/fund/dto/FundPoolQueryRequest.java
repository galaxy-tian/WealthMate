package com.example.advisor.fund.dto;

import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class FundPoolQueryRequest {

    private Long fundId;
    private String keyword;
    private String poolStatus;

    @Min(value = 1, message = "pageNo must be greater than 0")
    private Integer pageNo = 1;

    @Min(value = 1, message = "pageSize must be greater than 0")
    private Integer pageSize = 10;
}
